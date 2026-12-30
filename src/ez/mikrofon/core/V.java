package ez.mikrofon.core;
/** Definition of one voice: every field is a parameter of the live sound chain. */
public final class V implements Cloneable {
    public String id, name; public int cat;
    // face: shape, colour, eyes, mouth, extra
    public int fs, fc, fe, fm, fx;
    public float pitch = 0, formant = 1, mono = 0, vibHz = 0, vibSt = 0, jitter = 0, whisper = 0, drift = 0;
    public boolean tune = false; public int arp = 0;
    public float h1 = 0, h1g = 0, h2 = 0, h2g = 0;
    public float ring = 0, ringMix = 0, tremHz = 0, trem = 0, chop = 0, drive = 0, bits = 0; public int hold = 0;
    public float hp = 70, lp = 0, low = 0, midF = 1500, mid = 0, high = 0, midQ = 0.9f;
    public float combMs = 0, combFb = 0, combMix = 0, combHz = 0, combDep = 0;
    public float echoMs = 0, echoFb = 0, echoMix = 0, revSize = 0.5f, revMix = 0, revDamp = 0.4f;
    public int space = 0;
    public float wahHz = 0, noise = 0, comp = 0.35f, gain = 1;

    V(String id, String name, int cat, int fs, int fc, int fe, int fm, int fx) {
        this.id = id; this.name = name; this.cat = cat; this.fs = fs; this.fc = fc; this.fe = fe; this.fm = fm; this.fx = fx;
    }
    public V copy() { try { return (V) clone(); } catch (CloneNotSupportedException e) { throw new RuntimeException(e); } }
    V p(float st, float f) { pitch = st; formant = f; return this; }
    V mono(float hz) { mono = hz; return this; }
    V vib(float hz, float st) { vibHz = hz; vibSt = st; return this; }
    V rough(float j) { jitter = j; return this; }
    V whisper(float w) { whisper = w; return this; }
    V drift(float d) { drift = d; return this; }
    V tuned() { tune = true; return this; }
    V arp(int a) { arp = a; return this; }
    V harm(float a, float ag, float b, float bg) { h1 = a; h1g = ag; h2 = b; h2g = bg; return this; }
    V ring(float hz, float m) { ring = hz; ringMix = m; return this; }
    V trem(float hz, float d) { tremHz = hz; trem = d; return this; }
    V chop(float hz, float d) { tremHz = hz; chop = d; return this; }
    V drive(float d) { drive = d; return this; }
    V crush(float b, int h) { bits = b; hold = h; return this; }
    V band(float h, float l) { hp = h; lp = l; return this; }
    V eq(float lo, float f, float m, float hi) { low = lo; midF = f; mid = m; high = hi; return this; }
    V q(float q) { midQ = q; return this; }
    V comb(float ms, float fb, float mix, float hz, float dep) { combMs = ms; combFb = fb; combMix = mix; combHz = hz; combDep = dep; return this; }
    V echo(float ms, float fb, float mix) { echoMs = ms; echoFb = fb; echoMix = mix; return this; }
    V room(float size, float mix, float damp) { revSize = size; revMix = mix; revDamp = damp; return this; }
    V in(int k) { space = k; return this; }
    V wah(float hz) { wahHz = hz; return this; }
    V hiss(float n) { noise = n; return this; }
    V comp(float c) { comp = c; return this; }
    V gain(float g) { gain = g; return this; }
}
