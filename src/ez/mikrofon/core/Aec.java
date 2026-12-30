package ez.mikrofon.core;
/**
 * Echo canceller. It makes no sound of its own and never holds up the start: while the person talks it compares what was
 * sent to the speaker with what the microphone hears, finds how late and how strongly the sound returns, and then closes
 * the microphone smoothly to that return. It also keeps the speaker below the level at which sound would go in circles.
 */
final class Aec {
    static final int H = 128, N = 1024, T = 80, D = 6, R = 16384, S = 960; final float sr;
    final float[] oe = new float[N]; long of = 0, inf = 0; float oa = 0, ia = 0, ie = 0; int on = 0, in = 0; float g = 1, gt = 1, sEcho = 0, sIn = 0; volatile float cap = .6f, vol = 1, c = 1; int hold = 0;
    volatile boolean known = false; volatile int delay = 0; volatile float amp = 0; final float[] ker = new float[T];
    // comparison at 8 kHz, a few delays per block so that the work is spread evenly
    final float[] yd = new float[R], xd = new float[R]; long yw = 0, xw = 0; float ya = 0, xa = 0; int yc = 0, xc = 0; final Dsp.Biquad ly = new Dsp.Biquad(), lx = new Dsp.Biquad(); final int lo, hi; final float[] score, gain; long t0 = -1; int lag; float ey = 0; float seen = 0; volatile float[] load;
    int lastAt = -99, weak = 0; boolean free = false; Aec(float sr) { this.sr = sr; float d = sr / D; lo = (int) (d * .027f); hi = (int) (d * .72f); score = new float[hi + 1]; gain = new float[hi + 1]; ly.lp(sr, 3000, .7); lx.lp(sr, 3000, .7); }
    void off() { known = false; cap = 1; g = gt = 1; hold = 0; seen = 0; t0 = -1; free = false; weak = 0; lastAt = -99; java.util.Arrays.fill(score, 0); }
    void forget() { off(); cap = .6f; vol = 1; c = 1; }
    void use(int d, float a) { delay = d; amp = a; float w = 0; for (int j = 0; j < T; j++) { ker[j] = j < 3 ? 1 : (float) Math.pow(10, -(j - 3) * H / sr * 14); w += ker[j]; } float e = a * a * 3.2f; for (int j = 0; j < T; j++) ker[j] *= e / w; if (!known) { c = 1; cap = Math.min(cap, Math.min(1, .55f / (a * 1.8f + 1e-3f))); } known = true; }
    void run(float[] x, int n) {
        float[] l = load; if (l != null) { load = null; use((int) l[0], l[1]); }
        for (int i = 0; i < n; i++) {
            float m = x[i]; ia += m * m; if (++in == H) { in = 0; ie = (float) Math.sqrt(ia / H); ia = 0; inf++; frame(); } xa = lx.run(m); if (++xc == D) { xc = 0; xd[(int) (xw++ & (R - 1))] = xa; }
            g += (gt - g) * (gt > g ? .010f : .0011f); x[i] = m * g;
        }
        compare(n);
    }
    void send(float[] y, int n) {
        for (int i = 0; i < n; i++) { oa += y[i] * y[i]; if (++on == H) { on = 0; oe[(int) (of++ & (N - 1))] = (float) Math.sqrt(oa / H); oa = 0; } ya = ly.run(y[i]); if (++yc == D) { yc = 0; yd[(int) (yw++ & (R - 1))] = ya; } }
    }
    void compare(int n) {
        if (t0 < 0) { long t = Math.min(xw, yw) - hi - S - 8; if (t < 0) return; ey = 0; for (int k = 0; k < S; k++) { float v = yd[(int) ((t + k) & (R - 1))]; ey += v * v; } if (ey / S < 3e-5f) return; t0 = t; lag = lo; }
        int todo = Math.max(40, n * (hi - lo) / (int) (sr * .22f)); 
        while (todo-- > 0 && lag <= hi) { float a = 0, e = 1e-6f; for (int k = 0; k < S; k += 2) { float p = yd[(int) ((t0 + k) & (R - 1))], q = xd[(int) ((t0 + k + lag) & (R - 1))]; a += p * q; e += q * q; } float q2 = a * a / (e * ey * .5f); float s = score[lag]; score[lag] = s * .86f + q2; gain[lag] += (Math.abs(a) / (ey * .5f) - gain[lag]) * .2f; lag++; }
        if (lag > hi) { t0 = -1; seen = seen * .86f + 1; float b = 0, mean = 0; int at = 0; for (int k = lo; k <= hi; k++) { mean += score[k]; if (score[k] > b) { b = score[k]; at = k; } } mean /= hi - lo + 1; float b2 = 0; for (int k = lo; k <= hi; k++) if (Math.abs(k - at) > 24 && score[k] > b2) b2 = score[k];
            boolean same = Math.abs(at - lastAt) <= 4; lastAt = at;
            if (same && seen > 1.8f && b > (at < sr / D * .045f ? .24f : .13f) * seen && b > mean * 6 && b > b2 * 1.35f) { int d = at * D; weak = 0; use(d, Math.max(.003f, Math.min(4, known && Math.abs(d - delay) <= 2 * H ? amp + (gain[at] / vol - amp) * .15f : gain[at] * (seen > 4 ? 1 : 1.5f) / vol))); }
            else if (known) { int k = Math.min(hi, delay / D); float near = 0; for (int q = Math.max(lo, k - 3); q <= Math.min(hi, k + 3); q++) near = Math.max(near, score[q]); if (near < .04f * seen || near < mean * 5) weak++; else weak = 0; if (weak > 14) { known = false; weak = 0; } }
            else if (seen > 6) free = true; }
    }
    /** once per 2.7 ms: is the microphone hearing a person or the speaker? */
    void frame() {
        if (!known) { gt = 1; if (free) cap = Math.min(1, cap * 1.0008f); return; } long d = delay / H; float e = 0;
        for (int j = 0; j < T; j++) { float v = 0; for (int q = j == 0 ? -3 : -1; q <= 1; q++) { long f = inf - d - j - q; if (f < 0 || f >= of || f <= of - N) continue; float u = oe[(int) (f & (N - 1))]; if (u > v) v = u; } e += ker[j] * v * v; }
        float raw = (float) Math.sqrt(e) * vol, back = raw * c, r = ie / (back * 1.6f + 1e-7f);
        if (r > 1.15f && ie > .006f || raw < .0005f) { gt = 1; hold = Math.max(10, Math.min(26, (int) d)); } else if (hold > 0) hold--; else gt = r < .8f ? .012f : Math.min(1, .012f + (r - .8f) * 2.8f) * Math.min(1, ie / .006f);
        if (raw > .004f) { float q = ie / raw; if (q < c) c -= c * .008f; else c += c * .0025f; c = Math.max(.8f, Math.min(2.2f, c)); }
        if (ie > .012f && gt > .9f) { sIn += (ie - sIn) * .004f; sEcho += (back - sEcho) * .004f; if (sEcho > sIn * .45f) cap *= .9975f; else if (sEcho < sIn * .35f) cap = Math.min(1, cap * 1.0006f); cap = Math.max(.10f, cap); }
    }
}
