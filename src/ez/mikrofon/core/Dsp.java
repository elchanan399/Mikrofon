package ez.mikrofon.core;
/** Small building blocks. */
final class Dsp {
    static final float PI = (float) Math.PI;
    static final float[] SIN = new float[4097];
    static { for (int i = 0; i <= 4096; i++) SIN[i] = (float) Math.sin(2 * Math.PI * i / 4096); }
    /** phase in 0..1 */
    static float sin(float p) { p -= (int) p; if (p < 0) p += 1; float x = p * 4096; int i = (int) x; if (i > 4095) i = 4095; return SIN[i] + (SIN[i + 1] - SIN[i]) * (x - i); }
    static float soft(float x) { if (x > 3) return 1; if (x < -3) return -1; float s = x * x; return x * (27 + s) / (27 + 9 * s); }
    static float db(float d) { return (float) Math.pow(10, d / 20); }

    static final class Rng { int s = 22222; float next() { s ^= s << 13; s ^= s >>> 17; s ^= s << 5; return s * 4.6566129e-10f; } }

    static final class Biquad {
        float b0 = 1, b1, b2, a1, a2, z1, z2; boolean on = false;
        void set(double B0, double B1, double B2, double A0, double A1, double A2) { b0 = (float) (B0 / A0); b1 = (float) (B1 / A0); b2 = (float) (B2 / A0); a1 = (float) (A1 / A0); a2 = (float) (A2 / A0); on = true; }
        void hp(double sr, double f, double q) { double w = 2 * Math.PI * Math.min(f, sr * .45) / sr, c = Math.cos(w), a = Math.sin(w) / (2 * q); set((1 + c) / 2, -(1 + c), (1 + c) / 2, 1 + a, -2 * c, 1 - a); }
        void lp(double sr, double f, double q) { double w = 2 * Math.PI * Math.min(f, sr * .45) / sr, c = Math.cos(w), a = Math.sin(w) / (2 * q); set((1 - c) / 2, 1 - c, (1 - c) / 2, 1 + a, -2 * c, 1 - a); }
        void peak(double sr, double f, double q, double dB) { double A = Math.pow(10, dB / 40), w = 2 * Math.PI * f / sr, c = Math.cos(w), a = Math.sin(w) / (2 * q); set(1 + a * A, -2 * c, 1 - a * A, 1 + a / A, -2 * c, 1 - a / A); }
        void notch(double sr, double f, double q) { double w = 2 * Math.PI * f / sr, c = Math.cos(w), a = Math.sin(w) / (2 * q); set(1, -2 * c, 1, 1 + a, -2 * c, 1 - a); }
        void shelf(double sr, double f, double dB, boolean high) {
            double A = Math.pow(10, dB / 40), w = 2 * Math.PI * f / sr, c = Math.cos(w), s = Math.sin(w) / 2 * Math.sqrt(2), k = 2 * Math.sqrt(A) * s;
            if (high) set(A * ((A + 1) + (A - 1) * c + k), -2 * A * ((A - 1) + (A + 1) * c), A * ((A + 1) + (A - 1) * c - k), (A + 1) - (A - 1) * c + k, 2 * ((A - 1) - (A + 1) * c), (A + 1) - (A - 1) * c - k);
            else set(A * ((A + 1) - (A - 1) * c + k), 2 * A * ((A - 1) - (A + 1) * c), A * ((A + 1) - (A - 1) * c - k), (A + 1) + (A - 1) * c + k, -2 * ((A - 1) + (A + 1) * c), (A + 1) + (A - 1) * c - k);
        }
        float run(float x) { float y = b0 * x + z1; z1 = b1 * x - a1 * y + z2 + 1e-20f; z2 = b2 * x - a2 * y; return y; }
        float w1, w2; float run2(float x) { float y = b0 * x + w1; w1 = b1 * x - a1 * y + w2 + 1e-20f; w2 = b2 * x - a2 * y; return y; }
        void run(float[] x, int n) { if (on) for (int i = 0; i < n; i++) x[i] = run(x[i]); }
    }

    /** Eight-line feedback delay network. */
    static final class Reverb {
        final float[][] d = new float[8][]; final int[] p = new int[8]; final float[] lp = new float[8], g = new float[8], o = new float[8]; final float damp; final Biquad pre = new Biquad();
        Reverb(float sr, float size, float damp) {
            int[] b = {1423, 1637, 1847, 2069, 2297, 2521, 2749, 2969}; this.damp = 0.15f + damp * 0.6f; double t60 = 0.35 + size * size * 3.2;
            for (int i = 0; i < 8; i++) { int n = (int) (b[i] * (0.45 + size) * sr / 48000) | 1; d[i] = new float[n]; g[i] = (float) Math.pow(10, -3.0 * n / sr / t60); }
            pre.hp(sr, 160, 0.7);
        }
        float run(float in) {
            float x = pre.run(in) * 0.35f, sum = 0, out = 0;
            for (int i = 0; i < 8; i++) { float v = d[i][p[i]]; lp[i] += (v - lp[i]) * (1 - damp) + 1e-20f; o[i] = lp[i] * g[i]; sum += o[i]; out += (i & 1) == 0 ? v : -v; }
            sum *= 0.25f;
            for (int i = 0; i < 8; i++) { d[i][p[i]] = x + o[i] - sum; if (++p[i] >= d[i].length) p[i] = 0; }
            return out * 0.9f;
        }
    }

    static final class Comp {
        final float thr, ratio, make, att, rel; float env;
        Comp(float sr, float amt) { thr = db(-14 - 16 * amt); ratio = 0.35f + 0.45f * amt; make = (float) Math.pow(db(-14) / thr, 0.75f * ratio); att = 1 - (float) Math.exp(-1 / (0.004 * sr)); rel = 1 - (float) Math.exp(-1 / (0.12 * sr)); }
        void run(float[] x, int n) {
            float g = 1;
            for (int i = 0; i < n; i++) {
                float a = Math.abs(x[i]); env += (a - env) * (a > env ? att : rel);
                if ((i & 7) == 0) g = env > thr ? (float) Math.pow(thr / env, ratio) : 1;
                x[i] *= g * make;
            }
        }
    }
}
