package ez.mikrofon.core;
import java.util.Random;
/** The sound board and the announcement chimes. Every sound is computed here, so there are no recordings by anyone else. 48 kHz mono. */
public final class Sounds {
    public static final String[] NAMES = {"מחיאות כפיים", "ניידת משטרה", "אמבולנס", "כבאית", "דינג דונג", "תופים", "בה דום טסס", "צופר", "פעמון", "טעות", "הצלחה", "קפיץ", "משרוקית", "אזעקה", "חללית",
        "רעם", "גשם", "רוח", "גלי ים", "ציפורים", "תרנגול", "סוס דוהר", "פרה", "כלב", "דפיקות בדלת", "חריקת דלת", "שעון מתקתק", "שעון מעורר", "טלפון ישן", "זכוכית נשברת", "מצלמה", "רכבת קיטור", "פעמון אופניים", "צופר אונייה", "התנעת מנוע",
        "בום", "זיקוקים", "בלון מתפוצץ", "לייזר", "נפילה מצחיקה", "מטבעות", "טרומבון עצוב", "לב פועם", "ספירה לאחור", "קסם"};
    public static final String[] GROUPS = {"חגיגה וקהל", "כלי רכב", "טבע וחיות", "בבית", "מצחיק ומשחק"};
    public static final int[][] IN = {{0, 5, 6, 36, 10, 37}, {1, 2, 3, 7, 31, 33, 34, 32, 14}, {15, 16, 17, 18, 19, 20, 21, 22, 23}, {4, 8, 24, 25, 26, 27, 28, 29, 30}, {39, 11, 41, 9, 12, 35, 38, 40, 44, 42, 43, 13}};
    public static final String[] CHIMES = {"טין־טם של בריכה", "דינג דונג", "שלושה צלילים", "ארבעה צלילים", "גונג"};
    static final int SR = 48000; static final short[][] cache = new short[NAMES.length + 10][];
    public static boolean ready(int i) { return cache[i] != null; }
    public static short[] get(int i) { synchronized (("mic-sound-" + i).intern()) { if (cache[i] == null) cache[i] = i < NAMES.length ? make(i) : chime((i - NAMES.length) / 2, (i & 1) != (NAMES.length & 1)); return cache[i]; } }
    /** end: the closing version, played downwards */
    public static short[] chimeOf(int i, boolean end) { return get(NAMES.length + i * 2 + (end ? 1 : 0)); }
    static double s(double p) { return Math.sin(2 * Math.PI * p); }
    static void tone(double[] o, double at, double f, double len, double g, double[] parts, double dec) {
        int a = (int) (at * SR); for (int i = 0; i < len * SR && a + i < o.length; i++) { double t = i / (double) SR, v = 0; for (int k = 0; k < parts.length; k += 2) v += parts[k + 1] * s(f * parts[k] * t) * Math.exp(-t * dec * Math.sqrt(parts[k])); double e = Math.min(1, t * 250) * Math.min(1, (len - t) * 60); o[a + i] += v * g * e; }
    }
    static void drum(double[] o, double at, double f, double g, double dec, double nz, Random r) {
        int a = (int) (at * SR); double ph = 0, lp = 0; for (int i = 0; i < SR * 0.6 && a + i < o.length; i++) { double t = i / (double) SR; ph += f * (1 + 1.8 * Math.exp(-t * 38)) / SR; lp += (r.nextGaussian() - lp) * 0.4; o[a + i] += g * (s(ph) * Math.exp(-t * dec) + nz * lp * Math.exp(-t * dec * 1.7)); }
    }
    static void cymbal(double[] o, double at, double g, double dec, Random r) { int a = (int) (at * SR); double p = 0, q = 0; for (int i = 0; i < SR * 1.6 && a + i < o.length; i++) { double t = i / (double) SR, n = r.nextGaussian(), h = n - p; p = n; q += (h - q) * 0.7; o[a + i] += g * q * Math.exp(-t * dec) * Math.min(1, t * 900); } }
    /** puts a dry sound through a horn speaker standing outdoors */
    static double[] horn(double[] x, double lo, double hi, double drive, double wet) {
        Dsp.Biquad a = new Dsp.Biquad(), b = new Dsp.Biquad(), c = new Dsp.Biquad(); a.hp(SR, lo, .7); b.lp(SR, hi, .7); c.peak(SR, 1500, 1.1, 5); double[] y = new double[x.length]; int[] d = {SR * 21 / 1000, SR * 137 / 1000, SR * 243 / 1000, SR * 391 / 1000}; double[] g = {.30, .24, .16, .10}, z = new double[4];
        for (int i = 0; i < x.length; i++) x[i] = c.run(b.run(a.run((float) Math.tanh(x[i] * drive)))); for (int i = 0; i < x.length; i++) { double v = x[i]; for (int k = 0; k < 4; k++) if (i >= d[k]) { z[k] += (x[i - d[k]] - z[k]) * (.5 - k * .09); v += z[k] * g[k] * wet; } y[i] = v; } return y;
    }
    static double saw(double p) { p -= Math.floor(p); return 2 * p - 1; }
    static double[] applause() {
        int len = SR * 7; double[] o = new double[len]; float[] nz = new float[65536]; Random r = new Random(77); for (int i = 0; i < nz.length; i++) nz[i] = (float) r.nextGaussian();
        for (int c = 0; c < 170; c++) { // every person claps at their own pace, with their own hands, at their own distance
            boolean near = c < 26; double rate = 3.3 + r.nextDouble() * 1.9, f = 650 + Math.pow(r.nextDouble(), 1.4) * 1900, q = .55 + r.nextDouble() * .5, g = near ? .35 + .65 * r.nextDouble() : .09 + .14 * r.nextDouble(), far = near ? 1 : .35 + .3 * r.nextDouble(), t = r.nextDouble() * (near ? .5 : 1.0), end = 4.9 + r.nextDouble() * 1.7, w = 2 * Math.sin(Math.PI * f / SR), dc = Math.exp(-1 / (SR * (.0028 + .0035 * r.nextDouble()))); 
            while (t < end) {
                int a = (int) (t * SR), k = r.nextInt(65536), n = near ? 1500 : 1000; double fade = Math.min(1, .5 + t * 1.2) * (t > end - 1.2 ? .45 + .55 * (end - t) / 1.2 : 1), v = g * fade * (.7 + .6 * r.nextDouble()), e = 1, lo = 0, bp = 0, sm = 0, flam = r.nextDouble() < .5 ? 60 + r.nextInt(130) : -1;
                for (int i = 0; i < n && a + i < len; i++) { if (i == flam) e += .6; double x = nz[(k + i) & 65535] * e * Math.min(1, i / 9.0); e *= dc; lo += w * bp; double h = x - lo - q * bp; bp += w * h; double u = bp + .22 * h; sm += (u - sm) * far; o[a + i] += sm * v; }
                t += (1 / rate) * (.90 + .20 * r.nextDouble());
            }
        }
        Dsp.Reverb rv = new Dsp.Reverb(SR, .42f, .35f); for (int i = 0; i < len; i++) o[i] = o[i] + rv.run((float) o[i]) * .55; return squash(o, 2.6);
    }
    /** keeps single peaks from making everything else quiet */
    static double[] squash(double[] o, double k) { double e = 0; for (double d : o) e += d * d; e = Math.sqrt(e / o.length); for (int i = 0; i < o.length; i++) o[i] = Math.tanh(o[i] / e / k); return o; }
    static double[] siren(int kind) {
        double len = kind == 0 ? 7.2 : kind == 1 ? 6.4 : 7; double[] o = new double[(int) (len * SR)]; double p = 0, p2 = 0, f = 600;
        for (int i = 0; i < o.length; i++) {
            double t = i / (double) SR, tg, v; if (kind == 0) { if (t < 4.4) { double c = (t % 4.4) / 4.4; tg = c < .42 ? 620 + 900 * Math.sin(c / .42 * Math.PI / 2) : 620 + 900 * Math.pow(1 - (c - .42) / .58, 1.25); } else { double c = (t * 3.4) % 1; tg = c < .55 ? 720 + 800 * c / .55 : 1520 - 800 * (c - .55) / .45; } }
            else if (kind == 1) { tg = (t % 1.24) < .62 ? 960 : 720; } else { double c = (t % 3.5) / 3.5; tg = c < .5 ? 380 + 480 * Math.sin(c * Math.PI) : 860 - 480 * (c - .5) * 2; }
            f += (tg - f) * (kind == 1 ? .012 : .004); p += f / SR; p2 += f * 1.0035 / SR; v = kind == 1 ? .6 * Math.tanh(3 * s(p)) + .35 * saw(p) : .75 * saw(p) + .45 * saw(p2);
            if (kind == 2 && t > 2.4 && t < 3.6) { double a = Math.min(1, Math.min((t - 2.4) * 20, (3.6 - t) * 20)); v = v * .5 + a * (saw(t * 233) + saw(t * 294) + saw(t * 349)) * .6; } o[i] = v * Math.min(1, t * 12) * Math.min(1, (len - t) * 2.2);
        }
        return horn(o, kind == 2 ? 240 : 420, 4300, 1.5, 1);
    }
    static short[] chime(int id, boolean end) {
        double[] n; double gap, dec, len; double[] vib = {1, 1, 2, .18, 4, .30, 9.9, .05}, bell = {1, 1, 2, .45, 3, .22, 4.2, .12};
        switch (id) { case 0: n = new double[]{659.3, 523.3}; gap = .62; dec = 1.5; break; case 1: n = new double[]{784, 622.3}; gap = .5; dec = 3; break; case 2: n = new double[]{392, 523.3, 659.3}; gap = .42; dec = 2.2; break; case 3: n = new double[]{523.3, 659.3, 784, 1046.5}; gap = .33; dec = 2.2; break; default: n = new double[]{147}; gap = 0; dec = .9; }
        if (end) { double[] m = new double[n.length]; for (int i = 0; i < n.length; i++) m[i] = n[n.length - 1 - i]; n = m; } len = gap * (n.length - 1) + (id == 4 ? 2.6 : id == 0 ? 1.7 : 1.3); double[] o = new double[(int) (len * SR)];
        for (int i = 0; i < n.length; i++) tone(o, i * gap, n[i], len - i * gap, 1, id == 4 ? new double[]{1, 1, 1.51, .5, 2.02, .6, 2.74, .4, 3.9, .25, 5.3, .15} : id == 1 ? bell : vib, dec); if (id == 0) o = horn(o, 330, 5200, 1.1, 1.5); return norm(o, 26000);
    }
    static short[] norm(double[] o, double pk) { double m = 1e-9; for (double d : o) m = Math.max(m, Math.abs(d)); short[] q = new short[o.length]; int f = SR / 20; for (int i = 0; i < q.length; i++) q[i] = (short) (o[i] / m * pk * Math.min(1, (q.length - 1 - i) / (double) f)); return q; }
    /** filtered noise with a soft start and a natural fall */
    static void noise(double[] o, double at, double len, double lo, double hi, double g, double att, double dec, Random r) {
        Dsp.Biquad a = new Dsp.Biquad(), b = new Dsp.Biquad(); a.hp(SR, lo, .7); b.lp(SR, hi, .7); int s = (int) (at * SR), n = (int) (len * SR);
        for (int i = 0; i < n && s + i < o.length; i++) { double t = i / (double) SR; o[s + i] += b.run(a.run((float) (r.nextDouble() * 2 - 1))) * g * Math.min(1, t / att) * Math.exp(-t * dec) * Math.min(1, (len - t) * 40); }
    }
    /** a tone that glides through the given pitches */
    static void glide(double[] o, double at, double len, double[] f, double g, double bright, double dec) {
        int s = (int) (at * SR), n = (int) (len * SR); double p = 0; for (int i = 0; i < n && s + i < o.length; i++) { double t = i / (double) SR, u = t / len * (f.length - 1); int k = Math.min(f.length - 2, (int) u); p += (f[k] + (f[k + 1] - f[k]) * (u - k)) / SR; o[s + i] += g * (s(p) + bright * s(2 * p) + bright * .6 * s(3 * p)) * Math.min(1, t * 150) * Math.min(1, (len - t) * 60) * Math.exp(-t * dec); }
    }
    /** an animal's throat: a rough buzz shaped by a mouth that opens and closes */
    static void throat(double[] o, double at, double len, double[] f, double[] m1, double q2, double rough, double g, Random r) {
        int s = (int) (at * SR), n = (int) (len * SR); double p = 0, l1 = 0, b1 = 0, l2 = 0, b2 = 0, j = 0; for (int i = 0; i < n && s + i < o.length; i++) {
            double t = i / (double) SR, u = t / len; double x = u * (f.length - 1); int k = Math.min(f.length - 2, (int) x); double y = u * (m1.length - 1); int h = Math.min(m1.length - 2, (int) y); if (i % 90 == 0) j = r.nextGaussian() * rough; p += (f[k] + (f[k + 1] - f[k]) * (x - k)) * (1 + j) / SR; double v = saw(p) + r.nextGaussian() * rough * 2, w = 2 * Math.sin(Math.PI * (m1[h] + (m1[h + 1] - m1[h]) * (y - h)) / SR);
            l1 += w * b1; b1 += w * (v - l1 - .22 * b1); double w2 = w * q2; l2 += w2 * b2; b2 += w2 * (v - l2 - .25 * b2); o[s + i] += g * (b1 + .6 * b2) * Math.min(1, t * 45) * Math.min(1, (len - t) * 22); }
    }
    static double[] sec(double s) { return new double[(int) (s * SR)]; }
    static double[] space(double[] o, float size, double wet) { Dsp.Reverb v = new Dsp.Reverb(SR, size, .4f); for (int i = 0; i < o.length; i++) o[i] += v.run((float) o[i]) * wet; return o; }
    static double[] more(int id, Random r) {
        double[] o; double[] ring = {1, 1, 2.7, .6, 5.2, .35, 8.1, .2};
        switch (id) {
            case 15: o = sec(5.5); noise(o, .1, .5, 300, 6000, 1.1, .002, 11, r); noise(o, .22, .4, 200, 3000, .9, .002, 9, r); for (int i = 0; i < 14; i++) noise(o, .2 + i * .26 + r.nextDouble() * .15, 1.4, 25, 90 + 260 * r.nextDouble() * Math.exp(-i * .15), 7.5 * Math.exp(-i * .17), .05, 2.2, r); return space(o, .9f, .8);
            case 16: { o = sec(6); noise(o, 0, 6, 900, 9000, .16, .5, 0, r); noise(o, 0, 6, 150, 900, .10, .5, 0, r); for (int i = 0; i < 1100; i++) { double f = 900 + 3800 * r.nextDouble(); glide(o, r.nextDouble() * 5.8, .012 + .018 * r.nextDouble(), new double[]{f, f * 1.25}, .05 + .22 * Math.pow(r.nextDouble(), 4), 0, 60); } for (int i = 0; i < SR / 3; i++) o[o.length - 1 - i] *= i / (SR / 3.0); return o; }
            case 17: { o = sec(6); double l = 0, b = 0, l2 = 0, b2 = 0; for (int i = 0; i < o.length; i++) { double t = i / (double) SR, k = .5 + .3 * s(.21 * t) + .2 * s(.53 * t + .3), n = r.nextGaussian(), w = 2 * Math.PI * (230 + 420 * k) / SR, w2 = 2 * Math.PI * (700 + 900 * k) / SR; l += w * b; b += w * (n - l - .12 * b); l2 += w2 * b2; b2 += w2 * (n - l2 - .08 * b2); o[i] = (b + .25 * b2 * k) * k * k * Math.min(1, t) * Math.min(1, 6 - t); } return o; }
            case 18: { o = sec(7); double a = 0, b = 0, c = 0; for (int i = 0; i < o.length; i++) { double t = i / (double) SR, n = r.nextGaussian(), e = 0; for (double q = 0; q < 7; q += 3.3) { double d = t - q; if (d > 0) e += d < 1.5 ? Math.pow(d / 1.5, 2) : Math.exp(-(d - 1.5) * 1.3); } a += (n - a) * (.03 + .33 * Math.min(1, e)); b += (n - b) * .02; c += (b - c) * .02; o[i] = (a * .5 * e + c * 2.2 * (.3 + e)) * Math.min(1, t * 2) * Math.min(1, (7 - t) * 1.5); } return o; }
            case 19: o = sec(5); for (int b = 0; b < 4; b++) { double base = 2300 + b * 620, t = b * .37; while (t < 4.6) { int n = 2 + r.nextInt(6); double d = .05 + .06 * r.nextDouble(), up = 1 + (r.nextDouble() - .4) * .5; for (int i = 0; i < n && t < 4.8; i++) { glide(o, t, d, new double[]{base, base * up, base * (.9 + .2 * r.nextDouble())}, .5 / (1 + b * .4), .05, 6); t += d + .03; } t += .3 + r.nextDouble() * 1.1; } } return space(o, .6f, .35);
            case 20: o = sec(2.6); throat(o, .05, .16, new double[]{430, 620}, new double[]{800, 1300}, 2.1, .03, .8, r); throat(o, .26, .14, new double[]{600, 720}, new double[]{1000, 1500}, 2.1, .03, .9, r); throat(o, .45, .22, new double[]{700, 860}, new double[]{1200, 1700}, 2, .03, 1, r); throat(o, .70, 1.25, new double[]{900, 980, 960, 900, 700, 460}, new double[]{1400, 1900, 1800, 1500, 900}, 1.9, .035, 1.1, r); return space(o, .5f, .3);
            case 21: o = sec(4.2); for (int i = 0; i < 11; i++) { double g = Math.sin(Math.PI * (i + 1) / 12.0); double[] d = {0, .085, .17}; for (int k = 0; k < 3; k++) { double t = i * .36 + d[k] + r.nextDouble() * .008; tone(o, t, 95 + k * 14, .09, g * (k == 2 ? 1.2 : .9), new double[]{1, 1, 2.3, .4}, 45); noise(o, t, .05, 500, 2600, g * .9, .001, 75, r); } } return space(o, .35f, .25);
            case 22: o = sec(2.4); throat(o, .05, 2.2, new double[]{105, 128, 132, 126, 108, 92}, new double[]{260, 430, 640, 700, 560, 300}, 2.6, .012, 1, r); return space(o, .6f, .25);
            case 23: o = sec(2.2); for (double t : new double[]{.02, .42, 1.15, 1.5}) { throat(o, t, .17, new double[]{260, 430, 330, 210}, new double[]{500, 950, 700, 420}, 1.9, .09, 1, r); noise(o, t, .12, 700, 3500, .35, .004, 28, r); } return space(o, .45f, .3);
            case 24: o = sec(1.8); for (double t : new double[]{.02, .22, .42, .95, 1.12}) { tone(o, t, 165, .16, 1, new double[]{1, 1, 1.62, .7, 2.41, .5, 3.9, .25}, 34); noise(o, t, .03, 400, 3500, .8, .0005, 160, r); } return space(o, .3f, .4);
            case 25: { o = sec(2.6); double p = 0, l = 0, b = 0, l2 = 0, b2 = 0; for (int i = 0; i < o.length; i++) { double t = i / (double) SR, f = 38 + 95 * Math.pow(Math.sin(Math.PI * Math.min(1, t / 2.4)), 1.6) + 16 * s(1.7 * t); p += f * (1 + .04 * r.nextGaussian()) / SR; double x = p >= 1 ? 1 : 0; if (p >= 1) p -= 1; double w = 2 * Math.PI * (850 + 5 * f) / SR, w2 = 2 * Math.PI * (2100 + 7 * f) / SR; l += w * b; b += w * (x * 9 - l - .07 * b); l2 += w2 * b2; b2 += w2 * (x * 9 - l2 - .06 * b2); o[i] = (b + .6 * b2) * Math.min(1, t * 6) * Math.min(1, (2.6 - t) * 4); } return space(o, .4f, .35); }
            case 26: o = sec(5); for (int i = 0; i < 10; i++) { boolean k = i % 2 == 0; tone(o, .02 + i * .5, k ? 2300 : 1750, .06, .6, new double[]{1, 1, 1.9, .5}, 90); noise(o, .02 + i * .5, .02, 1500, 9000, 1, .0003, 260, r); tone(o, .03 + i * .5, 420, .08, .35, new double[]{1, 1}, 60); } return space(o, .25f, .25);
            case 27: o = sec(3); for (int i = 0; i < 90; i++) { double g = .8 + .2 * r.nextDouble(); tone(o, .02 + i * .031, i % 2 == 0 ? 2050 : 2320, .12, g, ring, 22); } return o;
            case 28: o = sec(4.4); for (int c = 0; c < 2; c++) for (int i = 0; i < 40; i++) tone(o, .02 + c * 2.2 + i * .036, i % 2 == 0 ? 1180 : 1420, .4, .6, ring, 9); return o;
            case 29: o = sec(2.4); noise(o, .01, .16, 1500, 14000, 1.6, .0005, 30, r); for (int i = 0; i < 70; i++) { double t = .01 + Math.pow(r.nextDouble(), 2.2) * 1.5; tone(o, t, 2200 + 6500 * r.nextDouble(), .25, .5 * Math.exp(-t * 1.3) * r.nextDouble(), new double[]{1, 1, 1.47, .6, 2.09, .3}, 26); } return space(o, .3f, .25);
            case 30: o = sec(.7); noise(o, .01, .03, 1200, 9000, 1, .0005, 120, r); tone(o, .01, 900, .03, .5, new double[]{1, 1, 2.2, .5}, 130); noise(o, .10, .05, 900, 7000, .8, .001, 90, r); tone(o, .10, 640, .04, .4, new double[]{1, 1, 2.6, .5}, 110); for (int i = 0; i < 14; i++) noise(o, .2 + i * .018, .012, 2000, 8000, .25, .0005, 200, r); return o;
            case 31: o = sec(6); { double t = .02, g = .34; int k = 0; while (t < 5.7) { noise(o, t, .2, 180, 2600, (k % 4 == 0 ? 1.5 : 1) * .9, .008, 17, r); k++; t += g; g = Math.max(.13, g * .955); } for (double w : new double[]{1.2, 2.0}) for (double f : new double[]{466, 587, 698, 831}) { glide(o, w, w > 1.5 ? 1.5 : .5, new double[]{f * .97, f, f, f * .96}, .28, .25, 0); } noise(o, 1.2, .5, 900, 5000, .25, .03, 0, r); noise(o, 2, 1.5, 900, 5000, .25, .03, 0, r); } return space(o, .6f, .3);
            case 32: o = sec(1.8); for (double t : new double[]{.02, .13, .24, .75, .86, .97}) tone(o, t, 2650, .8, .8, ring, 7); return o;
            case 33: o = sec(4); for (double f : new double[]{87, 110, 131}) { double p = 0; for (int i = 0; i < o.length; i++) { double t = i / (double) SR; p += f * (1 + .002 * s(5 * t)) / SR; o[i] += Math.tanh(2.5 * s(p) + 1.2 * s(2 * p) + .7 * s(3 * p) + .4 * s(5 * p)) * Math.min(1, t * 6) * Math.min(1, (3.2 - t) * 5 > 0 ? (3.2 - t) * 5 : 0); } } return space(o, 1f, .7);
            case 34: { o = sec(4.2); double p = 0; for (int i = 0; i < o.length; i++) { double t = i / (double) SR, f = t < 1.2 ? 9 + 2 * s(3.4 * t) : 26 + 62 * Math.exp(-Math.pow((t - 1.9) * 2.1, 2)) ; p += f * (1 + .03 * r.nextGaussian()) / SR; double q = p - Math.floor(p), k = Math.exp(-q * (t < 1.2 ? 5 : 7)); o[i] = (t < 1.2 ? .55 * (s(180 * t) * k + .3 * r.nextGaussian() * k) : Math.tanh(2.2 * (k * s(2.2 * q) + .45 * k * r.nextGaussian() * .6))) * Math.min(1, t * 20) * Math.min(1, (4.2 - t) * 2); } Dsp.Biquad l = new Dsp.Biquad(); l.lp(SR, 2400, .7); for (int i = 0; i < o.length; i++) o[i] = l.run((float) o[i]); return space(o, .3f, .2); }
            case 35: o = sec(3); drum(o, .02, 48, 1.6, 4, .4, r); noise(o, .02, .5, 60, 3500, 1.6, .001, 12, r); noise(o, .05, 2.4, 30, 320, 3, .02, 2.2, r); return space(o, .9f, .6);
            case 36: o = sec(6); for (double t : new double[]{.05, 1.5, 2.6}) { glide(o, t, .75, new double[]{700, 1500, 2300}, .16, .1, .3); noise(o, t, .75, 1500, 6000, .10, .05, 0, r); double b = t + .85; drum(o, b, 62, 1.1, 8, .6, r); noise(o, b, .7, 200, 5000, 1, .001, 9, r); for (int i = 0; i < 90; i++) { double q = b + .15 + r.nextDouble() * 1.5; noise(o, q, .02, 2500, 11000, .55 * Math.exp(-(q - b) * 1.6), .0004, 190, r); } } return space(o, .8f, .45);
            case 37: o = sec(.8); noise(o, .01, .12, 250, 12000, 2, .0002, 55, r); tone(o, .01, 210, .1, .8, new double[]{1, 1, 1.8, .4}, 45); return space(o, .4f, .35);
            case 38: o = sec(1.3); for (int i = 0; i < 4; i++) glide(o, .01 + i * .28, .24, new double[]{3400, 1300, 500, 180}, .8, .45, 5); return space(o, .4f, .2);
            case 39: o = sec(2.6); { double p = 0; for (int i = 0; i < 1.75 * SR; i++) { double t = i / (double) SR; p += (1750 * Math.exp(-t * .95) + 28 * s(7 * t)) / SR; o[i] = (s(p) + .12 * s(2 * p) + .03 * r.nextGaussian()) * Math.min(1, t * 30) * .7; } drum(o, 1.8, 85, 1.5, 9, .5, r); noise(o, 1.8, .3, 200, 4000, .9, .001, 18, r); for (int i = 0; i < 3; i++) glide(o, 2.0 + i * .13, .1, new double[]{320 - i * 40, 520 - i * 50}, .35, .3, 10); } return o;
            case 40: o = sec(2); for (int i = 0; i < 15; i++) { double t = .02 + i * .085 + r.nextDouble() * .04, f = 3300 + 2100 * r.nextDouble(); tone(o, t, f, .45, .4 + .5 * r.nextDouble(), new double[]{1, 1, 1.42, .7, 2.13, .4}, 13); } return o;
            case 41: { o = sec(3.6); double[] f = {311, 294, 277, 262}; for (int k = 0; k < 4; k++) { double len = k == 3 ? 1.6 : .52, p = 0, l = 0, b = 0; int a = (int) ((.03 + k * .56) * SR); for (int i = 0; i < len * SR && a + i < o.length; i++) { double t = i / (double) SR, v = k == 3 ? 5.5 : 0, q = f[k] * (1 + (k == 3 ? .022 * s(v * t) - .03 * t : 0)); p += q / SR; double x = Math.tanh(1.8 * saw(p)), w = 2 * Math.PI * (420 + 950 * Math.min(1, t * 9) * (k == 3 ? .75 + .25 * s(v * t) : 1 - .5 * t / len)) / SR; l += w * b; b += w * (x - l - .55 * b); o[a + i] += (l + .3 * b) * Math.min(1, t * 35) * Math.min(1, (len - t) * 14); } } return space(o, .45f, .3); }
            case 42: o = sec(4.4); for (int i = 0; i < 5; i++) { tone(o, .03 + i * .86, 58, .22, 1.2, new double[]{1, 1, 2, .5, 3, .25}, 17); tone(o, .30 + i * .86, 72, .18, .8, new double[]{1, 1, 2, .5, 3, .2}, 21); } return o;
            case 43: o = sec(4.6); for (int i = 0; i < 3; i++) tone(o, .02 + i, 880, .2, 1, new double[]{1, 1, 2, .2, 3, .1}, 1); tone(o, 3.02, 1760, 1.3, 1, new double[]{1, 1, 2, .2, 3, .1}, .8); return o;
            default: o = sec(2.6); for (int i = 0; i < 26; i++) { double[] sc = {1046.5, 1174.7, 1318.5, 1568, 1760}; double f = sc[i % 5] * Math.pow(2, i / 5 * .5 >= 2 ? 1 : (i / 5) % 3 * .5 >= 1 ? 1 : 0) * (i > 12 ? 2 : 1); tone(o, .02 + i * .055, f, .9, .4, new double[]{1, 1, 2, .3, 3.01, .15}, 6); } return space(o, .8f, .6);
        }
    }
    static short[] make(int id) {
        Random r = new Random(7 + id); double[] o; double[] bell = {1, 1, 2, .45, 3, .22, 4.2, .12};
        switch (id) {
            case 0: o = applause(); break; case 1: case 2: case 3: o = siren(id - 1); break;
            case 4: o = new double[(int) (SR * 1.5)]; tone(o, 0, 659.3, 1.2, 1, bell, 3.2); tone(o, 0.48, 523.3, 1.0, 1, bell, 3.2); break;
            case 5: { o = new double[(int) (SR * 2.6)]; for (int i = 0; i < 44; i++) drum(o, i * 0.043, 180, 0.25 + i * 0.012, 28, 1.3, r); drum(o, 1.95, 75, 1.4, 7, .3, r); cymbal(o, 1.95, .5, 4, r); break; }
            case 6: o = new double[(int) (SR * 1.7)]; drum(o, 0, 190, .9, 14, .5, r); drum(o, .17, 120, 1, 11, .4, r); drum(o, .52, 70, .9, 9, .2, r); cymbal(o, .52, .6, 4, r); break;
            case 7: { o = new double[(int) (SR * 1.3)]; double[] fs = {349, 440}; for (double f : fs) { double ph = 0; for (int i = 0; i < o.length; i++) { double t = i / (double) SR; ph += f / SR; double e = Math.min(1, t * 40) * Math.min(1, (1.3 - t) * 25); o[i] += Math.tanh(3 * (s(ph) + .5 * s(2 * ph) + .3 * s(3 * ph))) * e; } } break; }
            case 8: o = new double[SR * 2]; tone(o, 0, 880, 2, 1, new double[]{1, 1, 2.76, .6, 5.4, .3, 8.9, .15}, 2.2); break;
            case 9: { o = new double[(int) (SR * .9)]; for (int i = 0; i < o.length; i++) { double t = i / (double) SR, e = (t < .28 || t > .38) ? 1 : 0; o[i] = e * (((t * 116) % 1) - .5 + ((t * 123) % 1) - .5) * Math.min(1, (.9 - t) * 60); } break; }
            case 10: { o = new double[(int) (SR * 1.6)]; double[] n = {523.3, 659.3, 784, 1046.5}; for (int i = 0; i < 4; i++) tone(o, i * .13, n[i], i == 3 ? 1.1 : .35, 1, bell, i == 3 ? 3 : 7); break; }
            case 11: { o = new double[(int) (SR * .9)]; double ph = 0; for (int i = 0; i < o.length; i++) { double t = i / (double) SR; ph += (170 + 330 * t + 90 * s(17 * t) * Math.exp(-t * 2)) / SR; o[i] = (s(ph) + .4 * s(2 * ph)) * Math.exp(-t * 4) * Math.min(1, t * 200); } break; }
            case 12: { o = new double[(int) (SR * 1.1)]; double ph = 0; for (int i = 0; i < o.length; i++) { double t = i / (double) SR; ph += (2350 + 130 * s(34 * t)) / SR; double e = Math.min(1, t * 60) * Math.min(1, (1.1 - t) * 30); o[i] = e * (s(ph) + .12 * r.nextGaussian()); } break; }
            case 13: { o = new double[(int) (SR * 1.9)]; for (int i = 0; i < o.length; i++) { double t = i / (double) SR, c = t % .22; o[i] = c < .13 ? Math.tanh(2 * s(2900 * t) + s(2050 * t)) * Math.min(1, c * 400) * Math.min(1, (.13 - c) * 300) : 0; } break; }
            case 14: { o = new double[SR * 2]; double a = 0, b = 0; for (int i = 0; i < o.length; i++) { double t = i / (double) SR; b += (6 + 18 * t) / SR; a += (240 + 900 * t + 170 * s(b)) / SR; o[i] = (s(a) + .4 * s(a * 1.5)) * Math.min(1, t * 6) * Math.min(1, (2 - t) * 2); } break; }
            default: o = more(id, r);
        }
        return norm(o, 27000);
    }
}
