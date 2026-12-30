package ez.mikrofon.core;
/** One complete voice, built from a V. */
final class Chain {
    static final int SUB = 64;
    final V v; final float sr; final Shift s0, s1, s2; final Dsp.Biquad hp = new Dsp.Biquad(), hp2 = new Dsp.Biquad(), lp = new Dsp.Biquad(), lp2 = new Dsp.Biquad(), lo = new Dsp.Biquad(), mi = new Dsp.Biquad(), hi = new Dsp.Biquad(), nz = new Dsp.Biquad();
    final Dsp.Comp comp; final Dsp.Reverb rev; final Space space; final Track trk; final float[] echo, comb; int ep = 0, cp = 0; float elp = 0; final Dsp.Rng r = new Dsp.Rng();
    float rp, tp, cph, wp, held, env; int hc = 0; float b1, b2; final float driveG, driveN, steps;
    Chain(V v, Track t) {
        this.v = v; trk = t; sr = t.sr; space = v.space > 0 ? new Space(sr, v.space) : null; boolean sh = v.pitch != 0 || v.formant != 1 || v.mono > 0 || v.vibSt > 0 || v.jitter > 0 || v.whisper > 0 || v.drift > 0 || v.tune;
        s0 = sh ? new Shift(t, v, 0) : null; s1 = v.h1g > 0 ? new Shift(t, v, v.h1) : null; s2 = v.h2g > 0 ? new Shift(t, v, v.h2) : null;
        hp.hp(sr, v.hp, 0.7); if (v.hp > 200) hp2.hp(sr, v.hp, 0.7); if (v.lp > 0) { lp.lp(sr, v.lp, 0.7); lp2.lp(sr, v.lp, 0.7); }
        if (v.low != 0) lo.shelf(sr, 190, v.low, false); if (v.mid != 0) mi.peak(sr, v.midF, v.midQ, v.mid); if (v.high != 0) hi.shelf(sr, 5000, v.high, true);
        comp = v.comp > 0 ? new Dsp.Comp(sr, v.comp) : null; rev = v.revMix > 0 ? new Dsp.Reverb(sr, v.revSize, v.revDamp) : null;
        echo = v.echoMix > 0 ? new float[Math.max(64, (int) (v.echoMs * sr / 1000))] : null; comb = v.combMix > 0 ? new float[4096] : null;
        driveG = 1 + v.drive * v.drive * 28 + v.drive * 4; driveN = 1 / (float) Math.pow(driveG, 0.72); steps = v.bits > 0 ? (float) Math.pow(2, v.bits - 1) : 0; nz.peak(sr, 2500, 0.6, 8);
    }
    /** x is the live input of this block (already pushed to the track), y receives the result */
    void run2(float[] x, int off, float[] y, int n, float[] tmp) {
        for (int i = 0; i < n; i++) tmp[i] = s0 == null ? x[off + i] : 0;
        if (s0 != null) s0.run(tmp, 0, n, 1); if (s1 != null) s1.run(tmp, 0, n, v.h1g); if (s2 != null) s2.run(tmp, 0, n, v.h2g);
        hp.run(tmp, n); hp2.run(tmp, n);
        if (comp != null) comp.run(tmp, n);
        for (int i = 0; i < n; i++) {
            float a = tmp[i]; float ab = Math.abs(a); env += (ab - env) * (ab > env ? 0.01f : 0.0004f);
            if (v.ringMix > 0) { rp += v.ring / sr; if (rp > 1) rp -= 1; a = a * (1 - v.ringMix) + a * Dsp.sin(rp) * v.ringMix * 1.7f; }
            if (v.trem > 0) { tp += v.tremHz / sr; if (tp > 1) tp -= 1; a *= 1 - v.trem * (0.5f + 0.5f * Dsp.sin(tp)); }
            else if (v.chop > 0) { tp += v.tremHz / sr; if (tp > 1) tp -= 1; float s = Dsp.soft(Dsp.sin(tp) * 5); a *= 1 - v.chop * (0.5f + 0.5f * s); }
            if (v.noise > 0) a += nz.run(r.next()) * v.noise * (0.004f + env * 0.10f);
            if (v.drive > 0) a = Dsp.soft(a * driveG) * driveN;
            if (v.hold > 0) { if (hc-- <= 0) { hc = v.hold - 1; held = a; } a = held; }
            if (steps > 0) a = Math.round(a * steps) / steps;
            if (comb != null) {
                cph += v.combHz / sr; if (cph > 1) cph -= 1; float dl = v.combMs * sr / 1000 * (1 + v.combDep * 0.9f * Dsp.sin(cph)); if (dl < 2) dl = 2; if (dl > 4090) dl = 4090;
                float rd = cp - dl + 4096; int ri = (int) rd; float fr = rd - ri; float d = comb[ri & 4095] * (1 - fr) + comb[(ri + 1) & 4095] * fr;
                comb[cp & 4095] = a + d * v.combFb; cp = (cp + 1) & 4095; a = (a * (1 - v.combMix * 0.5f) + d * v.combMix) * 0.85f;
            }
            if (v.wahHz > 0) { wp += v.wahHz / sr; if (wp > 1) wp -= 1; float fc = 380 + 850 * (0.5f + 0.5f * Dsp.sin(wp)); float f = 2 * Dsp.sin(fc / sr * 0.5f); b2 += f * b1; float h = a - b2 - 0.45f * b1; b1 += f * h; a = b2 * 0.9f + a * 0.12f; }
            tmp[i] = a;
        }
        lp.run(tmp, n); lp2.run(tmp, n); lo.run(tmp, n); mi.run(tmp, n); hi.run(tmp, n);
        for (int i = 0; i < n; i++) {
            float a = tmp[i], o = a;
            if (echo != null) { float d = echo[ep]; elp += (d - elp) * 0.45f; echo[ep] = a + elp * v.echoFb + 1e-20f; if (++ep >= echo.length) ep = 0; o += d * v.echoMix; }
            if (rev != null) o = o * (1 - v.revMix * 0.35f) + rev.run(o) * v.revMix;
            if (space != null) o = space.run(o, trk.live && !(v.id.equals("pa")));
            y[i] += o * v.gain;
        }
    }
}
