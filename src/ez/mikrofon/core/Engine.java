package ez.mikrofon.core;
import java.util.concurrent.atomic.AtomicReference;
/** The whole live signal path. process() runs on the audio thread and never allocates. */
public final class Engine {
    public final float sr; final Track track;
    static final class Set { Chain a, b; float ga = 1, gb = 0, fade = 0; boolean out = false; int tail; }
    final AtomicReference<Set> next = new AtomicReference<Set>(); final Set[] act = new Set[4];
    public volatile boolean open = true, muted = false, denoise = true, antiHowl = true, guard = true;
    public volatile float volume = 1, sens = 1, boost = 1, soundVol = 0.8f;
    public volatile float inLevel, outLevel; public volatile int howls;
    float gate = 0, vol = 1; final float ramp;
    static final int MAX = 4096; final float[] x = new float[MAX], y = new float[MAX], t1 = new float[Chain.SUB], z = new float[Chain.SUB], zero = new float[Chain.SUB];
    // noise reduction
    final Dsp.Biquad hum = new Dsp.Biquad(); float nEnv, nFloor = 0.002f, nGain = 1; float splitLp;
    // limiter
    float lim = 1, gl = 1, gp = 0, lp = 0; static final int LA = 48; final float[] la = new float[LA], lb = new float[LA]; int laP = 0, lbP = 0; float slow = 0;
    // soundboard
    static final class Play { short[] d; double p; float r; } final Play[] plays = new Play[6]; final AtomicReference<short[]>[] slot; int chime = 0; volatile short[] chimeReq; public volatile boolean chiming = false, ambience = true, raw = false; public final short[] mon = new short[MAX];
    float duck = 1, wPk = 0, lastSpeech = 0; int wN = 0, steady = 0; float eMin = 9, eMax = 0; public volatile boolean cancel = true, addEcho = false, later = false; short[] store; int sLen = 0, sPos = 0, quiet = 0, talkN = 0; float vad = 0; public volatile int laterState = 0; final float[] preR; int preP = 0; final Aec aec; final Howl howl; final FreqShift fsh;
    @SuppressWarnings("unchecked") public Engine(float sr) {
        this.sr = sr; track = new Track(sr); ramp = 1 / (0.012f * sr); hum.hp(sr, 95, 0.7); preR = new float[(int) (sr * .25f)]; howl = new Howl(sr); aec = new Aec(sr); fsh = new FreqShift(sr);
        for (int i = 0; i < plays.length; i++) plays[i] = new Play(); slot = new AtomicReference[4]; for (int i = 0; i < 4; i++) slot[i] = new AtomicReference<short[]>();
        setVoice(Spec.of("clean"));
    }
    /** any thread */
    public void setVoice(Spec s) {
        Set n = new Set(); n.a = new Chain(s.apply(s.base, addEcho), track);
        if (s.second.length() > 0) { n.b = new Chain(s.apply(s.second, addEcho), track); n.ga = (float) Math.cos(s.mix * Math.PI / 2); n.gb = (float) Math.sin(s.mix * Math.PI / 2); }
        next.set(n);
    }
    volatile int hushReq = 0; int hush = 0; float hg = 1;
    /** closes the microphone smoothly for a moment, for the listener and for the recording */
    public void hush(int ms) { hushReq = (int) (ms * sr / 1000); }
    volatile boolean forget = false;
    /** the speaker changed; d and a are what was learned with this speaker last time, or 0 */
    public void newSpeaker(int d, float a) { forget = true; aec.load = d > 0 ? new float[]{d, a} : null; }
    public int echoDelay() { return aec.known ? aec.delay : 0; }
    public float echoAmp() { return aec.amp; }
    /** the volume keys were used: amplitude ratio to the volume at the time of measuring */
    public void mediaRatio(float r) { aec.vol = Math.max(.02f, Math.min(20, r)); }
    public boolean measuring() { return chimeReq != null; }
    /** for display: the measured return time in ms, or 0 */
    public int echoMs() { return cancel && aec.known ? (int) (aec.delay * 1000L / (long) sr) : 0; }
    /** any thread; sounds are 48 kHz mono */
    public boolean play(short[] d) { for (AtomicReference<short[]> s : slot) if (s.compareAndSet(null, d)) return true; return false; }
    public void stopSounds() { stopReq = true; } volatile boolean stopReq;
    /** plays the chime and keeps the microphone closed until it ends */
    public void chime(short[] d) { chimeReq = d; }

    void start(short[] d) { int k = 0; for (int i = 0; i < plays.length; i++) { if (plays[i].d == null) { k = i; break; } if (plays[i].p > plays[k].p) k = i; } plays[k].d = d; plays[k].p = 0; plays[k].r = 48000 / sr; }

    public void process(short[] in, short[] out, int n) { while (n > 0) { int m = Math.min(n, MAX); block(in, out, m); n -= m; if (n > 0) throw new IllegalArgumentException("block too large"); } }
    void block(short[] in, short[] out, int n) {
        Set ns = next.getAndSet(null);
        if (ns != null) {
            int slotI = -1; for (int i = 0; i < act.length; i++) if (act[i] == null) slotI = i;
            if (slotI < 0) { slotI = 0; for (int i = 1; i < act.length; i++) if (act[i].out && (!act[slotI].out || act[i].tail < act[slotI].tail)) slotI = i; }
            for (int i = 0; i < act.length; i++) if (act[i] != null && !act[i].out) { act[i].out = true; act[i].tail = (int) (sr * 1.2f); }
            align(ns.a); align(ns.b); act[slotI] = ns;
        }
        float pk = 0, g = sens * boost * 1.6f / 32768f;
        for (int i = 0; i < n; i++) { float a = in[i] * g; x[i] = hum.run(a); a = Math.abs(a); if (a > pk) pk = a; }
        inLevel = Math.max(pk, inLevel * (1 - Math.min(1, n / (sr * 0.12f))));
        if (hushReq > 0) { hush = hushReq; hushReq = 0; }
        if (hush > 0 || hg < 1) for (int i = 0; i < n; i++) { if (hush > 0) { hush--; hg = Math.max(0, hg - ramp); } else hg = Math.min(1, hg + ramp); x[i] *= hg; }
        if (raw) for (int i = 0; i < n; i++) mon[i] = (short) (Math.max(-1, Math.min(1, x[i] / boost)) * 32767);
        if (forget) { forget = false; aec.forget(); } if (cancel) aec.run(x, n); else aec.off();
        if (antiHowl) howl.run(x, n); howls = howl.count;
        if (denoise) reduce(x, n);
        if (chimeReq != null) { short[] c = chimeReq; chimeReq = null; start(c); chime = (int) (c.length * sr / 48000); }
        if (later && store != null) hearLater(x, n); else laterState = 0;
        boolean op = open && !muted && chime <= 0 || later && laterState == 2 && !muted; chime = Math.max(0, chime - n);
        chiming = chime > 0; track.live = op && ambience;
        for (int i = 0; i < n; i++) { if (op) { if (gate < 1) gate = Math.min(1, gate + ramp); } else if (gate > 0) gate = Math.max(0, gate - ramp); x[i] *= gate; y[i] = 0; }
        for (int o = 0; o < n; o += Chain.SUB) {
            int m = Math.min(Chain.SUB, n - o); track.push(x, o, m);
            for (int k = 0; k < act.length; k++) {
                Set s = act[k]; if (s == null) continue;
                for (int i = 0; i < m; i++) z[i] = 0;
                // cross-fade between the outgoing and the incoming voice
                float f0 = s.fade; s.fade = s.out ? Math.max(0, s.fade - m * ramp * 0.6f) : Math.min(1, s.fade + m * ramp * 0.6f);
                mixInto(s.a, o, m, s.ga, f0, s.fade); if (s.b != null) mixInto(s.b, o, m, s.gb, f0, s.fade);
                if (s.out && s.fade <= 0) act[k] = null;
            }
        }
        if (antiHowl && laterState != 2) {
            fsh.run(y, n); double e = 0; for (int i = 0; i < n; i++) { e += y[i] * y[i]; y[i] *= duck; } wPk += (float) e; wN += n;
            if (wN >= sr * 0.05f) { // speech rises and falls with every syllable; a building whistle stays level
                float lv = (float) Math.sqrt(wPk / wN) * duck; wPk = 0; wN = 0;
                if (lv < 0.04f) { steady = 0; eMin = 9; eMax = 0; } else { eMin = Math.min(eMin, lv); eMax = Math.max(eMax, lv); if (eMin < eMax * 0.5f) { steady = 0; eMin = eMax = lv; } else steady++; }
                if (steady >= 11) { duck = Math.max(0.2f, duck * 0.6f); steady = 7; eMin = 9; eMax = 0; howl.count++; } else if (duck < 1) duck = Math.min(1, duck * 1.018f);
            }
        } else duck = 1;
        for (int s = 0; s < slot.length; s++) { short[] d = slot[s].getAndSet(null); if (d != null) start(d); }
        if (stopReq) { stopReq = false; for (Play p : plays) p.d = null; }
        if (cancel && laterState != 2) for (int i = 0; i < n; i++) y[i] *= aec.cap;
        float tv = volume, up = 0; float relL = 1 / (0.09f * sr);
        for (int i = 0; i < n; i++) {
            vol += (tv - vol) * 0.002f; float a = y[i] * vol;
            if (guard) { float av = Math.abs(a); slow += (av - slow) * (av > slow ? 0.0006f : 0.00006f); float cp = Math.max(0.40f, slow * 6); gp = Math.max(av, gp * .9996f); float w = gp > cp ? cp / gp : 1; gl += (w - gl) * (w < gl ? .07f : .0004f); float q = la[laP]; la[laP] = a; a = q * gl; if (++laP == LA) laP = 0; }
            for (int k = 0; k < plays.length; k++) { Play p = plays[k]; if (p.d == null) continue; int q = (int) p.p; if (q >= p.d.length - 1) { p.d = null; continue; } float fr = (float) (p.p - q); a += (p.d[q] + (p.d[q + 1] - p.d[q]) * fr) / 32768f * soundVol; p.p += p.r; }
            float ab = Math.abs(a);
            lp = Math.max(ab, lp * .9996f); float w2 = lp > .86f ? .86f / lp : 1; lim += (w2 - lim) * (w2 < lim ? .07f : .0004f); float q2 = lb[lbP]; lb[lbP] = a; a = q2 * lim; if (++lbP == LA) lbP = 0;
            if (a > .9f || a < -.9f) a = a > 0 ? .9f + .08f * Dsp.soft((a - .9f) * 12) : -.9f + .08f * Dsp.soft((a + .9f) * 12); else if (a != a) a = 0;
            ab = Math.abs(a); if (ab > up) up = ab; y[i] = a;
        }
        if (cancel) aec.send(y, n);
        for (int i = 0; i < n; i++) out[i] = (short) (Math.max(-.98f, Math.min(.98f, y[i])) * 32767);
        outLevel = Math.max(up, outLevel * (1 - Math.min(1, n / (sr * 0.12f))));
    }
    /** call from any thread except the audio one before setting later */
    public void prepareLater() { if (store == null) store = new short[(int) (sr * 30)]; }
    /** listens to a whole sentence, and only then plays it: the microphone is closed meanwhile, so no echo is possible */
    void hearLater(float[] x, int n) {
        if (laterState == 2) { for (int i = 0; i < n; i++) x[i] = sPos + i < sLen ? store[sPos + i] / 32768f : 0; sPos += n; if (sPos > sLen + sr * .45f) { laterState = 0; sLen = 0; vad = 0; preP = 0; java.util.Arrays.fill(preR, 0); } return; }
        boolean can = open && !muted && chime <= 0;
        for (int i = 0; i < n; i++) {
            float a = Math.abs(x[i]); vad += (a - vad) * (a > vad ? .01f : .0008f); boolean loud = can && vad > Math.max(.010f, nFloor * 4);
            if (laterState == 0) { preR[preP] = can ? x[i] : 0; if (++preP == preR.length) preP = 0; talkN = loud ? talkN + 1 : 0; if (talkN > sr * .05f) { laterState = 1; quiet = 0; sLen = 0; for (int k = 0; k < preR.length; k++) store[sLen++] = (short) (preR[(preP + k) % preR.length] * 32000); } }
            else { if (sLen < store.length) store[sLen++] = (short) (Math.max(-1, Math.min(1, x[i])) * 32000); quiet = loud ? 0 : quiet + 1; if (quiet > sr * .65f || sLen >= store.length || !can) { sLen = Math.max(0, sLen - (int) (quiet > sr * .3f ? sr * .3f : 0)); sPos = 0; laterState = 2; for (int k = i; k < n; k++) x[k] = 0; break; } }
            x[i] = 0;
        }
        if (laterState != 2) for (int i = 0; i < n; i++) x[i] = 0;
    }
    void align(Chain c) { if (c == null) return; Shift[] s = {c.s0, c.s1, c.s2}; for (Shift q : s) if (q != null) { q.pos = track.w; q.centre = track.w; } }
    void mixInto(Chain c, int o, int m, float g, float f0, float f1) {
        for (int i = 0; i < m; i++) z[i] = 0; c.run2(x, o, z, m, t1);
        float d = (f1 - f0) / m; for (int i = 0; i < m; i++) y[o + i] += z[i] * g * (f0 + d * i);
    }
    void reduce(float[] a, int n) {
        for (int i = 0; i < n; i++) {
            float b = Math.abs(a[i]); nEnv += (b - nEnv) * (b > nEnv ? 0.02f : 0.0007f);
            if (nEnv < nFloor) nFloor += (nEnv - nFloor) * 0.0008f; else nFloor += nFloor * 0.0000018f; if (nFloor < 0.0003f) nFloor = 0.0003f; if (nFloor > 0.008f) nFloor = 0.008f;
            float r = nEnv / (nFloor * 3.2f), t = r >= 1 ? 1 : Math.max(0.06f, r * r); nGain += (t - nGain) * (t > nGain ? 0.008f : 0.0002f);
            // hiss is removed first, then the rest
            splitLp += (a[i] - splitLp) * 0.35f; float hiss = a[i] - splitLp; a[i] = splitLp * nGain + hiss * nGain * nGain;
        }
    }

    /** Finds a whistle (one narrow tone that keeps standing out) and cuts exactly that frequency. */
    static final class Howl {
        static final int F = 1024; final float sr; final int dec; final float[] ring = new float[F], re = new float[F], im = new float[F], hann = new float[F]; int p = 0, since = 0, dc = 0; float da = 0; int lastBin = -1, streak = 0; float lastMag; volatile int count = 0;
        final Dsp.Biquad[] nt = new Dsp.Biquad[8]; final float[] nf = new float[8]; final int[] age = new int[8];
        Howl(float sr) { this.sr = sr; dec = sr > 30000 ? 2 : 1; for (int i = 0; i < 8; i++) nt[i] = new Dsp.Biquad(); for (int i = 0; i < F; i++) hann[i] = 0.5f - 0.5f * (float) Math.cos(2 * Math.PI * i / F); }
        void run(float[] x, int n) {
            for (int i = 0; i < n; i++) { da += x[i]; if (++dc == dec) { ring[p++ & (F - 1)] = da / dec; da = 0; dc = 0; since++; } }
            if (since >= F / 4) { since = 0; look(); }
            for (int k = 0; k < 8; k++) if (age[k] > 0) { nt[k].run(x, n); age[k] -= n; if (age[k] <= 0) { age[k] = 0; } }
        }
        void look() {
            float e = 0; for (int i = 0; i < F; i++) { float v = ring[(p + i) & (F - 1)]; e += v * v; re[i] = v * hann[i]; im[i] = 0; }
            if (e / F < 4e-5f) { streak = 0; lastBin = -1; return; }
            fft(re, im); float tot = 0, pk = 0; int b = 0; float hz = sr / dec / F; int lo = (int) (180 / hz);
            for (int i = lo; i < F / 2 - 2; i++) { float m = re[i] * re[i] + im[i] * im[i]; re[i] = m; tot += m; if (m > pk) { pk = m; b = i; } }
            if (b < lo + 2) { streak = 0; return; }
            float near = 0; for (int i = b - 2; i <= b + 2; i++) near += re[i]; float h2 = 0; if (2 * b + 2 < F / 2 - 2) for (int i = 2 * b - 2; i <= 2 * b + 2; i++) h2 += re[i];
            boolean tone = near > 0.80f * tot && h2 < 0.02f * near;
            if (tone && Math.abs(b - lastBin) <= 1) { streak++; } else streak = tone ? 1 : 0; lastBin = b;
            if (streak >= 7) { streak = 3; float a = (float) Math.sqrt(re[b - 1]), c = (float) Math.sqrt(re[b + 1]), m = (float) Math.sqrt(re[b]); float d = 0.5f * (a - c) / (a - 2 * m + c - 1e-9f); cut((b + d) * hz); }
        }
        void cut(float f) {
            int k = -1; for (int i = 0; i < 8; i++) if (age[i] > 0 && Math.abs(nf[i] - f) < f * 0.03f) k = i;
            if (k < 0) for (int i = 0; i < 8; i++) if (k < 0 || age[i] < age[k]) k = i;
            if (age[k] <= 0) { nt[k].z1 = 0; nt[k].z2 = 0; } nf[k] = f; nt[k].notch(sr, f, 7); age[k] = (int) (sr * 25); count++;
        }
        static void fft(float[] re, float[] im) {
            int n = re.length; for (int i = 1, j = 0; i < n; i++) { int b = n >> 1; for (; (j & b) != 0; b >>= 1) j ^= b; j ^= b; if (i < j) { float t = re[i]; re[i] = re[j]; re[j] = t; t = im[i]; im[i] = im[j]; im[j] = t; } }
            for (int l = 2; l <= n; l <<= 1) { int st = 4096 / l; for (int i = 0; i < n; i += l) for (int k = 0; k < l / 2; k++) { float c = Dsp.SIN[(k * st + 1024) & 4095], s = -Dsp.SIN[k * st]; int a = i + k, b = a + l / 2; float r = re[b] * c - im[b] * s, q = re[b] * s + im[b] * c; re[b] = re[a] - r; im[b] = im[a] - q; re[a] += r; im[a] += q; } }
        }
    }
    /** Moves the sound up by 5 Hz: inaudible in speech, but it keeps a whistle from building up. */
    static final class FreqShift {
        static final float[] A = {0.6923878f, 0.9360654322959f, 0.9882295226860f, 0.9987488452737f}, B = {0.4021921162426f, 0.8561710882420f, 0.9722909545651f, 0.9952884791278f};
        final float[][] a = new float[4][4], b = new float[4][4]; float ph = 0, d1 = 0; final float inc;
        FreqShift(float sr) { inc = 5f / sr; }
        static float ap(float[] z, float c, float x) { float q = c * c, y = q * (x + z[3]) - z[1]; z[1] = z[0]; z[0] = x; z[3] = z[2]; z[2] = y + 1e-20f; return y; }
        void run(float[] y, int n) {
            for (int i = 0; i < n; i++) {
                float p = y[i], q = y[i]; for (int k = 0; k < 4; k++) { p = ap(a[k], A[k], p); q = ap(b[k], B[k], q); }
                float I = d1; d1 = p; ph += inc; if (ph > 1) ph -= 1; float s = Dsp.sin(ph), c = Dsp.sin(ph + 0.25f); y[i] = I * c + q * s * SIGN;
            }
        }
        static float SIGN = 1;
    }
}
