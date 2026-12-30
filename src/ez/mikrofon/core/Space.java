package ez.mikrofon.core;
/** A real place: its own first reflections, its own tail, and quiet sounds that belong there. */
final class Space {
    // kind: 1 cave 2 hall 3 heichal 4 stairs 5 water 6 mountains 7 pipe 8 pool 9 bathroom 10 stadium 11 closet
    static final float[][] TAPS = {null,
        {83, .34f, 171, .46f, 263, .30f, 397, .34f, 611, .24f, 905, .14f}, {23, .34f, 41, .30f, 59, .26f, 83, .22f, 113, .17f}, {9, .36f, 17, .32f, 27, .26f, 39, .22f, 55, .16f},
        {37, .62f, 74, .52f, 111, .43f, 148, .35f, 185, .29f, 222, .23f, 259, .18f, 296, .14f, 333, .11f}, {13, .3f, 29, .25f}, {620, .60f, 1180, .42f, 1790, .29f, 2480, .19f}, {13, .55f, 26, .45f, 39, .36f, 52, .28f, 65, .2f},
        {31, .38f, 49, .36f, 71, .32f, 97, .28f, 137, .24f, 181, .18f}, {3.1f, .55f, 5.3f, .5f, 8.9f, .45f, 13.7f, .4f, 19, .32f, 27, .25f}, {190, .52f, 345, .42f, 520, .33f, 790, .22f, 1090, .13f}, {1.3f, .7f, 2.3f, .6f, 3.7f, .45f}};
    //                          t60  highs  low cut  dry   early  tail
    static final float[][] ROOM = {null, {5.2f, 2300, 90, .62f, .8f, 1.0f}, {2.7f, 6000, 140, .72f, .7f, .62f}, {1.25f, 3300, 80, .85f, .7f, .42f}, {2.0f, 9500, 420, .55f, .95f, .5f}, {.9f, 700, 60, .9f, .4f, .35f}, {1.4f, 2600, 200, .85f, 1, .07f},
        {1.2f, 2900, 260, .45f, .9f, .45f}, {3.6f, 8200, 260, .52f, .75f, .85f}, {.8f, 11000, 330, .6f, .85f, .7f}, {2.3f, 3000, 260, .6f, .95f, .3f}, {.12f, 1500, 120, .55f, .9f, 0}};
    final int kind; final float sr; final float[] buf; int p = 0; final int[] td; final float[] tg, tl, ts; final float dry, early, late; final Dsp.Biquad hp = new Dsp.Biquad(), lp = new Dsp.Biquad();
    final float[][] ap = new float[4][]; final int[] ai = new int[4]; final float[][] d = new float[8][]; final int[] di = new int[8]; final float[] g = new float[8], st = new float[8], o = new float[8]; final float damp; final Dsp.Rng r = new Dsp.Rng(); float mod = 0;
    // ambience
    int next; float ph, fq, fs, en, dec, n1, n2, n3, sw, sp; float amp = 0;
    Space(float sr, int kind) {
        this.sr = sr; this.kind = kind; float[] t = TAPS[kind], c = ROOM[kind]; int n = t.length / 2; td = new int[n]; tg = new float[n]; tl = new float[n]; ts = new float[n]; int mx = 0;
        for (int i = 0; i < n; i++) { td[i] = (int) (t[2 * i] * sr / 1000); tg[i] = t[2 * i + 1]; mx = Math.max(mx, td[i]); tl[i] = kind == 6 ? .42f / (1 + i * .75f) : kind == 1 ? .4f / (1 + i * .3f) : kind == 10 ? .4f / (1 + i * .25f) : 1 / (1 + i * .06f); }
        buf = new float[mx + 2]; hp.hp(sr, c[2], .7); lp.lp(sr, Math.min(c[1], sr * .42f), .7); dry = c[3]; early = c[4]; late = c[5]; float size = kind == 9 ? .35f : kind == 3 ? .7f : kind == 7 ? .5f : 1.15f; int[] al = {211, 337, 509, 769}, b = {1423, 1637, 1847, 2069, 2297, 2521, 2749, 2969};
        for (int i = 0; i < 4; i++) ap[i] = new float[(int) (al[i] * Math.min(1, size) * sr / 48000) | 1];
        for (int i = 0; i < 8; i++) { int k = (int) (b[i] * size * sr / 48000) | 1; d[i] = new float[k]; g[i] = (float) Math.pow(10, -3.0 * k / sr / c[0]); } damp = (float) Math.exp(-2 * Math.PI * Math.min(c[1] * 1.5f, sr * .4f) / sr); next = (int) (sr * .4f);
    }
    /** drips, wind, bubbles, splashes, crowd */
    float amb() {
        float a = 0;
        if (kind == 1 || kind == 5 || kind == 8) {
            if (--next <= 0) { float q = Math.abs(r.next()); if (kind == 1) { next = (int) (sr * (.7f + 2.6f * q)); fq = 900 + 1500 * Math.abs(r.next()); fs = 2.2f; dec = 1 / (.022f * sr); en = .10f + .10f * q; } else if (kind == 5) { next = (int) (sr * (.05f + .45f * q * q)); fq = 260 + 700 * Math.abs(r.next()); fs = 9f; dec = 1 / (.035f * sr); en = .03f + .035f * q; } else { next = (int) (sr * (.5f + 1.8f * q)); fq = 500 + 500 * q; fs = 1; dec = 1 / (.12f * sr); en = .05f + .07f * q; } }
            if (en > 1e-4f) { fq += fq * fs / sr; ph += fq / sr; if (ph > 1) ph -= 1; if (kind == 8) { n1 += (r.next() - n1) * .35f; n2 += (n1 - n2) * .08f; a = (n1 - n2) * en * 1.3f; } else a = Dsp.sin(ph) * en; en -= en * dec; }
            if (kind == 5) { n3 += (r.next() - n3) * .012f; a += n3 * .03f; }
        } else if (kind == 6) { sw += .13f / sr; if (sw > 1) sw -= 1; sp += .31f / sr; if (sp > 1) sp -= 1; float k = .45f + .3f * Dsp.sin(sw) + .25f * Dsp.sin(sp); float f = .012f + .03f * k; n1 += (r.next() - n1) * f; n2 += (n1 - n2) * f; n3 += (n2 - n3) * .002f; a = (n2 - n3) * k * .22f; }
        else if (kind == 10) { n1 += (r.next() - n1) * .09f; n2 += (n1 - n2) * .09f; n3 += (n2 - n3) * .03f; if (--next <= 0) { next = (int) (sr * (.08f + .2f * Math.abs(r.next()))); sp = .4f + .6f * Math.abs(r.next()); } sw += (sp - sw) * .0003f; a = (n2 - n3) * sw * .13f; }
        return a;
    }
    float run(float x, boolean live) {
        amp += ((live ? 1 : 0) - amp) * .0002f; float am = amp > .001f ? amb() * amp : 0; float in = x + (kind == 6 || kind == 10 ? 0 : am);
        buf[p] = in; float e = 0; int n = buf.length; for (int i = 0; i < td.length; i++) { int q = p - td[i]; if (q < 0) q += n; ts[i] += (buf[q] - ts[i]) * tl[i] + 1e-20f; e += ts[i] * tg[i]; } if (++p >= n) p = 0;
        float w = lp.run(hp.run(in * .5f + e * .5f)); float out = x * dry + e * early + (kind == 6 || kind == 10 ? am : am * .5f); if (late <= 0) return lp.run2(out);
        for (int i = 0; i < 4; i++) { float[] b = ap[i]; int k = ai[i]; float v = b[k], y = v - .62f * w; b[k] = w + .62f * y; w = y; if (++ai[i] >= b.length) ai[i] = 0; }
        float sum = 0, l = 0; for (int i = 0; i < 8; i++) { float v = d[i][di[i]]; st[i] = v + (st[i] - v) * damp + 1e-20f; o[i] = st[i] * g[i]; sum += o[i]; l += (i & 1) == 0 ? v : -v; } sum *= .25f; w *= .4f; for (int i = 0; i < 8; i++) { d[i][di[i]] = w + o[i] - sum; if (++di[i] >= d[i].length) di[i] = 0; }
        return out + l * late * 1.15f;
    }
}
