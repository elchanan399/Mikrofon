package ez.mikrofon;
import android.Manifest;
import android.app.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.media.*;
import android.net.Uri;
import android.os.*;
import android.provider.Settings;
import android.widget.*;
import ez.mikrofon.core.*;
import java.io.File;
import java.text.SimpleDateFormat;
import java.util.*;
/** Connects the screens to the phone. Lives as long as the process, so a rotation or a closed screen never cuts the sound. */
final class Phone extends AudioDeviceCallback implements Host {
    static Phone it; static Phone get(Context c) { if (it == null) it = new Phone(c.getApplicationContext()); return it; }
    static final int ASK_MIC = 1, PICK = 2, SAVE = 3, ASK_NOTE = 4; final Context c; final SharedPreferences p; final Handler ui = new Handler(Looper.getMainLooper()); final App app; MainActivity act; Engine engine; Runner run; Clips.Writer rec; final File recDir, sndDir;
    List<Rec> recs = new ArrayList<Rec>(); final List<Snd> snds = new ArrayList<Snd>(); MediaPlayer mp; String playing; Rec saving; boolean room = false, autoMuted = false, ready = false; int lastKind = 0, fails = 0; volatile int loose = 0; long lastFail = 0;
    Phone(Context c) {
        this.c = c; p = c.getSharedPreferences("mic", 0); recDir = new File(c.getFilesDir(), "rec"); sndDir = new File(c.getFilesDir(), "snd"); recDir.mkdirs(); sndDir.mkdirs(); app = new App(this); File[] old = recDir.listFiles(); if (old != null) { final List<File> lost = new ArrayList<File>(); for (File f : old) if (f.getName().endsWith(".part")) f.delete(); else if (f.getName().startsWith("tmp_")) { if (f.getName().split("_").length == 4) lost.add(f); else f.delete(); } if (!lost.isEmpty()) new Thread() { public void run() { for (File f : lost) Clips.finish(f); ui.post(new Runnable() { public void run() { listRecs(); redraw(); toast("הקלטה שנקטעה שוחזרה"); } }); } }.start(); } listRecs();
        am().registerAudioDeviceCallback(this, ui); lastKind = outKind(); ready = true;
        new Thread() { public void run() { android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_BACKGROUND); for (String s : p.getString("sounds", "").split("\n")) { int i = s.indexOf('|'); if (i < 1) continue; try { final Snd q = new Snd(); q.file = s.substring(0, i); q.name = s.substring(i + 1); q.pcm = Clips.raw(new File(sndDir, q.file)); ui.post(new Runnable() { public void run() { snds.add(q); redraw(); } }); } catch (Throwable x) { } } for (int i = 0; i < 2; i++) Sounds.chimeOf(Math.min(Sounds.CHIMES.length - 1, (int) app.chimeKind()), i == 1); for (int i = 0; i < Sounds.NAMES.length + Sounds.CHIMES.length * 2; i++) { Sounds.get(i); SystemClock.sleep(run != null ? 400 : 20); } } }.start();
    }
    AudioManager am() { return (AudioManager) c.getSystemService(Context.AUDIO_SERVICE); }
    public String get(String k, String d) { return p.getString(k, d); } public void put(String k, String v) { p.edit().putString(k, v).apply(); }
    public String version() { return "1.4"; } public Engine engine() { return engine; } public boolean running() { return run != null; } public int delayMs() { return run == null ? 0 : run.delay; }
    public void redraw() { if (act != null && act.view != null) act.view.postInvalidate(); } public void after(int ms) { if (act != null && act.view != null) act.view.postInvalidateDelayed(ms); } public void themed() { if (act != null) act.bars(); }
    public void toast(final String s) { ui.post(new Runnable() { public void run() { Toast.makeText(c, s, Toast.LENGTH_LONG).show(); } }); }

    // ----- outputs and microphones -----
    static int kind(AudioDeviceInfo d) { switch (d.getType()) { case 8: case 23: case 26: case 27: case 30: return 2; case 3: case 4: case 5: case 9: case 11: case 12: case 13: case 19: case 22: return 1; default: return 0; } }
    AudioDeviceInfo out() { AudioDeviceInfo b = null; for (AudioDeviceInfo d : am().getDevices(AudioManager.GET_DEVICES_OUTPUTS)) if (kind(d) > (b == null ? 0 : kind(b))) b = d; return b; }
    public int outKind() { AudioDeviceInfo d = out(); return d == null ? 0 : kind(d); }
    public String outName() { AudioDeviceInfo d = out(); if (d == null) return ""; String n = "" + d.getProductName(); return n.length() == 0 || n.equals(Build.MODEL) ? kind(d) == 2 ? "בלוטוס" : "רמקול או אוזניות" : n; }
    static final String OWN = "המיקרופון של הטלפון"; static String micName(AudioDeviceInfo d) { switch (d.getType()) { case 3: return "מיקרופון באוזניות"; case 11: case 22: return "מיקרופון USB: " + d.getProductName(); default: return null; } }
    public String[] mics() { Set<String> s = new LinkedHashSet<String>(); s.add(OWN); for (AudioDeviceInfo d : am().getDevices(AudioManager.GET_DEVICES_INPUTS)) { String n = micName(d); if (n != null) s.add(n); } return s.toArray(new String[0]); }
    public String mic() { String m = get("micdev", OWN); for (String s : mics()) if (s.equals(m)) return m; return OWN; } public void setMic(String n) { put("micdev", n); if (run != null) restart(); }
    AudioDeviceInfo micDev() { String m = mic(); for (AudioDeviceInfo d : am().getDevices(AudioManager.GET_DEVICES_INPUTS)) if (m.equals(OWN) ? d.getType() == AudioDeviceInfo.TYPE_BUILTIN_MIC : m.equals(micName(d))) return d; return null; }
    @Override public void onAudioDevicesAdded(AudioDeviceInfo[] a) { devices(); } @Override public void onAudioDevicesRemoved(AudioDeviceInfo[] a) { devices(); }
    void devices() {
        if (!ready) return; int k = outKind(); if (k != lastKind) {
            boolean lost = k == 0; lastKind = k; if (run != null) { if (lost && room) { stop(); toast("האוזניות התנתקו, ההאזנה נעצרה"); } else { toast(lost ? "הבוקסה התנתקה, ממשיכים מהרמקול של הטלפון" : "עוברים לבוקסה"); restart(); app.sync(); } } }
        redraw();
    }
    public void openBluetooth() { try { Intent i = new Intent(Settings.ACTION_BLUETOOTH_SETTINGS); i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK); c.startActivity(i); } catch (Exception x) { toast("פתח את הגדרות הבלוטוס בטלפון וחבר את הבוקסה"); } }

    // ----- live sound -----
    boolean has(String perm) { return c.checkSelfPermission(perm) == PackageManager.PERMISSION_GRANTED; }
    public void start() {
        if (run != null) return; if (!has(Manifest.permission.RECORD_AUDIO)) { if (act != null) { List<String> q = new ArrayList<String>(); q.add(Manifest.permission.RECORD_AUDIO); if (Build.VERSION.SDK_INT >= 33) q.add("android.permission.POST_NOTIFICATIONS"); act.requestPermissions(q.toArray(new String[0]), ASK_MIC); } return; }
        if (room && !notes()) { room = false; app.stopped(); if (Build.VERSION.SDK_INT >= 33 && act != null) act.requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"}, ASK_NOTE); toast("להאזנה לחדר צריך לאשר הודעות, כדי שיוצג שהמיקרופון פועל"); return; }
        int sr = Runner.rate(c); if (engine == null || engine.sr != sr) engine = new Engine(sr); engine.muted = false; autoMuted = false; if (mp != null) stopRec(); app.sync(); live(); Intent i = new Intent(c, MicService.class); try { if (Build.VERSION.SDK_INT >= 26) Context.class.getMethod("startForegroundService", Intent.class).invoke(c, i); else c.startService(i); } catch (Throwable x) { } app.started();
    }
    boolean notes() { try { return (Boolean) NotificationManager.class.getMethod("areNotificationsEnabled").invoke(c.getSystemService(Context.NOTIFICATION_SERVICE)); } catch (Throwable x) { return true; } }
    void live() {
        final Runner[] me = new Runner[1]; me[0] = new Runner(engine, micDev(), speaker(), Runner.burst(c), new Runnable() { public void run() { ui.post(new Runnable() { public void run() { if (run != me[0]) return; long t = SystemClock.elapsedRealtime(); fails = t - lastFail < 8000 ? fails + 1 : 0; lastFail = t; if (fails < 3) ui.postDelayed(new Runnable() { public void run() { if (run == me[0]) live(); } }, 300); else { fails = 0; stop(); toast("המיקרופון תפוס או לא זמין. סגור אפליקציות אחרות שמקליטות ונסה שוב"); } } }); } }); run = me[0]; run.rawTap = rec != null && rec.room; run.tap = rec; volBase = volDb(); engine.mediaRatio(1); speaker = "echo_" + outKind() + outName(); float[] q = {0, 0}; try { String[] a = get(speaker, "").split(","); q[0] = Float.parseFloat(a[0]) * engine.sr; q[1] = Float.parseFloat(a[1]) * (float) Math.pow(10, (volBase - Double.parseDouble(a[2])) / 20); } catch (Exception x) { q[0] = 0; } engine.newSpeaker((int) q[0], q[1]); run.start();
    }
    String speaker = ""; int saveTick = 0; double volBase = 0; AudioDeviceInfo speaker() { if (outKind() != 0) return null; for (AudioDeviceInfo d : am().getDevices(AudioManager.GET_DEVICES_OUTPUTS)) if (d.getType() == AudioDeviceInfo.TYPE_BUILTIN_SPEAKER) return d; return null; }
    public float mediaVolume() { return am().getStreamVolume(AudioManager.STREAM_MUSIC) / (float) Math.max(1, am().getStreamMaxVolume(AudioManager.STREAM_MUSIC)); }
    double volDb() { int v = am().getStreamVolume(AudioManager.STREAM_MUSIC); if (Build.VERSION.SDK_INT >= 28) try { AudioDeviceInfo d = out(); float q = (Float) AudioManager.class.getMethod("getStreamVolumeDb", int.class, int.class, int.class).invoke(am(), AudioManager.STREAM_MUSIC, v, d == null ? AudioDeviceInfo.TYPE_BUILTIN_SPEAKER : d.getType()); if (q > -100 && q <= 6) return q; } catch (Throwable x) { } return -50 * (1 - mediaVolume()); }
    void restart() { Runner r = run; if (r == null) return; r.end(); int sr = Runner.rate(c); if (engine.sr != sr) { if (rec != null) record(false); boolean m = engine.muted; engine = new Engine(sr); engine.muted = m; app.sync(); engine.muted = m; } live(); }
    public void stop() { if (rec != null) record(false); Runner r = run; run = null; if (r != null) r.end(); if (MicService.it != null) c.stopService(new Intent(c, MicService.class)); room = false; app.stopped(); }
    public void roomMode(boolean on) { if (rec != null) record(false); room = on; if (run != null && on) { if (!notes()) { stop(); toast("להאזנה לחדר צריך לאשר הודעות, כדי שיוצג שהמיקרופון פועל"); return; } } MicService.refresh(); }
    void tick() { Runner r = run; if (r == null) return; int m = am().getMode(); r.hold = m != AudioManager.MODE_NORMAL; if (engine != null) engine.mediaRatio((float) Math.pow(10, (volDb() - volBase) / 20)); if (engine != null && !room && ++saveTick % 15 == 0 && engine.echoDelay() > 0) put(speaker, engine.echoDelay() / engine.sr + "," + engine.echoAmp() + "," + volBase); }
    /** a clear beep from the phone itself, so everyone in the room knows; without it the room mode stops */
    void beep() {
        new Thread() { public void run() { boolean ok = false; AudioTrack t = null; try { int n = 48000 * 4 / 10; short[] d = new short[n]; for (int i = 0; i < n; i++) { double u = i / 48000.0; d[i] = (short) (9000 * (Math.sin(2 * Math.PI * 784 * u) + .3 * Math.sin(2 * Math.PI * 1568 * u)) * Math.min(1, u * 80) * Math.exp(-u * 9) * Math.min(1, (.4 - u) * 30)); }
            t = new AudioTrack(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build(), new AudioFormat.Builder().setSampleRate(48000).setEncoding(AudioFormat.ENCODING_PCM_16BIT).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build(), n * 2, AudioTrack.MODE_STATIC, AudioManager.AUDIO_SESSION_ID_GENERATE); t.write(d, 0, n); for (AudioDeviceInfo q : am().getDevices(AudioManager.GET_DEVICES_OUTPUTS)) if (q.getType() == AudioDeviceInfo.TYPE_BUILTIN_SPEAKER) ok = t.setPreferredDevice(q); Engine en = engine; if (en != null) { en.hush(1100); Thread.sleep(40); } t.play(); Thread.sleep(600); } catch (Throwable x) { ok = false; } finally { if (t != null) t.release(); }
            if (!ok) ui.post(new Runnable() { public void run() { if (room) { stop(); toast("הטלפון לא הצליח לצפצף, ולכן ההאזנה לחדר נעצרה"); } } }); } }.start();
    }

    // ----- recordings -----
    public boolean recording() { return rec != null; } public int recSecs() { return rec == null ? 0 : rec.secs(); }
    public void record(boolean on) {
        if (on) { if (run == null || rec != null) return; if (Build.VERSION.SDK_INT < 29 && app.copyOut() && act != null && !has(Manifest.permission.WRITE_EXTERNAL_STORAGE)) act.requestPermissions(new String[]{Manifest.permission.WRITE_EXTERNAL_STORAGE}, ASK_NOTE);
            final boolean rm = room, copy = app.copyOut(); final Clips.Writer[] me = new Clips.Writer[1]; me[0] = new Clips.Writer(recDir, (int) engine.sr, rm, app.isolate() && (rm || app.plainVoice()), new Runnable() { public void run() { final File f = me[0].result; final boolean out = f != null && copy && export(f); ui.post(new Runnable() { public void run() { if (rec == me[0]) { rec = null; if (run != null) run.tap = null; toast("אין מספיק מקום בטלפון, ההקלטה נעצרה ונשמרה"); } else if (f != null) toast(out ? "ההקלטה נשמרה, גם בתיקיית המוזיקה" : "ההקלטה נשמרה בלשונית הצלילים"); listRecs(); redraw(); MicService.refresh(); } }); } }); rec = me[0]; rec.start(); run.rawTap = rm; run.tap = rec; MicService.refresh(); }
        else if (rec != null) { if (run != null) run.tap = null; rec.go = false; rec = null; toast("שומר את ההקלטה"); MicService.refresh(); }
    }
    /** puts a copy where the phone's music player can find it */
    boolean export(File f) {
        String n = (f.getName().contains("_h.") ? "Room " : "Mikrofon ") + new SimpleDateFormat("yyyy-MM-dd HH.mm.ss", Locale.US).format(new Date(Long.parseLong(f.getName().split("_")[1]))) + f.getName().substring(f.getName().lastIndexOf('.'));
        try {
            if (Build.VERSION.SDK_INT >= 29) { ContentResolver q = c.getContentResolver(); ContentValues v = new ContentValues(); v.put("_display_name", n); v.put("mime_type", Files.mime(f.getName())); v.put("relative_path", "Music/Mikrofon"); v.put("is_pending", 1); Uri u = q.insert(android.provider.MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, v); if (u == null) return false; try { java.io.OutputStream o = q.openOutputStream(u); try { Clips.copy(new java.io.FileInputStream(f), o); } finally { o.close(); } v.clear(); v.put("is_pending", 0); q.update(u, v, null, null); return true; } catch (Exception x) { q.delete(u, null, null); return false; } }
            if (!has(Manifest.permission.WRITE_EXTERNAL_STORAGE)) return false; File d = new File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MUSIC), "Mikrofon"); d.mkdirs(); File t = new File(d, n); java.io.OutputStream o = new java.io.FileOutputStream(t); try { Clips.copy(new java.io.FileInputStream(f), o); } finally { o.close(); } MediaScannerConnection.scanFile(c, new String[]{t.getPath()}, null, null); return true;
        } catch (Throwable x) { return false; }
    }
    void listRecs() { List<Rec> l = new ArrayList<Rec>(); File[] fs = recDir.listFiles(); if (fs != null) for (File f : fs) { String[] a = f.getName().split("[_.]"); if (a.length < 4 || !a[0].equals("rec")) continue; try { Rec r = new Rec(); r.file = f.getName(); r.when = Long.parseLong(a[1]); r.secs = Integer.parseInt(a[2]); r.name = (a[3].equals("h") ? "החדר " : "הקלטה ") + new SimpleDateFormat("d.M HH:mm", Locale.US).format(new Date(r.when)); l.add(r); } catch (Exception x) { } } Collections.sort(l, new Comparator<Rec>() { public int compare(Rec a, Rec b) { return a.when < b.when ? 1 : a.when > b.when ? -1 : 0; } }); recs = l; }
    public List<Rec> recs() { return recs; } public String playing() { return playing; }
    void stopRec() { if (mp != null) { try { mp.release(); } catch (Exception x) { } mp = null; } playing = null; redraw(); }
    public void playRec(Rec r) { boolean same = r.file.equals(playing); stopRec(); if (same) return; if (run != null) stop(); try { mp = new MediaPlayer(); mp.setDataSource(new File(recDir, r.file).getPath()); mp.setOnCompletionListener(new MediaPlayer.OnCompletionListener() { public void onCompletion(MediaPlayer m) { stopRec(); } }); mp.prepare(); mp.start(); playing = r.file; } catch (Exception x) { stopRec(); toast("לא הצלחתי להשמיע את ההקלטה"); } }
    public void shareRec(Rec r) { if (act == null) return; try { Uri u = Files.uri(r.file); Intent i = new Intent(Intent.ACTION_SEND); i.setType(Files.mime(r.file)); i.putExtra(Intent.EXTRA_STREAM, u); i.setClipData(ClipData.newRawUri("", u)); i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION); act.startActivity(Intent.createChooser(i, "שיתוף ההקלטה")); } catch (Exception x) { toast("לא נמצאה אפליקציה לשיתוף"); } }
    public void saveRec(Rec r) { if (act == null) return; saving = r; try { Intent i = new Intent(Intent.ACTION_CREATE_DOCUMENT); i.addCategory(Intent.CATEGORY_OPENABLE); i.setType(Files.mime(r.file)); i.putExtra(Intent.EXTRA_TITLE, r.name.replace(':', '.') + r.file.substring(r.file.lastIndexOf('.'))); act.startActivityForResult(i, SAVE); } catch (Exception x) { toast("הטלפון לא מאפשר שמירה מכאן. נסה שיתוף"); } }
    public void deleteRec(Rec r) { if (r.file.equals(playing)) stopRec(); new File(recDir, r.file).delete(); listRecs(); }
    public void recToSound(Rec r) { load(null, new File(recDir, r.file).getPath(), r.name); }

    // ----- sound buttons -----
    public List<Snd> sounds() { return snds; }
    public void addSound() { if (act == null) return; try { Intent i = new Intent(Intent.ACTION_GET_CONTENT); i.addCategory(Intent.CATEGORY_OPENABLE); i.setType("audio/*"); act.startActivityForResult(Intent.createChooser(i, "בחירת קובץ שמע"), PICK); } catch (Exception x) { toast("לא נמצאה אפליקציה לבחירת קבצים"); } }
    void keepSounds() { StringBuilder b = new StringBuilder(); for (Snd s : snds) b.append(s.file).append('|').append(s.name).append('\n'); put("sounds", b.toString()); }
    void load(final Uri u, final String path, final String name) {
        toast("טוען את הקובץ"); new Thread() { public void run() { try { final Snd s = new Snd(); s.pcm = Clips.decode(c, u, path); s.name = name.replace('|', ' ').replace('\n', ' '); s.file = System.currentTimeMillis() + ".raw"; Clips.raw(new File(sndDir, s.file), s.pcm); final boolean cut = s.pcm.length >= Clips.MAX; ui.post(new Runnable() { public void run() { snds.add(s); keepSounds(); toast(cut ? "נוסף כפתור עם שלוש הדקות הראשונות" : "הכפתור נוסף"); redraw(); } }); } catch (Throwable x) { toast("לא הצלחתי לקרוא את הקובץ"); } } }.start();
    }
    public void deleteSound(Snd s) { snds.remove(s); new File(sndDir, s.file).delete(); keepSounds(); }
    public void playBoard(final int i) { if (Sounds.ready(i)) playSound(Sounds.get(i)); else { toast("מכין את הצליל"); new Thread() { public void run() { final short[] d = Sounds.get(i); ui.post(new Runnable() { public void run() { playSound(d); } }); } }.start(); } }
    public void playSound(final short[] d) {
        final int me = ++loose; if (run != null) { if (d == null) engine.stopSounds(); else engine.play(d); return; } if (d == null) return;
        new Thread() { public void run() { android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_AUDIO); AudioTrack t = null; try { int m = Math.max(38400, AudioTrack.getMinBufferSize(48000, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT)); t = new AudioTrack(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).build(), new AudioFormat.Builder().setSampleRate(48000).setEncoding(AudioFormat.ENCODING_PCM_16BIT).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build(), m, AudioTrack.MODE_STREAM, AudioManager.AUDIO_SESSION_ID_GENERATE); t.setVolume(Float.parseFloat(Phone.this.get("soundVol", "0.8"))); t.play(); int i = 0; while (i < d.length && me == loose) { int w = t.write(d, i, Math.min(2400, d.length - i)); if (w <= 0) break; i += w; } if (me == loose) { short[] z = new short[m]; t.write(z, 0, z.length); t.stop(); Thread.sleep(250); } } catch (Throwable x) { } finally { if (t != null) t.release(); } } }.start();
    }
    public void ask(final int code, String title, String text) {
        if (act == null) return; final EditText e = new EditText(act); e.setSingleLine(true); e.setText(text); e.setHint("למשל: הקול של אלחנן"); int d = (int) (act.getResources().getDisplayMetrics().density * 20); FrameLayout f = new FrameLayout(act); f.setPadding(d, d / 2, d, 0); f.addView(e);
        new AlertDialog.Builder(act).setTitle(title).setView(f).setPositiveButton("שמירה", new DialogInterface.OnClickListener() { public void onClick(DialogInterface q, int w) { app.answered(code, e.getText().toString()); } }).setNegativeButton("ביטול", null).show();
    }
}
