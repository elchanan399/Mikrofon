package ez.mikrofon.core;
/** Noise isolation for recordings: learns the steady noise of the room, removes it, and evens out quiet and loud speech. */
public final class Clean {
    static final int F = 1024, H = 256; final float[] in = new float[F], ola = new float[F], win = new float[F], re = new float[F], im = new float[F], ps = new float[F / 2 + 1], noise = new float[F / 2 + 1], prev = new float[F / 2 + 1], gs = new float[F / 2 + 1]; final float[][] mins = new float[8][F / 2 + 1]; final float[] cur = new float[F / 2 + 1]; int mi = 0, mc = 0, fill = 0; long frames = 0; final int span; final Dsp.Biquad hp = new Dsp.Biquad(); boolean speech = false; float lev = .15f, gain = 1; final float sr;
    public Clean(float sr) { this.sr = sr; for (int i = 0; i < F; i++) win[i] = (float) Math.sqrt(.5 - .5 * Math.cos(2 * Math.PI * i / F)); for (float[] m : mins) java.util.Arrays.fill(m, 1e9f); java.util.Arrays.fill(cur, 1e9f); java.util.Arrays.fill(gs, 1); span = (int) (sr * .2f / H); hp.hp(sr, 90, .7); }
    /** in place; the result is F samples late */
    public void run(short[] d, int n) {
        for (int i = 0; i < n; i++) { in[F - H + fill] = hp.run(d[i] / 32768f); float y = ola[fill] * gain; float a = Math.abs(y); if (speech) lev += (a - lev) * (a > lev ? .002f : .00002f); float want = Math.max(1, Math.min(9, .22f / Math.max(.004f, lev))); gain += (want - gain) * (want < gain ? .002f : .00002f); y = Dsp.soft(y * .95f); d[i] = (short) (Math.max(-1, Math.min(1, y)) * 32000); if (++fill == H) { fill = 0; frame(); } }
    }
    void frame() {
        for (int i = 0; i < F; i++) { re[i] = in[i] * win[i]; im[i] = 0; } System.arraycopy(in, H, in, 0, F - H); Engine.Howl.fft(re, im);
        for (int k = 0; k <= F / 2; k++) { float q = re[k] * re[k] + im[k] * im[k]; ps[k] += (q - ps[k]) * (frames < 3 ? 1 / (1f + frames) : .12f); if (ps[k] < cur[k]) cur[k] = ps[k]; float m = cur[k]; for (float[] z : mins) if (z[k] < m) m = z[k]; noise[k] = m * 2.5f + 1e-9f; float post = q / noise[k], prio = .94f * prev[k] + .06f * Math.max(0, post - 1), g = prio / (1 + prio); prev[k] = g * g * post; g = Math.max(.09f, g); gs[k] += (g - gs[k]) * .6f; }
        float a = 0, b = 0; for (int k = 5; k < 90; k++) { a += ps[k] * gs[k]; b += noise[k]; } speech = a > b * 1.5f;
        for (int k = 0; k <= F / 2; k++) { float g = gs[k]; if (k > 1 && k < F / 2 - 1) g = (gs[k - 1] + 2 * g + gs[k + 1]) * .25f; re[k] *= g; im[k] *= -g; if (k > 0 && k < F / 2) { re[F - k] = re[k]; im[F - k] = -im[k]; } } // conjugate spectrum + forward transform = inverse
        Engine.Howl.fft(re, im); System.arraycopy(ola, H, ola, 0, F - H); java.util.Arrays.fill(ola, F - H, F, 0); for (int i = 0; i < F; i++) ola[i] += re[i] * win[i] / F * .5f;
        frames++; if (++mc >= span) { mc = 0; System.arraycopy(cur, 0, mins[mi], 0, cur.length); mi = (mi + 1) % mins.length; java.util.Arrays.fill(cur, 1e9f); }
    }
}
