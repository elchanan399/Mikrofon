package ez.mikrofon.core;
import java.util.*;
/** The 60 built-in voices. All are original settings; none is modelled on a real person. */
public final class Voices {
    public static final String[] CATS = {"קולות טובים", "מצחיקים", "חיות", "רובוטים", "ענקים", "חלל", "מקומות", "מכשירים"};
    public static final List<V> ALL = new ArrayList<V>();
    static V v(String id, String n, int c, int a, int b, int e, int m, int x) { V v = new V(id, n, c, a, b, e, m, x); ALL.add(v); return v; }
    // shapes 0 round 1 square 2 drop 3 wide 4 tall 5 blob; extras 0 none 1 antenna 2 beard 3 glasses 4 round ears 5 long ears 6 horns 7 headset 8 helmet 9 waves 10 echo rings 11 mane 12 hat 13 bolts 14 beak
    static {
        // 0 good voices
        v("clean", "קול נקי", 0, 0, 0, 0, 0, 0).eq(0, 3000, 1.5f, 1);
        v("good", "קול גבר טוב", 0, 4, 1, 0, 0, 2).p(-2.2f, 0.93f).eq(4, 2800, 2.5f, 1.5f).drive(0.06f).comp(0.7f).room(0.25f, 0.06f, 0.5f);
        v("narrator", "קריין", 0, 4, 2, 0, 1, 7).p(-1.4f, 0.95f).eq(5, 3500, 3.5f, 2.5f).comp(0.85f).drive(0.05f);
        v("shiur", "מגיד שיעור", 0, 0, 3, 0, 1, 2).p(-0.8f, 0.97f).eq(2, 2500, 3, 1).comp(0.6f).room(0.5f, 0.16f, 0.5f);
        v("speaker", "נואם", 0, 4, 4, 2, 2, 0).p(-1.6f, 0.94f).eq(3, 2000, 4, 2).comp(0.9f).drive(0.12f).room(0.7f, 0.2f, 0.4f);
        v("grandpa", "סבא חכם", 0, 0, 5, 3, 0, 2).p(-3, 0.95f).vib(5.2f, 0.22f).rough(0.10f).eq(3, 1200, 1, -2).comp(0.5f);
        v("warm", "קול חם", 0, 3, 6, 1, 0, 0).p(-0.8f, 0.94f).eq(6, 900, 1, -3).comp(0.6f).drive(0.08f).room(0.2f, 0.08f, 0.7f);
        v("deep", "קול עמוק", 0, 4, 7, 0, 1, 0).p(-5, 0.87f).eq(5, 2500, 3, 1).comp(0.7f);
        // 1 funny
        v("tiny", "קול דקיק", 1, 2, 8, 0, 2, 0).p(7, 1.25f);
        v("helium", "הליום", 1, 0, 9, 4, 2, 0).p(5, 1.5f).eq(-3, 3000, 2, 2);
        v("wobbly", "מתנודד", 1, 5, 10, 5, 3, 0).p(-1, 1).drift(3.2f).vib(1.1f, 1.4f);
        v("cold", "רועד מקור", 1, 4, 11, 2, 4, 12).p(1, 1.02f).vib(9.5f, 0.9f).trem(9.5f, 0.55f);
        v("nose", "מדבר מהאף", 1, 2, 12, 1, 3, 0).p(1.5f, 1.08f).band(350, 3800).eq(-6, 1150, 13, -4).q(2.2f);
        v("hoarse", "צרוד", 1, 3, 5, 1, 4, 0).p(-1.5f, 0.98f).rough(0.55f).whisper(0.25f).eq(0, 2200, 3, 0);
        v("secret", "לוחש סוד", 1, 0, 13, 1, 5, 0).whisper(1).eq(-4, 2800, 5, 2).gain(1.5f);
        v("jelly", "ג'לי", 1, 5, 9, 0, 0, 0).p(2, 1.08f).vib(6.5f, 2.2f).comb(5, 0.3f, 0.4f, 1.6f, 0.7f);
        v("singer", "זמר בטעות", 1, 0, 10, 4, 2, 7).tuned().eq(0, 3200, 3, 2).room(0.6f, 0.2f, 0.4f).comp(0.7f);
        // 2 animals
        v("mouse", "עכבר", 2, 2, 5, 0, 5, 4).p(11, 1.55f).eq(-4, 3500, 3, 2);
        v("squirrel", "סנאי", 2, 0, 12, 4, 2, 4).p(8.5f, 1.38f).vib(7, 0.35f);
        v("bee", "דבורה", 2, 3, 8, 0, 0, 1).p(6, 1.3f).ring(210, 0.5f).trem(38, 0.6f).drive(0.2f);
        v("duck", "ברווז", 2, 3, 8, 0, 3, 14).p(3, 1.22f).rough(0.35f).ring(95, 0.35f).drive(0.35f).eq(-6, 1500, 11, -3).q(2);
        v("bear", "דוב", 2, 5, 5, 0, 1, 4).p(-7, 0.78f).rough(0.18f).drive(0.15f).eq(5, 700, 2, -4);
        v("lion", "אריה", 2, 0, 8, 2, 4, 11).p(-6, 0.82f).rough(0.35f).trem(27, 0.35f).drive(0.35f).eq(5, 1500, 3, 0).room(0.6f, 0.12f, 0.5f);
        v("frog", "צפרדע", 2, 3, 14, 4, 3, 0).p(-4, 1.12f).chop(21, 0.65f).eq(0, 1000, 6, -2).drive(0.1f);
        v("fish", "דג באקווריום", 2, 2, 11, 4, 5, 9).p(3, 1.15f).wah(3.2f).comb(7, 0.35f, 0.4f, 2.3f, 0.8f);
        // 3 robots
        v("robot", "רובוט", 3, 1, 0, 6, 6, 1).mono(110).comb(7, 0.35f, 0.3f, 0, 0).eq(0, 2500, 3, 1);
        v("robokid", "רובוט קטן", 3, 1, 9, 6, 0, 1).mono(230).p(0, 1.28f).crush(10, 2);
        v("robobig", "רובוט ענק", 3, 1, 7, 6, 6, 13).mono(58).p(0, 0.8f).comb(11, 0.5f, 0.4f, 0, 0).drive(0.25f).eq(4, 2200, 3, 0);
        v("oldpc", "מחשב ישן", 3, 1, 14, 6, 6, 0).mono(140).crush(5, 8).band(150, 5000);
        v("cyborg", "חצי רובוט", 3, 4, 2, 7, 1, 13).p(-3, 0.93f).ring(55, 0.45f).comb(4, 0.55f, 0.45f, 0.2f, 0.4f);
        v("broken", "רובוט מקולקל", 3, 1, 4, 5, 3, 13).mono(125).drift(6).crush(6, 5).chop(5.5f, 0.5f).ring(170, 0.3f);
        v("robosing", "רובוט מנגן", 3, 1, 10, 6, 2, 7).mono(147).arp(1).comb(5, 0.3f, 0.3f, 0.3f, 0.4f).echo(250, 0.25f, 0.2f);
        // 4 giants
        v("giant", "ענק", 4, 4, 1, 0, 1, 0).p(-9, 0.72f).eq(6, 2200, 4, 0).comp(0.8f).room(0.8f, 0.14f, 0.5f);
        v("fargiant", "ענק מעבר להר", 4, 4, 11, 1, 2, 10).p(-8, 0.75f).echo(480, 0.45f, 0.45f).room(0.95f, 0.35f, 0.5f);
        v("monster", "מפלצת", 4, 5, 14, 2, 4, 6).p(-8, 0.78f).harm(-12, 0.6f, -5, 0.4f).rough(0.25f).drive(0.4f).eq(4, 1800, 3, 0);
        v("minimon", "מפלצת קטנה", 4, 5, 10, 4, 4, 6).p(4, 0.86f).rough(0.4f).ring(62, 0.4f).drive(0.3f);
        v("dragon", "דרקון", 4, 2, 4, 2, 4, 6).p(-7, 0.85f).whisper(0.22f).rough(0.3f).drive(0.45f).eq(3, 2600, 5, 3).room(0.8f, 0.25f, 0.4f);
        v("rock", "איש סלע", 4, 1, 5, 1, 1, 0).p(-10, 0.82f).chop(31, 0.4f).comb(13, 0.45f, 0.35f, 0, 0).eq(6, 500, 3, -4).drive(0.2f);
        v("guard", "שומר המערה", 4, 4, 7, 2, 1, 8).p(-6, 0.84f).harm(-12, 0.35f, 0, 0).echo(210, 0.35f, 0.25f).room(0.9f, 0.4f, 0.35f);
        // 5 space
        v("alien", "חייזר", 5, 2, 14, 4, 0, 1).p(4, 1.2f).ring(130, 0.55f).vib(5, 0.6f).comb(3, 0.5f, 0.4f, 0.7f, 0.8f);
        v("alienkid", "חייזר קטן", 5, 2, 9, 4, 2, 1).p(10, 1.35f).ring(310, 0.35f).vib(8, 1);
        v("aliens", "משלחת חייזרים", 5, 5, 13, 7, 0, 1).p(3, 1.12f).harm(8, 0.6f, -4, 0.6f).comb(6, 0.4f, 0.4f, 0.5f, 0.8f);
        v("astro", "אסטרונאוט", 5, 0, 11, 0, 0, 8).band(420, 3000).eq(-6, 1800, 5, -4).drive(0.35f).hiss(0.25f).comp(0.9f).comb(3, 0.4f, 0.25f, 0, 0);
        v("station", "תחנת חלל", 5, 1, 2, 7, 1, 8).p(-2, 0.95f).comb(9, 0.6f, 0.4f, 0.12f, 0.6f).echo(330, 0.4f, 0.28f).room(0.85f, 0.3f, 0.2f);
        v("ship", "חללית מרחפת", 5, 3, 13, 6, 1, 9).p(-1, 1).comb(4, 0.72f, 0.55f, 0.35f, 0.9f).trem(4, 0.3f).room(0.6f, 0.15f, 0.3f);
        // 6 places
        v("cave", "מערה", 6, 5, 7, 4, 5, 10).in(1).eq(3, 600, 2, -3).comp(0.5f);
        v("hall", "אולם גדול", 6, 3, 1, 0, 2, 10).in(2).eq(1, 2500, 2, 1).comp(0.5f);
        v("heichal", "היכל ישיבה", 6, 0, 3, 1, 0, 10).in(3).eq(4, 1400, 2, -2).comp(0.5f);
        v("stairs", "חדר מדרגות", 6, 1, 12, 0, 5, 10).in(4).eq(-4, 2100, 5, 3).comp(0.5f);
        v("water", "מתחת למים", 6, 2, 11, 4, 5, 9).p(-1, 0.96f).vib(1.3f, 0.7f).band(60, 620).wah(0.9f).comb(9, 0.25f, 0.4f, 0.7f, 0.8f).in(5).gain(2.1f);
        v("mountain", "הד בהרים", 6, 4, 14, 0, 2, 10).in(6).eq(-3, 1900, 4, 0).comp(0.6f);
        v("pipe", "בתוך צינור", 6, 4, 13, 4, 5, 10).comb(5.5f, 0.82f, 0.7f, 0, 0).band(220, 3600).in(7).gain(0.75f);
        v("pool", "בריכה מקורה", 6, 2, 9, 4, 0, 9).in(8).eq(-3, 2600, 3, 3).comp(0.5f);
        v("bath", "חדר אמבטיה", 6, 3, 9, 1, 2, 9).in(9).eq(-3, 1250, 6, 3).q(2).comp(0.5f);
        v("stadium", "אצטדיון", 6, 3, 14, 2, 2, 10).band(330, 4200).eq(-3, 1700, 6, -2).drive(0.35f).in(10).comp(0.9f);
        v("closet", "בתוך ארון", 6, 1, 5, 5, 5, 0).in(11).eq(5, 420, 8, -12).q(1.3f).gain(1.5f);
        // 7 devices
        v("phone", "טלפון ישן", 7, 1, 4, 0, 0, 7).band(480, 2700).eq(-6, 1500, 5, -6).drive(0.35f).hiss(0.12f).comp(0.8f);
        v("radio", "רדיו ישן", 7, 3, 12, 0, 1, 1).band(330, 3300).eq(-4, 1200, 5, -5).drive(0.3f).hiss(0.35f).trem(0.7f, 0.15f).comp(0.7f);
        v("megaphone", "מגפון", 7, 2, 8, 2, 2, 9).band(550, 4200).eq(-8, 1900, 9, -3).drive(0.7f).comp(1).echo(120, 0.15f, 0.12f);
        v("walkie", "מכשיר קשר", 7, 4, 14, 0, 6, 1).band(600, 2600).eq(-8, 1700, 6, -6).drive(0.6f).crush(7, 4).hiss(0.4f).comp(1);
        v("train", "כריזת תחנה", 7, 0, 0, 0, 1, 12).band(300, 4500).eq(-3, 2300, 5, 0).comp(0.9f).echo(180, 0.35f, 0.3f).room(0.85f, 0.32f, 0.3f);
        v("pa", "כריזת בריכה", 7, 2, 11, 0, 2, 12).band(420, 4600).eq(-6, 1900, 7, 0).drive(0.4f).comp(1).in(10).gain(1.1f);
        v("fan", "מול מאוורר", 7, 0, 11, 5, 2, 9).chop(13, 0.85f).comb(3, 0.2f, 0.3f, 6.5f, 0.6f);
        v("tape", "קלטת מתקלקלת", 7, 1, 10, 5, 3, 0).drift(5).vib(0.8f, 0.9f).band(120, 5000).drive(0.25f).hiss(0.2f);
        v("toy", "צעצוע מדבר", 7, 0, 9, 4, 0, 13).p(6, 1.22f).crush(6, 6).band(400, 5000).eq(-4, 2000, 5, 0);
    }
    public static V byId(String id) { for (V v : ALL) if (v.id.equals(id)) return v; return ALL.get(0); }
}
