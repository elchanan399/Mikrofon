package ez.mikrofon.core;
import java.util.*;
/** All screens. draw() paints and lists the touch areas; touch() uses the areas of the last painted frame. */
public final class App {
    final Host h; float W, H; long now; boolean dark; public boolean systemDark = false;
    int BG, CARD, INK, SUB, NAVY, LINE, SOFT, ON; static final int AMBER = 0xFFF0A02E, RED = 0xFFD2493C;
    static final int MIC = 0, VOICES = 1, SOUNDS = 2, TOOLS = 3, SET = 4, TUNE = 5, ABOUT = 6, ROOM = 7, TALK = 8, ANN = 9;
    int tab = 0, page = 0; final float[] scroll = new float[10]; float maxScroll = 0, fling = 0; long lastT = 0;
    // state
    Spec cur; final List<String> fav = new ArrayList<String>(); final List<Spec> mine = new ArrayList<Spec>(); int cat = 0, pickFor = 0; // 0 main, 1 A, 2 B, 3 second voice
    Spec pa, pb; int talking = 0; boolean ptt, big, denoise, howl, guard, bg, tips, closing, horn, isolate, amb, copy, cancel, echo, later, ann = false, tempRun = false; int chime; int theme; float volume, sens, soundVol, roomBoost, roomVol;
    boolean holding = false, room = false, tipDone = false; int sheet = 0; Object sheetArg; final Random rnd = new Random(); boolean stopArmed;
    public App(Host h) {
        this.h = h; ptt = b("ptt", false); big = b("big", true); denoise = b("denoise", true); howl = b("howl", true); guard = b("guard", true); bg = b("bg", true); chime = (int) f("chimeKind", 0); closing = b("closing", true); horn = b("horn", true); isolate = b("isolate", true); cancel = b("cancel", true); echo = b("echo", false); later = b("later", true); amb = b("amb", true); copy = b("copy", true); tips = b("tips", true);
        theme = (int) f("theme", 0); volume = f("volume", 1); sens = f("sens", 1); soundVol = f("soundVol", .8f); roomBoost = f("roomBoost", 2); roomVol = f("roomVol", .6f);
        for (String s : h.get("fav", "good,narrator,giant,robot,cave,mouse").split(",")) if (s.length() > 0) fav.add(s);
        for (String s : h.get("mine", "").split("\n")) { Spec q = Spec.load(s); if (q != null) mine.add(q); }
        cur = sp("cur", "good"); pa = sp("pa", "grandpa"); pb = sp("pb", "robot");
    }
    boolean b(String k, boolean d) { return h.get(k, d ? "1" : "0").equals("1"); }
    float f(String k, float d) { try { return Float.parseFloat(h.get(k, "" + d)); } catch (Exception e) { return d; } }
    Spec sp(String k, String d) { Spec s = Spec.load(h.get(k, "")); return s == null ? Spec.of(d) : s; }
    void keep(String k, boolean v) { h.put(k, v ? "1" : "0"); }
    void lists() { StringBuilder a = new StringBuilder(), c = new StringBuilder(); for (String s : fav) a.append(s).append(','); for (Spec s : mine) c.append(s.save()).append('\n'); h.put("fav", a.toString()); h.put("mine", c.toString()); }
    Spec find(String key) { for (Spec s : mine) if (s.key.equals(key)) return s; if (key.startsWith("c:")) return null; return Spec.of(key); }
    public int chimeKind() { return chime; }
    public boolean isolate() { return isolate; }
    /** isolation only suits a natural voice; it would eat the effects of the others */
    public boolean plainVoice() { return page != TALK && page != ANN && cur.second.length() == 0 && Voices.byId(cur.base).cat == 0; }
    public boolean copyOut() { return copy; }
    public boolean keepInBackground() { return bg || room; }
    public boolean isDark() { return theme == 2 || theme == 0 && systemDark; }
    public int barColor() { colors(); return BG; }
    /** push every setting to the audio engine */
    public void sync() {
        Engine e = h.engine(); if (e == null) return;
        e.antiHowl = howl; e.ambience = amb; e.raw = room; e.cancel = cancel && !room; e.addEcho = echo; boolean lt = later && !room && h.outKind() == 0 && page != ANN; if (lt) e.prepareLater(); e.later = lt; e.guard = guard || room; e.soundVol = soundVol;
        if (room) { e.denoise = false; e.sens = 1; e.boost = roomBoost; e.volume = roomVol; e.muted = false; e.open = true; e.setVoice(Spec.of("clean")); return; }
        e.denoise = denoise; e.sens = sens; e.boost = 1; e.volume = volume * 1.5f; e.open = page == TALK ? talking != 0 : page == ANN ? ann : (!ptt || holding); e.setVoice(page == TALK ? (talking == 2 ? pb : pa) : page == ANN && horn ? Spec.of("pa") : cur);
    }
    /** the engine has just started */
    public void started() { sync(); if (ann && !room && h.engine() != null) h.engine().chime(Sounds.chimeOf(chime, false)); h.redraw(); }

    // ---------- toolkit ----------
    static final class Zone { float x, y, w, h; int kind, act; Object arg; boolean fixed; }
    static final int TAP = 0, HOLD = 1, SLIDE = 2; private List<Zone> zones = new ArrayList<Zone>(), front = new ArrayList<Zone>(); float ox, oy; boolean inScroll;
    Zone zone(float x, float y, float w, float hh, int kind, int act, Object arg) { Zone z = new Zone(); z.x = x + ox; z.y = y + oy; z.w = w; z.h = hh; z.kind = kind; z.act = act; z.arg = arg; z.fixed = !inScroll; zones.add(z); return z; }
    Gfx g;
    static int alpha(int c, int a) { return (c & 0xFFFFFF) | a << 24; }
    static int mixc(int a, int b, float t) { int o = 0xFF; for (int s = 16; s >= 0; s -= 8) { int x = a >> s & 255, y = b >> s & 255; o = o << 8 | (int) (x + (y - x) * t); } return o; }
    void colors() {
        dark = isDark(); if (dark) { BG = 0xFF0D1624; CARD = 0xFF182538; INK = 0xFFEAF0F8; SUB = 0xFF9DADC3; NAVY = 0xFF7BADEE; LINE = 0xFF2A3A52; SOFT = 0xFF21314A; ON = 0xFF0D1B30; }
        else { BG = 0xFFEDF2F8; CARD = 0xFFFFFFFF; INK = 0xFF12233B; SUB = 0xFF56667C; NAVY = 0xFF1F4E8C; LINE = 0xFFD3DCE8; SOFT = 0xFFE1EAF5; ON = 0xFFFFFFFF; }
    }
    void t(String s, float x, float y, float sz, boolean b, int c, int al) { g.text(s, x, y, sz, b, c, al); }
    void fit(String s, float x, float y, float sz, boolean b, int c, int al, float max) { while (sz > 10 && g.width(s, sz, b) > max) sz -= .5f; if (g.width(s, sz, b) > max) { while (s.length() > 2 && g.width(s + "…", sz, b) > max) s = s.substring(0, s.length() - 1); s += "…"; } t(s, x, y, sz, b, c, al); }
    /** wrapped right-aligned text; returns the y after it */
    float para(String s, float right, float y, float w, float sz, boolean b, int c, int al) {
        String line = ""; float lh = sz * 1.45f; for (String word : s.split(" ")) { String n = line.length() == 0 ? word : line + " " + word; if (g.width(n, sz, b) > w && line.length() > 0) { t(line, al == 0 ? right - w / 2 : right, y + sz, sz, b, c, al); y += lh; line = word; } else line = n; }
        if (line.length() > 0) { t(line, al == 0 ? right - w / 2 : right, y + sz, sz, b, c, al); y += lh; } return y;
    }
    void icon(String d, float cx, float cy, float s, int c) { g.path(d, cx - s / 2, cy - s / 2, s / 24, s / 24 * 2, c); }
    void solid(String d, float cx, float cy, float s, int c) { g.path(d, cx - s / 2, cy - s / 2, s / 24, 0, c); }
    static final String I_MIC = "M12 3 C10 3 9 4.500 9 6 L9 11 C9 13 10 14 12 14 C14 14 15 13 15 11 L15 6 C15 4.500 14 3 12 3 Z M5.500 11 C5.500 15 8 17.500 12 17.500 C16 17.500 18.500 15 18.500 11 M12 17.500 L12 21 M8.500 21 L15.500 21",
        I_VOICE = "M4 9 L4 15 M8 6 L8 18 M12 3 L12 21 M16 7 L16 17 M20 10 L20 14", I_NOTE = "M9 18 L9 5 L19 3 L19 16 M9 18 C9 20 7.500 21 6 21 C4.500 21 3.500 20 3.500 18.500 C3.500 17 4.500 16 6 16 C7.500 16 9 16.500 9 18 Z M19 16 C19 18 17.500 19 16 19 C14.500 19 13.500 18 13.500 16.500 C13.500 15 14.500 14 16 14 C17.500 14 19 14.500 19 16 Z",
        I_TALK = "M3 5 L14 5 L14 13 L8 13 L5 16 L5 13 L3 13 Z M17 9 L21 9 L21 17 L19 17 L19 20 L16 17 L10 17", I_GEAR = "M4 7 L12 7 M18 7 L20 7 M4 17 L6 17 M12 17 L20 17 M15 4 C17 4 18 5.500 18 7 C18 8.500 17 10 15 10 C13 10 12 8.500 12 7 C12 5.500 13 4 15 4 Z M9 14 C11 14 12 15.500 12 17 C12 18.500 11 20 9 20 C7 20 6 18.500 6 17 C6 15.500 7 14 9 14 Z",
        I_STAR = "M12 3 L14.700 8.800 L21 9.600 L16.400 14 L17.600 20.300 L12 17.200 L6.400 20.300 L7.600 14 L3 9.600 L9.300 8.800 Z", I_SPK = "M4 9 L4 15 L8 15 L13 19.500 L13 4.500 L8 9 Z M16.500 8.500 C18.500 10.500 18.500 13.500 16.500 15.500 M19 6 C22.500 9.500 22.500 14.500 19 18",
        I_X = "M6 6 L18 18 M18 6 L6 18", I_BACK = "M9 5 L16 12 L9 19", I_PLUS = "M12 5 L12 19 M5 12 L19 12", I_PLAY = "M7 4.500 L19 12 L7 19.500 Z", I_STOP = "M6 6 L18 6 L18 18 L6 18 Z", I_SHARE = "M12 15 L12 3 M7.500 7 L12 3 L16.500 7 M5 12 L5 20 L19 20 L19 12", I_SAVE = "M12 3 L12 15 M7.500 11 L12 15 L16.500 11 M5 17 L5 20 L19 20 L19 17",
        I_BIN = "M4 7 L20 7 M9 7 L9 4 L15 4 L15 7 M6 7 L7 20 L17 20 L18 7 M10 11 L10 16 M14 11 L14 16", I_DICE = "M5 4 L19 4 C19.600 4 20 4.400 20 5 L20 19 C20 19.600 19.600 20 19 20 L5 20 C4.400 20 4 19.600 4 19 L4 5 C4 4.400 4.400 4 5 4 Z M8.500 8.500 L8.600 8.500 M15.500 8.500 L15.600 8.500 M12 12 L12.100 12 M8.500 15.500 L8.600 15.500 M15.500 15.500 L15.600 15.500",
        I_HEAD = "M4 14 C4 1 20 1 20 14 M4 14 L7 14 L7 20 L4 20 Z M17 14 L20 14 L20 20 L17 20 Z", I_INFO = "M12 3 C17 3 21 7 21 12 C21 17 17 21 12 21 C7 21 3 17 3 12 C3 7 7 3 12 3 Z M12 11 L12 16.500 M12 7.500 L12 7.600", I_OFF = I_MIC + " M4 3 L20 21", I_ECHO = "M4 12 L4.100 12 M8 8.500 C10 10.500 10 13.500 8 15.500 M12 6 C15.500 9 15.500 15 12 18 M16 3.500 C21 8 21 16 16 20.500", I_BACKTO = "M5 5 L5 10 L10 10 M5.500 10 C8 4 16 3 19 9 C21.500 15 17 20 12 20 C9 20 7 19 5.500 17", I_GRID = "M4 4 L10 4 L10 10 L4 10 Z M14 4 L20 4 L20 10 L14 10 Z M4 14 L10 14 L10 20 L4 20 Z M14 14 L20 14 L20 20 L14 20 Z", I_HORN = "M4 10 L4 14 L8 14 L16 19 L16 5 L8 10 Z M19 9 C20.500 10.500 20.500 13.500 19 15 M8 14 L9 19 L11 19", I_BELL = "M6 16 L6 11 C6 3.500 18 3.500 18 11 L18 16 L20 18 L4 18 Z M10 21 L14 21";
    void btn(float x, float y, float w, float hh, String s, String ic, int bgc, int fg, int act, Object arg) {
        g.rect(x, y, w, hh, 14, bgc); float sz = 15; if (ic == null) fit(s, x + w / 2, y + hh / 2 + 5.3f, sz, true, fg, 0, w - 16);
        else { float tw = Math.min(g.width(s, sz, true), w - 46); float r = x + w / 2 + (tw + 28) / 2; icon(ic, r - 10, y + hh / 2, 20, fg); fit(s, r - 28, y + hh / 2 + 5.3f, sz, true, fg, 1, w - 46); }
        zone(x, y, w, hh, TAP, act, arg);
    }
    void toggle(float y, String s, String sub, boolean v, int act) {
        float hh = sub == null ? 56 : 70; t(s, W - 32, y + (sub == null ? 34 : 30), 16, true, INK, 1); if (sub != null) fit(sub, W - 32, y + 51, 13, false, SUB, 1, W - 140);
        float x = 32, cy = y + hh / 2; g.rect(x, cy - 14, 50, 28, 14, v ? NAVY : LINE); g.circle(v ? x + 14 : x + 36, cy, 10, v ? ON : CARD); zone(16, y, W - 32, hh, TAP, act, null);
    }
    void slider(float x, float y, float w, String s, String val, float v, int act) { // v 0..1, right to left
        t(s, x + w, y + 14, 14.5f, true, INK, 1); t(val, x, y + 14, 14, false, SUB, -1); float ty = y + 34, px = x + w - v * w; g.rect(x, ty - 3, w, 6, 3, LINE); g.rect(px, ty - 3, x + w - px, 6, 3, NAVY); g.circle(px, ty, 11, NAVY); g.circle(px, ty, 4.5f, ON); zone(x - 8, ty - 18, w + 16, 36, SLIDE, act, new float[]{x + ox, w});
    }
    String pct(float v) { return Math.round(v * 100) + "%"; }

    // actions
    static final int A_TAB = 1, A_POWER = 2, A_HOLD = 3, A_MUTE = 4, A_REC = 5, A_PICK = 6, A_CAT = 7, A_FAV = 8, A_RANDOM = 9, A_TUNE = 10, A_BT = 11, A_CHIME = 12, A_BACK = 13, A_SND = 14, A_ADDSND = 15, A_DELSND = 16, A_PLAY = 17, A_SHARE = 18, A_SAVE = 19, A_DEL = 20, A_TOSND = 21, A_TALK = 22, A_CHOOSE = 23,
        A_PTT = 24, A_BIG = 25, A_DEN = 26, A_HOWL = 27, A_GUARD = 28, A_BG = 29, A_THEME = 30, A_MICS = 31, A_TIPS = 32, A_ABOUT = 33, A_ROOM = 34, A_ROOMGO = 35, A_CLOSE = 36, A_TIPGO = 37, A_SETMIC = 38, A_SAVEV = 39, A_DELV = 40, A_RESET = 41, A_NOSEC = 42, A_YESDEL = 43, A_REC_MENU = 44, A_STOPSND = 45, A_CLEAN = 46, A_GOTALK = 47, A_GOANN = 48, A_ANN = 49, A_CHIMEK = 50, A_CLOSING = 51, A_HORN = 52, A_ISO = 53, A_AMB = 54, A_COPY = 55, A_CANCEL = 56, A_ECHO = 57, A_LATER = 58,
        S_VOL = 60, S_SENS = 61, S_SND = 62, S_PITCH = 63, S_DEPTH = 64, S_ECHO = 65, S_ROOM = 66, S_WARM = 67, S_MIX = 68, S_BOOST = 69, S_RVOL = 70;
    static final int ASK_NAME = 1;

    // ---------- drawing ----------
    public void draw(Gfx g, float w, float hh, long now) {
        this.g = g; W = w; H = hh; this.now = now; colors(); zones = new ArrayList<Zone>(); ox = oy = 0; inScroll = false;
        float dt = Math.min(50, now - lastT) / 1000f; lastT = now; if (Math.abs(fling) > 20) { scroll[page] += fling * dt; fling *= (float) Math.pow(0.04, dt); h.redraw(); } else fling = 0;
        g.rect(0, 0, W, H, 0, BG); boolean sub = page > SET; float top = 60, bot = sub ? 0 : 66;
        scroll[page] = Math.max(0, Math.min(Math.max(0, maxScroll), scroll[page]));
        g.push(0, 0); g.clip(0, top, W, H - top - bot); g.push(0, top - scroll[page]); oy = top - scroll[page]; inScroll = true; float end = 0;
        switch (page) { case MIC: end = mic(H - top - bot); break; case VOICES: end = voices(); break; case SOUNDS: end = sounds(); break; case TOOLS: end = tools(); break; case TALK: end = talk(H - top - bot); break; case ANN: end = announce(); break; case SET: end = settings(); break; case TUNE: end = tune(); break; case ABOUT: end = about(H - top); break; default: end = room(); }
        g.pop(); g.pop(); oy = 0; inScroll = false; float ms = end - (H - top - bot); if (Math.abs(ms - maxScroll) > .5f) { maxScroll = ms; h.redraw(); }
        // header hides anything scrolled under it
        zone(0, 0, W, top, TAP, 0, null); String[] ti = {"מיקרופון", pickFor == 0 ? "קולות" : pickFor == 3 ? "בחירת קול שני" : "בחירת קול לשיחה", "צלילים והקלטות", "עוד כלים", "הגדרות", "כוונון הקול", "אודות", "האזנה לחדר", "שיחה בשני קולות", "כריזה"};
        boolean back = sub || page == VOICES && pickFor != 0; float r = W - 20; if (back) { icon(I_BACK, W - 28, 30, 24, INK); zone(W - 60, 0, 60, 60, TAP, A_BACK, null); r = W - 50; } t(ti[page], r, 38, 23, true, INK, 1);
        if (h.running() && page != ROOM) { boolean live = live(); String s = room ? "האזנה לחדר" : live ? "משדר" : "מושתק"; float tw = g.width(s, 13, true); g.rect(16, 17, tw + 34, 27, 13.5f, live ? alpha(AMBER, 46) : SOFT); g.circle(30, 30.5f, 4.5f, live ? AMBER : SUB); t(s, 40, 35, 13, true, live && !dark ? 0xFF8A5406 : live ? AMBER : SUB, -1); }
        if (!sub) nav(); if (sheet != 0) sheet(); front = zones; if (h.running() || h.recording() || h.playing() != null) h.after(33);
    }
    boolean live() { Engine e = h.engine(); return h.running() && e != null && e.open && !e.muted; }
    void nav() {
        float y = H - 66; g.rect(0, y, W, 66, 0, CARD); g.line(0, y, W, y, 1, LINE); zone(0, y, W, 66, TAP, 0, null); String[] n = {"מיקרופון", "קולות", "צלילים", "כלים", "הגדרות"}, ic = {I_MIC, I_VOICE, I_NOTE, I_GRID, I_GEAR}; float w = W / 5;
        for (int i = 0; i < 5; i++) { float cx = W - w * (i + .5f); boolean s = tab == i; if (s) g.rect(cx - 27, y + 7, 54, 30, 15, SOFT); icon(ic[i], cx, y + 22, 22, s ? NAVY : SUB); t(n[i], cx, y + 54, 12, s, s ? NAVY : SUB, 0); zone(cx - w / 2, y, w, 66, TAP, A_TAB, i); }
    }
    float mic(float vh) {
        float y = 4; int k = h.outKind(); g.rect(16, y, W - 32, 62, 16, CARD); icon(k == 0 ? I_SPK : I_HEAD, W - 42, y + 31, 24, k == 0 ? SUB : NAVY);
        fit(k == 0 ? "הרמקול של הטלפון" : (k == 2 ? "מחובר: " : "בכבל: ") + h.outName(), W - 66, y + 27, 15.5f, true, INK, 1, W - 190); fit(h.mediaVolume() < .3f ? "העוצמה נמוכה, הגבר בכפתור שבצד" : k == 0 ? "מומלץ לחבר בוקסה, לא חובה" : h.running() && h.delayMs() > 0 ? "\u200Fעיכוב משוער: " + h.delayMs() + " אלפיות שנייה" : "מוכן לשידור", W - 66, y + 47, 12.5f, false, SUB, 1, W - 190);
        btn(26, y + 11, 88, 40, "בלוטוס", null, SOFT, NAVY, A_BT, null); y += 62; if (k == 0) { y += 8; float sw2 = (W - 40) / 2; for (int i = 0; i < 2; i++) { boolean on = later == (i == 1); float x = i == 0 ? W - 16 - sw2 : 16; g.rect(x, y, sw2, 42, 14, on ? INK : CARD); fit(i == 0 ? "השמעה מיד" : "אחרי שאני מדבר", x + sw2 / 2, y + 26.500f, 14.5f, true, on ? BG : SUB, 0, sw2 - 12); zone(x, y - 2, sw2, 46, TAP, A_LATER, i); } y += 46; y = para(later ? "דבר משפט, עצור רגע, והטלפון ישמיע אותו בקול שבחרת. בלי צפצוף." : "הקול יוצא מיד מהרמקול של הטלפון. קרב את הפה למיקרופון ודבר, אחרת ייתכן צפצוף.", W - 20, y, W - 40, 12.5f, false, SUB, 1) + 2; }
        Engine e = h.engine(); boolean run = h.running(), live = live(); float lv = run && e != null ? Math.min(1, (float) Math.sqrt(live ? e.inLevel : 0) * 1.25f) : 0; float R = Math.min(78, Math.max(62, (vh - 420) / 2.6f)), cy = y + R + 40, cx = W / 2;
        for (int i = 0; i < 60; i++) { double a = -Math.PI / 2 + i * Math.PI / 30; float m = 1 - Math.abs(((i + 30) % 60) - 30) / 30f; float len = 5 + lv * 19 * (0.45f + 0.55f * (float) Math.abs(Math.sin(i * 1.7 + now * .006))); boolean on = live && lv > (1 - m) * .85f; float r0 = R + 10; g.line(cx + (float) Math.cos(a) * r0, cy + (float) Math.sin(a) * r0, cx + (float) Math.cos(a) * (r0 + len), cy + (float) Math.sin(a) * (r0 + len), 3, on ? AMBER : LINE); }
        g.circle(cx, cy, R, run ? (live ? AMBER : SUB) : NAVY); int fc = run && live ? 0xFF2A1A02 : ON; String lab = !run ? (ptt ? "לחץ ודבר" : "הפעלה") : ptt ? (holding ? "מדבר" : "לחץ ודבר") : e != null && e.measuring() ? "רגע" : live && e != null && e.later ? e.laterState == 2 ? "משמיע" : e.laterState == 1 ? "מקשיב" : "דבר" : live ? "עצירה" : "מושתק"; icon(run && !ptt ? I_STOP : I_MIC, cx, cy - 13, 50, fc); t(lab, cx, cy + 38, 18, true, fc, 0); zone(cx - R, cy - R, 2 * R, 2 * R, ptt ? HOLD : TAP, ptt ? A_HOLD : A_POWER, null);
        boolean cl = cur.key.equals("clean") && !cur.changed() && !echo; float bw = Math.min(66, cx - R - 34 - 12); g.rect(12, cy - 36, bw, 72, 18, cl ? NAVY : CARD); Face.draw(g, Voices.byId("clean"), 12 + bw / 2, cy - 10, 17); fit("קול נקי", 12 + bw / 2, cy + 27, 13, true, cl ? ON : INK, 0, bw - 6); zone(6, cy - 42, bw + 12, 84, TAP, A_CLEAN, null); float ex = W - 12 - bw; g.rect(ex, cy - 36, bw, 72, 18, echo ? NAVY : CARD); icon(I_ECHO, ex + bw / 2, cy - 10, 30, echo ? ON : NAVY); fit(echo ? "הד פעיל" : "הוספת הד", ex + bw / 2, cy + 27, 13, true, echo ? ON : INK, 0, bw - 6); zone(ex - 6, cy - 42, bw + 12, 84, TAP, A_ECHO, null);
        y = cy + R + 38;
        if (ptt && run) { btn(W / 2 - 60, y - 4, 120, 38, "כיבוי", null, SOFT, NAVY, A_POWER, null); y += 44; }
        g.rect(16, y, W - 32, 76, 18, CARD); Face.draw(g, Voices.byId(cur.base), W - 54, y + 38, 26); fit(cur.title(), W - 92, y + 34, 18, true, INK, 1, W - 230); fit(cur.second.length() > 0 ? "מעורב עם " + Voices.byId(cur.second).name : "לחץ להחלפת קול", W - 92, y + 56, 13, false, SUB, 1, W - 230); zone(120, y, W - 136, 76, TAP, A_CHOOSE, 0);
        g.rect(26, y + 16, 44, 44, 14, SOFT); icon(I_GEAR, 48, y + 38, 22, NAVY); zone(24, y + 12, 48, 52, TAP, A_TUNE, null); g.rect(78, y + 16, 44, 44, 14, SOFT); icon(I_DICE, 100, y + 38, 22, NAVY); zone(76, y + 12, 48, 52, TAP, A_RANDOM, null); y += 88;
        float hw = (W - 44) / 2; boolean mu = e != null && e.muted; btn(W - 16 - hw, y, hw, 56, mu ? "ביטול השתקה" : "השתקה", mu ? I_MIC : I_OFF, mu ? RED : CARD, mu ? 0xFFFFFFFF : INK, A_MUTE, null); boolean rc = h.recording(); btn(16, y, hw, 56, rc ? "עצירה " + time(h.recSecs()) : "הקלטה", rc ? I_STOP : I_MIC, rc ? RED : CARD, rc ? 0xFFFFFFFF : INK, A_REC, null); y += 68;
        g.rect(16, y, W - 32, 62, 16, CARD); slider(36, y + 10, W - 72, "עוצמה", pct(volume), volume, S_VOL); y += 74;
        if (big) { t("מועדפים", W - 20, y + 16, 16, true, INK, 1); y += 28; int n = 0; for (String f : fav) { Spec s = find(f); if (s == null) continue; float x = n % 2 == 0 ? W - 16 - hw : 16; boolean sel = cur.key.equals(s.key); g.rect(x, y, hw, 68, 18, sel ? NAVY : CARD); Face.draw(g, Voices.byId(s.base), x + hw - 36, y + 34, 22); fit(s.title(), x + hw - 68, y + 40, 16, true, sel ? ON : INK, 1, hw - 80); zone(x, y, hw, 68, TAP, A_PICK, s); if (n++ % 2 == 1) y += 78; } if (n % 2 == 1) y += 78; if (n == 0) y = para("לחץ על הכוכב ליד קול כדי להוסיף אותו לכאן.", W - 20, y, W - 40, 14, false, SUB, 1) + 10; }
return y + 8;
    }
    static String time(int s) { return s / 60 + ":" + (s % 60 < 10 ? "0" : "") + s % 60; }
    float voices() {
        float y = 4; if (pickFor == 0) { float hw = (W - 44) / 2; hw = (W - 52) / 3; btn(W - 16 - hw, y, hw, 48, "אקראי", I_DICE, NAVY, ON, A_RANDOM, null); btn(26 + hw, y, hw, 48, "כוונון", I_GEAR, CARD, INK, A_TUNE, null); btn(16, y, hw, 48, "נקי", I_BACKTO, CARD, INK, A_CLEAN, null); y += 60; } else if (pickFor == 3) { btn(16, y, W - 32, 48, "בלי קול שני", null, CARD, INK, A_NOSEC, null); y += 60; }
        int n = Voices.CATS.length + (pickFor != 3 && mine.size() > 0 ? 1 : 0); float x = W - 16; for (int i = 0; i < n; i++) { String s = i == Voices.CATS.length ? "שלי" : Voices.CATS[i]; float w = g.width(s, 14.5f, true) + 26; if (x - w < 16) { x = W - 16; y += 44; } boolean on = cat == i; g.rect(x - w, y, w, 36, 18, on ? INK : CARD); t(s, x - w / 2, y + 23.5f, 14.5f, true, on ? BG : SUB, 0); zone(x - w, y - 3, w, 42, TAP, A_CAT, i); x -= w + 8; } y += 50;
        List<Spec> l = new ArrayList<Spec>(); if (cat == Voices.CATS.length) l.addAll(mine); else for (V v : Voices.ALL) if (v.cat == cat) l.add(Spec.of(v.id)); int cols = W > 480 ? 4 : 3; float w = (W - 32 - (cols - 1) * 10) / cols; String key = pickFor == 1 ? pa.key : pickFor == 2 ? pb.key : pickFor == 3 ? cur.second : cur.key;
        for (int i = 0; i < l.size(); i++) { Spec s = l.get(i); float cx = W - 16 - (i % cols) * (w + 10) - w / 2; boolean on = s.key.equals(key); g.rect(cx - w / 2, y, w, 116, 18, on ? NAVY : CARD); Face.draw(g, Voices.byId(s.base), cx, y + 50, 27); fit(s.title(), cx, y + 101, 14.5f, true, on ? ON : INK, 0, w - 12); zone(cx - w / 2, y, w, 116, TAP, A_PICK, s);
            if (pickFor == 0) { boolean fv = fav.contains(s.key); float sx = cx - w / 2 + 16, sy = y + 16; if (fv) solid(I_STAR, sx, sy, 18, AMBER); else icon(I_STAR, sx, sy, 17, on ? alpha(ON, 150) : LINE); zone(sx - 16, y, 38, 38, TAP, A_FAV, s.key); if (s.custom()) { icon(I_BIN, cx + w / 2 - 16, sy, 17, on ? ON : SUB); zone(cx + w / 2 - 38, y, 38, 38, TAP, A_DELV, s); } }
            if (i % cols == cols - 1 || i == l.size() - 1) y += 126; }
        return y + 8;
    }
    float sounds() {
        float y = 4; int cols = 3; float w = (W - 32 - 20) / 3; g.rect(16, y, W - 32, 62, 16, CARD); slider(36, y + 10, W - 72, "עוצמת הצלילים", pct(soundVol), soundVol, S_SND); y += 74;
        for (int q = 0; q < Sounds.GROUPS.length; q++) { t(Sounds.GROUPS[q], W - 20, y + 16, 16, true, INK, 1); y += 27; int[] in = Sounds.IN[q]; for (int i = 0; i < in.length; i++) { float x = W - 16 - w - (i % 3) * (w + 10); g.rect(x, y, w, 54, 16, CARD); fit(Sounds.NAMES[in[i]], x + w / 2, y + 32.5f, 15, true, INK, 0, w - 12); zone(x, y, w, 54, TAP, A_SND, in[i]); if (i % 3 == 2 || i == in.length - 1) y += 64; } y += 4; }
        y = para("הסירנות הן למשחק בלבד. אסור להשמיע אותן בכביש או ברחוב.", W - 20, y - 4, W - 40, 13, false, SUB, 1) + 8;
        btn(16, y, W - 32, 44, "עצירת כל הצלילים", I_STOP, CARD, INK, A_STOPSND, null); y += 60;
        t("הכפתורים שלי", W - 20, y + 16, 17, true, INK, 1); y += 28; for (Host.Snd s : h.sounds()) { g.rect(16, y, W - 32, 56, 16, CARD); solid(I_PLAY, W - 42, y + 28, 22, NAVY); fit(s.name, W - 66, y + 34, 15.5f, true, INK, 1, W - 140); zone(70, y, W - 86, 56, TAP, A_SND, s); icon(I_BIN, 42, y + 28, 21, SUB); zone(16, y, 54, 56, TAP, A_DELSND, s); y += 64; }
        btn(16, y, W - 32, 50, "הוספת קובץ שמע", I_PLUS, NAVY, ON, A_ADDSND, null); y += 56; y = para("רק הקלטות שלך או כאלה שיש לך רשות להשתמש בהן.", W - 20, y, W - 40, 13, false, SUB, 1) + 12;
        t("הקלטות", W - 20, y + 16, 17, true, INK, 1); y += 28; List<Host.Rec> rs = h.recs(); if (rs.isEmpty()) y = para("עדיין אין הקלטות. לחץ על הקלטה במסך המיקרופון, והקול יישמר כאן אחרי השינוי.", W - 20, y, W - 40, 14, false, SUB, 1) + 8;
        for (Host.Rec r : rs) { boolean p = r.file.equals(h.playing()); g.rect(16, y, W - 32, 60, 16, CARD); solid(p ? I_STOP : I_PLAY, W - 42, y + 30, 22, NAVY); fit(r.name, W - 66, y + 28, 15, true, INK, 1, W - 150); t(time(r.secs), W - 66, y + 47, 12.5f, false, SUB, 1); zone(76, y, W - 92, 60, TAP, A_PLAY, r); for (int i = 0; i < 3; i++) g.circle(34 + i * 7, y + 30, 2.3f, SUB); zone(16, y, 60, 60, TAP, A_REC_MENU, r); y += 68; }
        return y + 8;
    }
    float tools() {
        float y = 6; String[][] c = {{"כריזה", "צליל פתיחה ואחריו ההודעה שלך, כמו בבריכה או בתחנה", I_HORN}, {"שיחה בשני קולות", "שני אנשים, טלפון אחד, ולכל אחד קול משלו", I_TALK}, {"האזנה לחדר", "הטלפון נשאר בחדר, שומעים באוזניות ואפשר להקליט", I_HEAD}}; int[] a = {A_GOANN, A_GOTALK, A_ROOM};
        for (int i = 0; i < 3; i++) { g.rect(16, y, W - 32, 112, 22, CARD); g.rect(W - 92, y + 28, 56, 56, 18, NAVY); icon(c[i][2], W - 64, y + 56, 30, ON); t(c[i][0], W - 106, y + 42, 19, true, INK, 1); para(c[i][1], W - 106, y + 50, W - 150, 14, false, SUB, 1); zone(16, y, W - 32, 112, TAP, a[i], null); y += 124; } return y;
    }
    float announce() {
        Engine e = h.engine(); boolean wait = ann && (!h.running() || e != null && (e.chiming || e.measuring())); float y = 6; g.rect(16, y, W - 32, 176, 26, ann ? AMBER : NAVY); int f = ann ? 0xFF2A1A02 : ON; icon(ann && !wait ? I_STOP : I_HORN, W / 2, y + 62, 60, f); t(!ann ? "התחלת כריזה" : wait ? "רגע, הצליל מתנגן" : "דבר עכשיו", W / 2, y + 124, 23, true, f, 0); t(!ann ? "קודם צליל, ואז המיקרופון נפתח" : "לחץ כאן לסיום", W / 2, y + 150, 14, false, f, 0); zone(16, y, W - 32, 176, TAP, A_ANN, null); y += 192;
        t("צליל הפתיחה", W - 20, y + 16, 17, true, INK, 1); y += 28; float hw = (W - 44) / 2; for (int i = 0; i < Sounds.CHIMES.length; i++) { boolean on = chime == i; float w = i == 0 ? W - 32 : hw, x = i == 0 ? 16 : i % 2 == 1 ? W - 16 - hw : 16; g.rect(x, y, w, 52, 16, on ? NAVY : CARD); fit(Sounds.CHIMES[i], x + w / 2, y + 32, 16, true, on ? ON : INK, 0, w - 20); zone(x, y, w, 52, TAP, A_CHIMEK, i); if (i == 0 || i % 2 == 0) y += 62; } y += 4;
        g.rect(16, y, W - 32, 138, 18, CARD); toggle(y, "צליל גם בסיום", "סוגר את ההודעה כמו במערכת אמיתית", closing, A_CLOSING); g.line(32, y + 70, W - 32, y + 70, 1, LINE); toggle(y + 70, "קול של רמקול כריזה", "כשכבוי, הכריזה בקול שבחרת", horn, A_HORN); return y + 154;
    }
    float talk(float vh) {
        float y = para("כל אחד מחזיק את הכפתור שלו ומדבר. הקול מתחלף מיד.", W - 20, 0, W - 40, 14, false, SUB, 1) + 6; float hh = Math.max(180, (vh - y - 22) / 2);
        for (int i = 1; i <= 2; i++) { Spec s = i == 1 ? pa : pb; boolean on = talking == i; int c = i == 1 ? NAVY : dark ? 0xFF8CCBB9 : 0xFF2C6E62; g.rect(16, y, W - 32, hh, 24, on ? AMBER : c); int f = on ? 0xFF2A1A02 : ON; float cy = y + hh / 2 - 12; g.circle(W / 2, cy - 16, 44, alpha(CARD, dark ? 90 : 235)); Face.draw(g, Voices.byId(s.base), W / 2, cy - 16, 33); fit(s.title(), W / 2, cy + 54, 21, true, f, 0, W - 80); t(on ? "מדבר עכשיו" : "לחץ והחזק", W / 2, cy + 78, 14, false, f, 0); zone(16, y, W - 32, hh, HOLD, A_TALK, i);
            g.rect(28, y + 12, 104, 36, 18, alpha(ON, 40)); t("החלפת קול", 80, y + 35, 13.5f, true, f, 0); zone(24, y + 6, 114, 48, TAP, A_CHOOSE, i); y += hh + 10; } return y + 2;
    }
    float settings() {
        float y = 4; float y0 = y; g.rect(16, y, W - 32, 70 * 11 - 2, 18, CARD); toggle(y, "ביטול הד אוטומטי", "לומד את ההד תוך כדי דיבור ומוחק אותו", cancel, A_CANCEL); y += 70;
        toggle(y, "לחץ ודבר", "המיקרופון פתוח רק בזמן לחיצה", ptt, A_PTT); y += 70; toggle(y, "כפתורים גדולים למועדפים", "החלפת קול מהירה במסך הראשי", big, A_BIG); y += 70; toggle(y, "מניעת צפצוף", "מזהה שריקה מהבוקסה ומנמיך אותה", howl, A_HOWL); y += 70; toggle(y, "ניקוי רעשי רקע", "מנמיך רעש כשלא מדברים", denoise, A_DEN); y += 70; toggle(y, "הגנה מקפיצות עוצמה", "צעקה פתאומית לא תפוצץ את הבוקסה", guard, A_GUARD); y += 70; toggle(y, "עבודה כשהמסך כבוי", "השידור ממשיך גם ברקע", bg, A_BG); y += 70; toggle(y, "המלצה לחבר בוקסה", "תזכורת קצרה לפני ההפעלה", tips, A_TIPS); y += 70; toggle(y, "בידוד רעשים בהקלטה", "מנקה רעש ומחזק דיבור שקט", isolate, A_ISO); y += 70; toggle(y, "שמירה גם בתיקיית המוזיקה", "הקלטות יופיעו בנגן של הטלפון", copy, A_COPY); y += 70; toggle(y, "צלילי רקע במקומות", "טפטוף במערה, רוח בהרים ועוד", amb, A_AMB); y += 70;
        for (int i = 1; i < 11; i++) g.line(32, y0 + i * 70, W - 32, y0 + i * 70, 1, LINE); y += 10;
        g.rect(16, y, W - 32, 62, 16, CARD); slider(36, y + 10, W - 72, "רגישות המיקרופון", pct(sens / 2), sens / 2, S_SENS); y += 72;
        g.rect(16, y, W - 32, 60, 16, CARD); t("מיקרופון", W - 32, y + 36, 16, true, INK, 1); fit(h.mic(), 32, y + 36, 14, false, NAVY, -1, W - 170); zone(16, y, W - 32, 60, TAP, A_MICS, null); y += 70;
        g.rect(16, y, W - 32, 96, 16, CARD); t("מראה", W - 32, y + 28, 16, true, INK, 1); String[] n = {"אוטומטי", "בהיר", "כהה"}; float w = (W - 64 - 16) / 3; for (int i = 0; i < 3; i++) btn(W - 32 - w - i * (w + 8), y + 42, w, 42, n[i], null, theme == i ? NAVY : SOFT, theme == i ? ON : INK, A_THEME, i); y += 106;
        btn(16, y, W - 32, 54, "אודות", I_INFO, CARD, INK, A_ABOUT, null); return y + 68;
    }
    float tune() {
        float y = 4; g.rect(16, y, W - 32, 84, 18, CARD); Face.draw(g, Voices.byId(cur.base), W - 58, y + 42, 29); if (cur.second.length() > 0) Face.draw(g, Voices.byId(cur.second), W - 116, y + 42, 22); fit(cur.title(), 34, y + 48, 19, true, INK, -1, W - 200); y += 94; float x = 36, w = W - 72;
        g.rect(16, y, W - 32, 5 * 60 + 14, 18, CARD); y += 14; slider(x, y, w, "גובה הקול", sign(cur.pitch), (cur.pitch + 12) / 24, S_PITCH); y += 60; slider(x, y, w, "עומק", sign(cur.depth * 10), (cur.depth + 1) / 2, S_DEPTH); y += 60; slider(x, y, w, "חום", sign(cur.warm * 10), (cur.warm + 1) / 2, S_WARM); y += 60; slider(x, y, w, "הד חוזר", pct(cur.echo), cur.echo, S_ECHO); y += 60; slider(x, y, w, "תהודת חדר", pct(cur.room), cur.room, S_ROOM); y += 70;
        boolean sec = cur.second.length() > 0; g.rect(16, y, W - 32, sec ? 122 : 62, 18, CARD); t("ערבוב קול שני", W - 34, y + 37, 16, true, INK, 1); btn(28, y + 10, 130, 42, sec ? Voices.byId(cur.second).name : "בחירה", null, SOFT, NAVY, A_CHOOSE, 3); if (sec) { slider(x, y + 66, w, "כמה מהקול השני", pct(cur.mix), cur.mix, S_MIX); y += 60; } y += 74;
        float hw = (W - 44) / 2; btn(W - 16 - hw, y, hw, 52, "שמירה בשם", I_PLUS, NAVY, ON, A_SAVEV, null); btn(16, y, hw, 52, "איפוס", null, CARD, INK, A_RESET, null); y += 64; btn(16, y, W - 32, 48, h.running() ? "עצירה" : "הפעלה לניסיון", h.running() ? I_STOP : I_MIC, h.running() ? RED : CARD, h.running() ? 0xFFFFFFFF : INK, A_POWER, null); return y + 64;
    }
    String sign(float v) { int r = Math.round(v); return r == 0 ? "0" : r > 0 ? "\u200E+" + r : "\u200E" + r; }
    float room() {
        boolean on = room && h.running(); float y = 4; if (on) { g.rect(16, y, W - 32, 58, 16, RED); g.circle(W - 40, y + 29, 6, 0xFFFFFFFF); t(h.recording() ? "המיקרופון פועל ומקליט " + time(h.recSecs()) : "המיקרופון פועל ושומע את החדר", W - 58, y + 34.500f, 16, true, 0xFFFFFFFF, 1); y += 70; }
        y = para("משאירים את הטלפון בחדר ושומעים באוזניות. מתאים לתינוק ישן, או לשמוע שיעור מרחוק ברשות.", W - 20, y, W - 40, 15.5f, false, INK, 1) + 10;
        btn(16, y, W - 32, 62, on ? "עצירה" : "התחלת האזנה", on ? I_STOP : I_HEAD, on ? CARD : NAVY, on ? RED : ON, A_ROOMGO, null); y += 74; boolean rc = on && h.recording(); btn(16, y, W - 32, 56, rc ? "סיום ושמירת ההקלטה" : "הקלטה לטלפון", rc ? I_STOP : I_MIC, rc ? RED : CARD, rc ? 0xFFFFFFFF : on ? INK : SUB, A_REC, null); y += 68; g.rect(16, y, W - 32, 68, 18, CARD); toggle(y - 1, "בידוד רעשים בהקלטה", "מנקה רעש ומחזק דיבור שקט", isolate, A_ISO); y += 80;
        g.rect(16, y, W - 32, 134, 18, CARD); slider(36, y + 14, W - 72, "הגברה", "פי " + (Math.round(roomBoost * 10) % 10 == 0 ? "" + Math.round(roomBoost) : "" + Math.round(roomBoost * 10) / 10f), (roomBoost - 1) / 9, S_BOOST); slider(36, y + 76, W - 72, "עוצמה באוזניות", pct(roomVol), roomVol, S_RVOL); y += 146;
        if (on && h.engine() != null) { float lv = Math.min(1, (float) Math.sqrt(h.engine().inLevel)); g.rect(16, y, W - 32, 12, 6, LINE); g.rect(W - 16 - (W - 32) * lv, y, (W - 32) * lv, 12, 6, AMBER); y += 26; }
        g.rect(16, y, W - 32, 0, 0, CARD); y = para("", W - 20, y, W - 40, 14, true, INK, 1) + 8; y = para("מותר להאזין ולהקליט רק בידיעת מי שנמצא בחדר. האזנה או הקלטה של אחרים בלי ידיעתם אסורה בחוק.", W - 20, y, W - 40, 14, false, SUB, 1) + 8; y = para("הטווח תלוי בבלוטוס, בדרך כלל כ-10 מטרים. התחל בעוצמה נמוכה כדי לשמור על השמיעה.", W - 20, y, W - 40, 14, false, SUB, 1); return y + 20;
    }
    static final String SIG = "M277 43 C265 43 260 44 256 46 C254 47 250 48 247 49 C221 56 193 84 188 107 C187 112 186 117 185 120 C184 126 184 139 186 144 C187 146 188 150 189 153 C189 157 191 159 192 161 C193 163 195 166 196 167 C198 171 205 178 209 181 C211 183 214 185 215 186 C216 188 219 189 221 190 C228 194 227 198 220 200 C218 200 215 201 212 203 C209 204 206 205 205 205 C205 205 203 206 201 208 C199 209 196 210 194 211 C174 220 136 254 129 270 C129 272 127 274 126 275 C124 280 116 298 115 304 C113 314 114 340 116 346 C117 348 118 351 119 353 C122 363 131 374 141 380 C150 386 155 389 159 389 C161 390 165 391 167 392 C179 397 220 397 236 392 C240 391 245 390 248 389 C251 389 254 388 256 387 C258 386 261 385 263 384 C273 381 297 369 305 364 C328 349 339 340 357 322 C378 300 382 293 378 288 C373 282 367 284 358 296 C342 315 317 338 303 345 C301 346 299 347 298 348 C296 350 294 351 292 352 C290 352 288 353 287 354 C285 356 274 361 271 362 C269 363 266 364 265 365 C263 366 259 367 257 368 C255 368 252 369 250 370 C247 372 243 373 237 374 C232 374 227 376 224 376 C211 380 185 380 173 376 C169 375 165 374 163 373 C161 373 158 371 156 370 C154 368 152 367 152 367 C149 367 137 353 135 347 C134 345 133 342 132 340 C129 333 129 313 132 304 C134 302 135 297 135 295 C139 278 160 254 184 238 C198 229 200 228 202 227 C203 227 205 225 207 224 C213 220 231 214 241 211 C245 211 250 209 252 208 C257 206 261 205 277 205 C301 205 309 203 309 195 C309 186 303 184 286 186 C271 188 268 188 262 186 C259 185 254 184 251 184 C248 183 243 181 240 180 C237 179 234 178 234 178 C230 178 214 164 209 155 C202 143 200 111 207 104 C207 103 208 101 210 99 C212 94 222 83 225 80 C236 72 249 66 257 65 C260 64 265 63 268 62 C278 58 308 58 316 62 C318 63 322 64 325 65 C335 67 352 80 357 90 C360 97 364 100 368 100 C387 94 359 55 331 49 C329 48 326 47 324 46 C317 43 299 41 277 43 Z M774 57 C772 58 770 61 768 64 C743 97 706 105 660 90 C656 88 650 87 647 86 C643 86 639 85 636 84 C633 82 629 81 625 81 C620 80 614 79 610 79 C591 75 572 78 561 85 C548 93 537 108 535 120 C535 123 534 126 533 129 C531 134 532 137 536 140 C542 144 549 138 551 126 C552 122 552 122 557 114 C568 95 598 89 631 99 C633 100 638 101 642 102 C646 103 650 104 652 105 C655 107 658 108 663 109 C667 109 673 110 675 111 C685 115 716 115 726 112 C731 110 744 107 745 107 C747 108 746 112 742 118 C739 122 733 131 727 139 C725 142 721 148 717 153 C713 158 707 166 704 171 C697 180 687 192 676 203 C674 206 669 211 667 214 C662 219 661 220 651 221 C642 222 637 223 633 224 C632 225 627 226 624 227 C618 228 616 228 612 230 C610 231 607 232 607 232 C605 232 600 235 598 237 C593 242 598 248 605 246 C606 245 610 244 614 243 C617 242 620 241 621 240 C623 239 640 235 642 235 C645 236 643 240 633 250 C629 255 617 267 607 278 C572 314 547 340 541 348 C539 349 536 353 532 356 C518 372 516 377 521 382 C524 386 530 385 537 379 C552 366 565 361 585 359 C595 358 618 361 628 365 C630 366 634 367 635 367 C640 368 642 369 646 371 C647 372 650 373 651 373 C653 374 675 384 680 387 C682 388 685 389 688 389 C690 390 694 391 696 392 C709 398 735 401 748 398 C751 397 756 396 760 395 C765 395 769 393 772 392 C774 391 777 390 778 390 C783 389 795 382 815 368 C819 365 835 350 839 345 C845 336 853 324 855 321 C856 319 857 316 858 315 C869 294 869 285 859 285 C855 285 848 291 848 295 C848 296 836 319 834 323 C823 337 805 355 794 361 C792 362 791 364 789 364 C788 365 786 367 784 368 C782 369 779 370 778 371 C774 374 749 381 739 382 C724 383 697 377 688 371 C686 370 684 368 682 368 C680 367 677 365 675 365 C674 364 671 362 668 361 C661 359 654 355 651 354 C650 353 646 352 644 352 C641 351 637 350 634 348 C631 347 628 346 624 345 C621 345 616 344 614 343 C606 341 595 340 584 341 C568 342 567 344 608 301 C620 289 632 276 634 274 C636 272 641 266 646 261 C650 257 658 249 663 243 C669 236 673 233 674 233 C678 232 699 234 705 235 C709 236 713 238 716 238 C719 239 722 240 725 241 C730 242 732 242 734 240 C740 235 734 229 720 227 C716 226 711 225 709 224 C706 223 702 222 697 222 C684 221 684 220 702 199 C713 187 714 185 723 173 C727 168 731 163 732 162 C734 160 736 157 738 154 C740 151 743 146 746 143 C748 140 750 136 751 134 C752 133 754 131 754 130 C755 129 757 126 758 125 C762 117 768 107 770 103 C772 100 773 98 773 98 C773 97 774 95 775 93 C777 91 778 88 779 86 C779 84 781 81 781 79 C784 74 787 67 787 64 C788 58 779 53 774 57 Z M426 360 C415 366 417 382 429 385 C439 388 450 378 446 369 C443 359 434 356 426 360 Z M908 360 C902 364 900 369 902 376 C905 390 927 388 929 374 C930 362 918 354 908 360 Z M505 422 C475 422 450 423 434 424 C420 424 393 425 374 426 C345 427 337 427 322 429 C313 430 297 432 288 432 C269 433 267 433 252 435 C247 436 237 437 231 438 C225 438 215 439 210 440 C204 441 196 441 191 442 C179 443 173 444 165 446 C161 446 152 448 146 448 C137 449 132 450 127 451 C123 452 116 454 111 454 C106 455 99 456 95 457 C85 460 70 463 63 464 C52 466 49 468 51 472 C52 474 54 475 61 473 C64 472 69 471 73 470 C77 470 82 469 85 468 C89 466 94 465 99 465 C108 464 123 461 139 458 C144 457 153 455 160 455 C167 454 176 453 180 452 C185 450 191 450 202 449 C211 448 222 447 227 447 C242 444 245 444 255 443 C260 443 270 442 276 441 C283 441 293 440 300 439 C306 439 314 438 317 438 C320 438 332 437 344 436 C376 434 380 434 449 432 C468 432 542 430 565 429 C584 429 679 430 693 431 C698 431 716 432 734 432 C789 434 804 434 805 436 C805 438 788 440 741 442 C714 443 712 444 696 446 C689 447 676 448 668 448 C648 449 646 449 633 451 C628 452 617 454 610 454 C603 455 592 456 586 457 C580 459 573 460 572 460 C570 460 566 461 562 461 C558 462 551 463 545 464 C539 465 533 466 529 467 C526 468 519 469 515 470 C510 471 503 472 500 473 C496 474 491 475 489 476 C486 476 481 477 478 478 C474 479 469 481 467 481 C465 482 461 483 459 483 C457 484 453 485 450 486 C446 487 442 488 440 489 C438 490 433 491 430 492 C426 493 422 494 421 495 C420 495 416 496 414 497 C407 499 405 502 407 506 C408 507 412 507 416 505 C418 504 423 502 427 501 C432 500 439 497 444 496 C448 494 455 493 458 492 C461 492 466 491 470 490 C473 488 478 487 480 486 C483 486 488 485 492 484 C495 483 500 482 501 481 C502 481 507 480 511 479 C515 478 522 477 527 476 C532 476 538 474 541 473 C545 472 550 471 558 471 C566 470 573 469 578 468 C582 466 591 465 596 465 C601 464 609 463 613 462 C620 462 646 458 657 457 C660 456 671 456 682 455 C693 454 708 453 715 453 C742 450 749 449 779 449 C796 448 815 448 822 447 C845 446 895 445 927 446 C960 447 961 447 963 443 C966 439 963 438 948 437 C943 437 933 436 927 435 C921 434 910 434 901 433 C877 432 875 432 848 429 C826 428 817 427 790 426 C773 426 745 425 728 424 C676 421 610 420 505 422 Z";
    float about(float vh) {
        float y = 8, c = W / 2; g.rect(c - 36, y, 72, 72, 20, dark ? 0xFF1F4E8C : NAVY); icon(I_MIC, c, y + 36, 46, 0xFFFFFFFF); y += 72; t("מיקרופון", c, y + 32, 23, true, INK, 0); t("גרסה " + h.version(), c, y + 54, 14, false, SUB, 0); y += 68;
        t("האפליקציה נבנתה לצורך אישי.", c, y + 14, 16, false, INK, 0); t("מוזמנים ליהנות ממנה.", c, y + 38, 16, false, INK, 0); y += 48; float sw = Math.min(230, W - 100); g.path(SIG, c - sw / 2, y, sw / 1000, 0, NAVY); y += sw * .53f + 12;
        String[][] l = {{"אחריות", "השימוש באחריות המשתמש בלבד, ללא אחריות מכל סוג."}, {"הקלטה והאזנה", "יש להקליט ולהאזין רק בידיעת הנוכחים ובהסכמתם. אין להשתמש בשינוי הקול כדי להתחזות לאדם אחר, להטעות או להטריד."}, {"פרטיות", "האפליקציה פועלת בלי אינטרנט. ההקלטות נשמרות בטלפון בלבד, גם בתיקיית המוזיקה אם זה מופעל, ויוצאות ממנו רק אם בחרת לשתף."}, {"זכויות", "הקולות, הצלילים, הציורים והסמלים נוצרו במיוחד לאפליקציה, ואין בה קוד או הקלטות של אחרים. הקולות אינם חיקוי של אדם מסוים. קבצים שאתה מוסיף הם באחריותך."}, {"שמירה על השמיעה", "עוצמה גבוהה לאורך זמן, בעיקר באוזניות, עלולה לפגוע בשמיעה."}, {"סירנות", "צלילי הסירנה הם למשחק בלבד. אין להשמיע אותם בדרך או במקום שבו אפשר לחשוב שמדובר ברכב חירום."}};
        for (String[] s : l) { t(s[0], W - 24, y + 14, 14.5f, true, INK, 1); y = para(s[1], W - 24, y + 20, W - 48, 13.5f, false, SUB, 1) + 10; } return y + 12;
    }
    void sheet() {
        zone(0, 0, W, H, TAP, A_CLOSE, null); g.rect(0, 0, W, H, 0, 0x99060C16); float w = W - 24; int rows = 0; Host.Rec r = null; float sh = 0; String[] ms = null;
        if (sheet == 1) sh = 252; else if (sheet == 2) { ms = h.mics(); sh = 76 + ms.length * 54 + 16; } else if (sheet == 3) sh = 76 + 4 * 54 + 16; else sh = 166; float y = H - sh - 12; g.rect(12, y, w, sh, 24, CARD); zone(12, y, w, sh, TAP, 0, null); float R = W - 34, hw = (w - 44) / 2;
        if (sheet == 1) { t("כדאי לחבר בוקסה", R, y + 40, 20, true, INK, 1); float e = para("לשמיעה טובה מומלץ לחבר בוקסה בכבל או בבלוטוס. אפשר גם להמשיך עם הרמקול של הטלפון, אבל אז יש יותר סיכוי לצפצוף.", R, y + 52, w - 44, 15, false, SUB, 1); btn(28, y + sh - 122, w - 32, 50, "חיבור בבלוטוס", null, NAVY, ON, A_BT, null); btn(28, y + sh - 64, w - 32, 48, "המשך בלי", null, SOFT, INK, A_TIPGO, null); }
        else if (sheet == 2) { t("בחירת מיקרופון", R, y + 42, 20, true, INK, 1); for (int i = 0; i < ms.length; i++) { float yy = y + 66 + i * 54; boolean on = ms[i].equals(h.mic()); if (on) g.rect(22, yy, w - 20, 48, 14, SOFT); fit(ms[i], R, yy + 30, 16, on, on ? NAVY : INK, 1, w - 50); zone(12, yy, w, 52, TAP, A_SETMIC, ms[i]); } }
        else if (sheet == 3) { r = (Host.Rec) sheetArg; fit(r.name, R, y + 42, 19, true, INK, 1, w - 44); String[] n = {"שיתוף", "שמירה בטלפון", "הפיכה לכפתור צליל", "מחיקה"}, ic = {I_SHARE, I_SAVE, I_PLUS, I_BIN}; int[] a = {A_SHARE, A_SAVE, A_TOSND, A_DEL}; for (int i = 0; i < 4; i++) { float yy = y + 66 + i * 54; int c = i == 3 ? RED : INK; icon(ic[i], R - 11, yy + 25, 22, c); t(n[i], R - 36, yy + 30, 16, true, c, 1); zone(12, yy, w, 52, TAP, a[i], r); } }
        else { t("למחוק?", R, y + 42, 20, true, INK, 1); fit(sheetArg instanceof Spec ? ((Spec) sheetArg).title() : sheetArg instanceof Host.Rec ? ((Host.Rec) sheetArg).name : ((Host.Snd) sheetArg).name, R, y + 70, 15, false, SUB, 1, w - 44); btn(W - 28 - hw, y + sh - 66, hw, 50, "מחיקה", null, RED, 0xFFFFFFFF, A_YESDEL, sheetArg); btn(28, y + sh - 66, hw, 50, "ביטול", null, SOFT, INK, A_CLOSE, null); }
    }

    // ---------- input ----------
    static final class Ptr { Zone z; float x0, y0, ly; long t; boolean moved; float vy; } final Map<Integer, Ptr> ptrs = new HashMap<Integer, Ptr>();
    /** type 0 down, 1 move, 2 up, 3 cancel */
    public void touch(int type, int id, float x, float y, long time) {
        if (type == 0) { fling = 0; Ptr p = new Ptr(); p.x0 = x; p.y0 = p.ly = y; p.t = time; for (int i = front.size() - 1; i >= 0; i--) { Zone z = front.get(i); if (x >= z.x && x < z.x + z.w && y >= z.y && y < z.y + z.h) { p.z = z; break; } } ptrs.put(id, p); if (p.z != null && p.z.kind == HOLD) hold(p.z, true); h.redraw(); return; }
        Ptr p = ptrs.get(id); if (p == null) return;
        if (type == 1) {
            if (p.z != null && p.z.kind == HOLD) return; float dx = x - p.x0, dy = y - p.y0;
            if (p.z != null && p.z.kind == SLIDE) { if (!p.moved && Math.abs(dx) > 5 && Math.abs(dx) > Math.abs(dy)) p.moved = true; if (p.moved) { slide(p.z, x, false); return; } }
            if ((p.moved || Math.abs(dy) > 9) && sheet == 0) { if (p.z != null && p.z.kind == SLIDE) p.z = null; p.moved = true; scroll[page] -= y - p.ly; float dt = Math.max(1, time - p.t); p.vy = p.vy * .6f + (-(y - p.ly) / dt * 1000) * .4f; h.redraw(); if (scroll[page] < 0) scroll[page] = 0; if (scroll[page] > Math.max(0, maxScroll)) scroll[page] = Math.max(0, maxScroll); }
            if (Math.abs(dy) > 9 || p.moved) { p.ly = y; p.t = time; } return;
        }
        ptrs.remove(id); if (p.z != null && p.z.kind == HOLD) { hold(p.z, false); h.redraw(); return; }
        if (type == 3) return; if (p.z != null && p.z.kind == SLIDE) { slide(p.z, x, true); return; }
        if (p.moved) { if (time - p.t < 60) fling = p.vy; h.redraw(); return; } if (p.z != null) act(p.z.act, p.z.arg); h.redraw();
    }
    void hold(Zone z, boolean down) {
        Engine e;
        if (z.act == A_HOLD) { holding = down; if (down && !h.running()) { power(); } e = h.engine(); if (e != null && !room) { e.open = down; if (down) e.muted = false; } }
        else { int i = (Integer) z.arg; if (down) { talking = i; if (!h.running()) power(); } else { if (talking != i) return; talking = 0; } e = h.engine(); if (e != null && !room) { if (down) { e.setVoice(i == 1 ? pa : pb); e.muted = false; } e.open = down; } }
    }
    long lastSlide = 0;
    void slide(Zone z, float x, boolean end) {
        float[] a = (float[]) z.arg; float v = Math.max(0, Math.min(1, (a[0] + a[1] - x) / a[1])); boolean voice = false; Engine e = h.engine();
        switch (z.act) {
            case S_VOL: volume = v; if (e != null && !room) e.volume = v * 1.5f; if (end) h.put("volume", "" + v); break;
            case S_SENS: sens = Math.max(.1f, v * 2); if (e != null && !room) e.sens = sens; if (end) h.put("sens", "" + sens); break;
            case S_SND: soundVol = v; if (e != null) e.soundVol = v; if (end) h.put("soundVol", "" + v); break;
            case S_BOOST: roomBoost = 1 + Math.round(v * 18) / 2f; if (e != null && room) e.boost = roomBoost; if (end) h.put("roomBoost", "" + roomBoost); break;
            case S_RVOL: roomVol = v; if (e != null && room) e.volume = v; if (end) h.put("roomVol", "" + v); break;
            case S_PITCH: cur.pitch = Math.round(v * 24) - 12; voice = true; break; case S_DEPTH: cur.depth = Math.round(v * 20) / 10f - 1; voice = true; break; case S_WARM: cur.warm = Math.round(v * 20) / 10f - 1; voice = true; break;
            case S_ECHO: cur.echo = v < .03f ? 0 : v; voice = true; break; case S_ROOM: cur.room = v < .03f ? 0 : v; voice = true; break; case S_MIX: cur.mix = v; voice = true; break;
        }
        if (voice && (end || now - lastSlide > 90)) { lastSlide = now; if (e != null && !room) e.setVoice(cur); if (end) h.put("cur", cur.save()); } h.redraw();
    }
    void go(int p) {
        boolean special = page == TALK || page == ANN; int was = page; page = p; if (p <= SET) tab = p; fling = 0; maxScroll = 1e6f; if (was == p) return;
        if (special || p == TALK || p == ANN) { talking = 0; holding = false; ann = false; if (special && tempRun && h.running() && !room) { tempRun = false; h.stop(); } else if (!room) sync(); }
    }
    void power() {
        if (h.running()) { if (room) roomOff(); else h.stop(); return; }
        if (tips && !tipDone && h.outKind() == 0 && !ptt && page != TALK && page != ANN) { sheet = 1; return; } tempRun = page == TALK || page == ANN; h.start();
    }
    void roomOff() { room = false; h.roomMode(false); h.stop(); }
    /** the service was stopped from outside (notification, error) */
    public void stopped() { if (room) { room = false; h.roomMode(false); } holding = false; talking = 0; ann = false; tempRun = false; h.redraw(); }
    void setVoice(Spec s) { cur = s.copy(); h.put("cur", cur.save()); Engine e = h.engine(); if (e != null && !room && page != TALK && page != ANN) e.setVoice(cur); }
    /** back key; false when the app should close */
    public boolean back() {
        if (sheet != 0) { sheet = 0; h.redraw(); return true; }
        if (page == VOICES && pickFor != 0) { int f = pickFor; pickFor = 0; go(f == 3 ? TUNE : TALK); } else if (page == TUNE) go(tab); else if (page == ABOUT) go(SET); else if (page == ROOM || page == TALK || page == ANN) go(TOOLS); else if (page != MIC) go(MIC); else return false; h.redraw(); return true;
    }
    public void answered(int code, String text) { if (code != ASK_NAME || text == null || text.trim().length() == 0) return; Spec s = cur.copy(); s.key = "c:" + System.currentTimeMillis(); s.name = Spec.clean(text.trim()); mine.add(s); fav.add(s.key); lists(); setVoice(s); cat = Voices.CATS.length; h.toast("נשמר ב״שלי״ ובמועדפים"); h.redraw(); }
    void act(int a, Object o) {
        Engine e = h.engine();
        switch (a) {
            case A_TAB: pickFor = 0; go((Integer) o); break; case A_BACK: back(); break; case A_POWER: power(); break;
            case A_MUTE: if (e == null || !h.running()) { h.toast("קודם מפעילים את המיקרופון"); break; } e.muted = !e.muted; break;
            case A_REC: if (page == ROOM && !room) { h.toast("קודם מתחילים האזנה"); break; } if (!h.recording() && !h.running()) { h.toast("קודם מפעילים את המיקרופון"); break; } h.record(!h.recording()); break;
            case A_CHOOSE: pickFor = (Integer) o; tab = pickFor == 1 || pickFor == 2 ? TOOLS : pickFor == 3 ? tab : VOICES; int kt = tab; go(VOICES); if (pickFor != 0) tab = kt; break;
            case A_CAT: cat = (Integer) o; break;
            case A_PICK: { Spec s = (Spec) o; if (pickFor == 1) { pa = s.copy(); h.put("pa", pa.save()); pickFor = 0; go(TALK); } else if (pickFor == 2) { pb = s.copy(); h.put("pb", pb.save()); pickFor = 0; go(TALK); } else if (pickFor == 3) { cur.second = s.base; pickFor = 0; setVoice(cur); go(TUNE); } else setVoice(s); break; }
            case A_NOSEC: cur.second = ""; setVoice(cur); pickFor = 0; go(TUNE); break;
            case A_FAV: if (!fav.remove(o)) fav.add((String) o); lists(); break; case A_RANDOM: setVoice(Spec.random(rnd)); break; case A_TUNE: go(TUNE); break; case A_RESET: cur.reset(); setVoice(cur); break;
            case A_SAVEV: h.ask(ASK_NAME, "שם לקול החדש", cur.changed() ? "" : cur.title()); break; case A_DELV: sheet = 4; sheetArg = o; break;
            case A_BT: sheet = 0; h.openBluetooth(); break; case A_CLEAN: if (echo) { echo = false; keep("echo", false); if (e != null) e.addEcho = false; } setVoice(Spec.of("clean")); break; case A_ECHO: echo = !echo; keep("echo", echo); sync(); break; case A_CANCEL: cancel = !cancel; keep("cancel", cancel); sync(); break; case A_LATER: later = (Integer) o == 1; keep("later", later); sync(); break; case A_GOTALK: go(TALK); break; case A_GOANN: go(ANN); break;
            case A_CHIMEK: chime = (Integer) o; h.put("chimeKind", "" + chime); if (!ann) h.playBoard(Sounds.NAMES.length + chime * 2); break; case A_CLOSING: closing = !closing; keep("closing", closing); break; case A_HORN: horn = !horn; keep("horn", horn); if (!room) sync(); break; case A_ISO: isolate = !isolate; keep("isolate", isolate); break; case A_AMB: amb = !amb; keep("amb", amb); sync(); break; case A_COPY: copy = !copy; keep("copy", copy); break;
            case A_ANN: if (room) { h.toast("קודם עוצרים את ההאזנה לחדר"); break; } if (!ann) { ann = true; if (h.running()) { e.muted = false; started(); } else power(); } else { ann = false; if (h.running()) { e.open = false; if (closing) h.playBoard(Sounds.NAMES.length + chime * 2 + 1); } } break;
            case A_SND: if (o instanceof Host.Snd) h.playSound(((Host.Snd) o).pcm); else h.playBoard((Integer) o); break; case A_STOPSND: h.playSound(null); break; case A_ADDSND: h.addSound(); break; case A_DELSND: sheet = 4; sheetArg = o; break;
            case A_PLAY: h.playRec((Host.Rec) o); break; case A_REC_MENU: sheet = 3; sheetArg = o; break; case A_SHARE: sheet = 0; h.shareRec((Host.Rec) o); break; case A_SAVE: sheet = 0; h.saveRec((Host.Rec) o); break; case A_TOSND: sheet = 0; h.recToSound((Host.Rec) o); break; case A_DEL: sheet = 4; break;
            case A_YESDEL: sheet = 0; if (o instanceof Host.Rec) h.deleteRec((Host.Rec) o); else if (o instanceof Host.Snd) h.deleteSound((Host.Snd) o); else { mine.remove(o); fav.remove(((Spec) o).key); if (mine.isEmpty()) cat = 0; lists(); } break;
            case A_PTT: ptt = !ptt; keep("ptt", ptt); holding = false; sync(); break; case A_BIG: big = !big; keep("big", big); break; case A_DEN: denoise = !denoise; keep("denoise", denoise); sync(); break; case A_HOWL: howl = !howl; keep("howl", howl); sync(); break; case A_GUARD: guard = !guard; keep("guard", guard); sync(); break; case A_BG: bg = !bg; keep("bg", bg); break; case A_TIPS: tips = !tips; keep("tips", tips); tipDone = false; break;
            case A_THEME: theme = (Integer) o; h.put("theme", "" + theme); h.themed(); break; case A_MICS: sheet = 2; break; case A_SETMIC: sheet = 0; h.setMic((String) o); break; case A_ABOUT: go(ABOUT); break; case A_CLOSE: sheet = 0; break; case A_TIPGO: sheet = 0; tipDone = true; h.start(); break;
            case A_ROOM: go(ROOM); break;
            case A_ROOMGO: if (room) { roomOff(); break; } if (h.outKind() == 0) { h.toast("קודם מחברים אוזניות"); break; } room = true; tempRun = false; h.roomMode(true); if (h.running()) sync(); else h.start(); break;
        }
    }
}
