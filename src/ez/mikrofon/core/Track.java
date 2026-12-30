package ez.mikrofon.core;
/** Follows the speaker's pitch and marks each vocal period, shared by every active voice. */
final class Track {
    static final int N = 16384, M = N - 1;
    volatile boolean live = false; final float sr; final float[] buf = new float[N]; long w = 0;
    final int dec; final float[] db = new float[1024]; int dw = 0; float acc = 0; int ac = 0; final Dsp.Biquad lp = new Dsp.Biquad();
    final int minL, maxL, win; final float[] nc;
    float period; boolean voiced; int hop = 0;
    final long[] mk = new long[64]; final float[] mp = new float[64]; final boolean[] mv = new boolean[64]; int mc = 0;
    final float unv;
    Track(float sr) {
        this.sr = sr; dec = Math.max(1, Math.round(sr / 8000)); float ds = sr / dec; minL = (int) (ds / 480); maxL = (int) (ds / 66); win = (int) (ds * 0.022f); nc = new float[maxL + 2];
        lp.lp(sr, 1100, 0.7); unv = sr * 0.005f; period = unv; mk[0] = 0; mp[0] = unv; mc = 1;
    }
    void push(float[] x, int off, int n) {
        for (int i = 0; i < n; i++) {
            buf[(int) (w++ & M)] = x[off + i]; float y = lp.run(x[off + i]);
            if (++ac == dec) { ac = 0; db[dw++ & 1023] = y; }
        }
        hop += n; if (hop >= sr * 0.005f) { hop = 0; detect(); }
        mark();
    }
    void detect() {
        int end = dw; float e0 = 0; for (int i = 0; i < win; i++) { float a = db[(end - 1 - i) & 1023]; e0 += a * a; }
        if (e0 < win * 1e-6f) { voiced = false; period = unv; return; }
        float best = 0;
        float el = 0; for (int i = 0; i < win; i++) { float b = db[(end - 1 - i - minL) & 1023]; el += b * b; }
        for (int l = minL; l <= maxL; l++) {
            float c = 0; for (int i = 0; i < win; i++) c += db[(end - 1 - i) & 1023] * db[(end - 1 - i - l) & 1023];
            nc[l] = c / (float) Math.sqrt(e0 * el + 1e-12f); if (nc[l] > best) best = nc[l];
            float add = db[(end - 1 - win - l) & 1023], sub = db[(end - 1 - l) & 1023]; el += add * add - sub * sub; if (el < 0) el = 0;
        }
        if (best < (voiced ? 0.45f : 0.6f)) { voiced = false; period = unv; return; }
        int pick = -1; for (int l = minL + 1; l < maxL; l++) if (nc[l] > 0.88f * best && nc[l] >= nc[l - 1] && nc[l] >= nc[l + 1]) { pick = l; break; }
        if (pick < 0) { voiced = false; period = unv; return; }
        float a = nc[pick - 1], b = nc[pick], c = nc[pick + 1], den = a - 2 * b + c, fr = Math.abs(den) > 1e-6f ? 0.5f * (a - c) / den : 0;
        period = (pick + fr) * dec; voiced = true;
    }
    float at(long i) { return buf[(int) (i & M)]; }
    void mark() {
        while (true) {
            int k = (mc - 1) & 63; long m = mk[k]; float P = period; int ip = Math.round(P);
            if (m < w - N / 2) m = w - 3 * ip; // resync after a gap
            int s = voiced ? Math.max(2, ip / 6) : 0;
            if (m + ip + s + ip / 3 > w) return;
            long c = m + ip;
            if (voiced) {
                if (!mv[k]) { float pk = 0; long b = c; for (long j = c - ip / 2; j < c + ip / 3; j++) { float v = Math.abs(at(j)); if (v > pk) { pk = v; b = j; } } c = Math.max(b, m + 8); }
                else {
                    float bs = -1e9f; int bo = 0, h = ip / 3;
                    for (int o = -s; o <= s; o += 2) { float cc = 0, ee = 1e-9f; for (int j = -h; j < h; j += 4) { float q = at(c + o + j); cc += at(m + j) * q; ee += q * q; } float sc = cc / (float) Math.sqrt(ee); if (sc > bs) { bs = sc; bo = o; } }
                    c += bo;
                }
            }
            int q = mc & 63; mk[q] = c; mp[q] = P; mv[q] = voiced; mc++;
        }
    }
}
/** Pitch-synchronous shifter: pitch and voice depth are independent, with only about two vocal periods of delay. */
final class Shift {
    static final int N = 16384, M = N - 1;
    final Track t; final float[] out = new float[N]; long pos; double centre; final Dsp.Rng r = new Dsp.Rng();
    float ph = 0, dr = 0, drT = 0; int drN = 0; final V v; final float add; long clock = 0;
    static final int[] ARP = {0, 4, 7, 12, 7, 4, 5, 9, 12, 9, 7, 2};
    static final int[] SCALE = {0, 2, 4, 5, 7, 9, 11, 12};
    Shift(Track t, V v, float addSt) { this.t = t; this.v = v; add = addSt; pos = t.w; centre = pos; }
    float ratio(int n) {
        float st = v.pitch + add;
        if (v.vibHz > 0) { ph += v.vibHz * n / t.sr; if (ph > 1) ph -= 1; st += v.vibSt * Dsp.sin(ph); }
        if (v.drift > 0) { drN -= n; if (drN <= 0) { drN = (int) (t.sr * (0.18f + 0.15f * Math.abs(r.next()))); drT = r.next() * v.drift; } dr += (drT - dr) * n / (t.sr * 0.07f); st += dr; }
        return (float) Math.pow(2, st / 12);
    }
    /** call right after track.push of the same n samples; adds n samples of output into y */
    void run(float[] y, int off, int n, float gain) {
        float rt = ratio(n); clock += n;
        for (int guard = 0; guard < 64; guard++) {
            // newest mark whose whole grain is already available
            int k = t.mc - 1; int lim = Math.max(0, t.mc - 60); while (k > lim && t.mk[k & 63] + (long) t.mp[k & 63] + 2 > t.w) k--;
            int q = k & 63; float P = t.mp[q]; boolean vo = t.mv[q]; long m = t.mk[q]; float f = v.formant, To = P, half = P; float g = 1; int off2 = 0;
            if (vo) {
                if (v.mono > 0) { float hz = v.mono; if (v.arp > 0) hz *= (float) Math.pow(2, ARP[(int) (clock / (t.sr * 0.23f)) % ARP.length] / 12f); if (v.drift > 0 || v.vibHz > 0) hz *= rt; To = t.sr / hz; }
                else if (v.tune) { float hz = t.sr / P * rt; float st = 12 * (float) (Math.log(hz / 65.406) / Math.log(2)); int oc = (int) Math.floor(st / 12); float in = st - oc * 12, bd = 99; int bn = 0; for (int s : SCALE) if (Math.abs(in - s) < bd) { bd = Math.abs(in - s); bn = s; } To = t.sr / (65.406f * (float) Math.pow(2, oc + bn / 12f)); }
                else To = P / rt;
                if (v.jitter > 0) { To *= 1 + r.next() * v.jitter * 0.22f; g *= 1 - Math.abs(r.next()) * v.jitter * 0.6f; }
            }
            if (v.whisper > 0 && (v.whisper >= 1 || Math.abs(r.next()) < v.whisper)) { half = t.sr * 0.0045f; To = half * (0.45f + 0.25f * Math.abs(r.next())); off2 = -(int) (Math.abs(r.next()) * t.sr * 0.012f); g *= r.next() > 0 ? 0.8f : -0.8f; }
            To = Math.max(24, Math.min(t.sr / 35, To));
            float H = half / f; if (H < 16) H = 16;
            if (centre - H > t.w) break;
            if (centre - H < pos) centre = pos + H;
            float norm = (float) Math.sqrt(To / H); g *= Math.max(0.45f, Math.min(1.5f, norm));
            long st = (long) Math.ceil(centre - H), en = (long) Math.floor(centre + H); float hs = 2048f / H;
            for (long i = st; i <= en; i++) {
                float d = (float) (i - centre); float win = 0.5f - 0.5f * Dsp.SIN[(((int) ((d + H) * hs)) + 1024) & 4095];
                double sp = m + off2 + (double) d * f; long si = (long) Math.floor(sp); float fr = (float) (sp - si); if (si + 1 >= t.w) break;
                float a = t.buf[(int) (si & Track.M)], b = t.buf[(int) ((si + 1) & Track.M)]; out[(int) (i & M)] += win * g * (a + (b - a) * fr);
            }
            centre += To;
        }
        for (int i = 0; i < n; i++) { int j = (int) (pos++ & M); y[off + i] += out[j] * gain; out[j] = 0; }
    }
}
