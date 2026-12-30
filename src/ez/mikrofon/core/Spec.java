package ez.mikrofon.core;
import java.util.Random;
/** A voice the user can select: a base voice, the slider offsets, and optionally a second voice mixed in. */
public final class Spec implements Cloneable {
    public String key = "clean", name = null, base = "clean", second = "";
    public float pitch = 0, depth = 0, echo = 0, room = 0, warm = 0, mix = 0.5f;
    public static Spec of(String id) { Spec s = new Spec(); s.key = id; s.base = id; return s; }
    public Spec copy() { try { return (Spec) clone(); } catch (CloneNotSupportedException e) { throw new RuntimeException(e); } }
    public String title() { return name != null ? name : Voices.byId(base).name; }
    public boolean custom() { return key.startsWith("c:"); }
    public boolean changed() { return pitch != 0 || depth != 0 || echo != 0 || room != 0 || warm != 0 || second.length() > 0; }
    public void reset() { pitch = depth = echo = room = warm = 0; second = ""; mix = 0.5f; }
    static String clean(String n) { return n.replace('|', ' ').replace('\n', ' ').trim(); }
    public String save() {
        return key + "|" + (name == null ? "" : clean(name)) + "|" + base + "|" + second + "|" + pitch + "|" + depth + "|" + echo + "|" + room + "|" + warm + "|" + mix;
    }
    public static Spec load(String t) {
        try {
            String[] a = t.split("\\|", -1); Spec s = new Spec();
            s.key = a[0]; s.name = a[1].length() == 0 ? null : a[1]; s.base = a[2]; s.second = a[3];
            s.pitch = Float.parseFloat(a[4]); s.depth = Float.parseFloat(a[5]); s.echo = Float.parseFloat(a[6]);
            s.room = Float.parseFloat(a[7]); s.warm = Float.parseFloat(a[8]); s.mix = Float.parseFloat(a[9]); return s;
        } catch (Exception e) { return null; }
    }
    /** without the echo button only real places keep their sound; everything else is dry */
    V apply(String id, boolean addEcho) {
        V v = Voices.byId(id).copy(); if (!addEcho && v.space == 0) { v.echoMix = 0; v.revMix = 0; } if (addEcho && v.space == 0) { if (v.echoMix < .3f) { v.echoMs = 290; v.echoFb = .38f; v.echoMix = .34f; } if (v.revMix < .22f) { v.revMix = .22f; v.revSize = .65f; } }
        v.pitch += pitch; if (v.mono > 0) v.mono *= (float) Math.pow(2, pitch / 12);
        v.formant = Math.max(0.6f, Math.min(1.7f, v.formant * (float) Math.pow(2, -depth * 0.42)));
        if (echo > 0) { if (v.echoMs == 0) v.echoMs = 260; v.echoMix = Math.min(0.7f, v.echoMix + echo * 0.5f); v.echoFb = Math.max(v.echoFb, 0.2f + echo * 0.35f); }
        if (room > 0 && v.space == 0) { v.revMix = Math.min(0.65f, v.revMix + room * 0.5f); v.revSize = Math.max(v.revSize, 0.45f + room * 0.45f); }
        v.low += warm * 6; v.high -= warm * 5;
        return v;
    }
    public static Spec random(Random r) {
        Spec s = new Spec(); s.key = "random"; s.name = "קול אקראי"; s.base = Voices.ALL.get(8 + r.nextInt(Voices.ALL.size() - 8)).id;
        s.pitch = Math.round((r.nextFloat() * 12 - 6)); s.depth = Math.round((r.nextFloat() * 1.6f - 0.8f) * 10) / 10f;
        if (r.nextInt(3) == 0) s.echo = r.nextInt(6) / 10f;
        if (r.nextInt(3) == 0) s.room = r.nextInt(6) / 10f;
        if (r.nextInt(2) == 0) { s.second = Voices.ALL.get(r.nextInt(Voices.ALL.size())).id; s.mix = 0.3f + r.nextInt(4) / 10f; }
        return s;
    }
}
