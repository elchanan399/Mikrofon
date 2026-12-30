package ez.mikrofon;
import android.app.Activity;
import android.content.*;
import android.content.pm.PackageManager;
import android.content.res.Configuration;
import android.database.Cursor;
import android.graphics.Canvas;
import android.graphics.drawable.ColorDrawable;
import android.media.AudioManager;
import android.net.Uri;
import android.os.*;
import android.provider.OpenableColumns;
import android.view.*;
import ez.mikrofon.core.App;
import java.io.*;
public final class MainActivity extends Activity {
    Phone p; Screen view;
    @Override protected void onCreate(Bundle b) { super.onCreate(b); setVolumeControlStream(AudioManager.STREAM_MUSIC); p = Phone.get(this); p.act = this; dark(getResources().getConfiguration()); view = new Screen(this, p.app); setContentView(view); bars(); }
    void dark(Configuration c) { p.app.systemDark = (c.uiMode & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES; }
    void bars() { int c = p.app.barColor(); boolean d = p.app.isDark(); Window w = getWindow(); w.setBackgroundDrawable(new ColorDrawable(c)); w.setStatusBarColor(c); int f = d ? 0 : View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR; if (Build.VERSION.SDK_INT >= 26) { w.setNavigationBarColor(c); if (!d) f |= 0x10; } w.getDecorView().setSystemUiVisibility(f); if (view != null) view.invalidate(); }
    @Override public void onConfigurationChanged(Configuration c) { super.onConfigurationChanged(c); dark(c); bars(); }
    @Override protected void onResume() { super.onResume(); p.act = this; view.invalidate(); }
    @Override protected void onStop() { super.onStop(); if (p.running() && !p.app.keepInBackground()) p.stop(); }
    @Override protected void onDestroy() { if (p.act == this) p.act = null; super.onDestroy(); }
    @SuppressWarnings("deprecation") @Override public void onBackPressed() { if (!p.app.back()) moveTaskToBack(true); }
    @Override public void onRequestPermissionsResult(int code, String[] n, int[] g) { if (code != Phone.ASK_MIC) return; if (p.has(android.Manifest.permission.RECORD_AUDIO)) p.start(); else { p.app.stopped(); p.toast("בלי הרשאת מיקרופון אי אפשר להשמיע את הקול. אפשר לאשר בהגדרות הטלפון"); } }
    @Override protected void onActivityResult(int code, int r, Intent d) {
        if (r != RESULT_OK || d == null || d.getData() == null) return; final Uri u = d.getData();
        if (code == Phone.PICK) { String n = null; try { Cursor c = getContentResolver().query(u, new String[]{OpenableColumns.DISPLAY_NAME}, null, null, null); if (c != null) { if (c.moveToFirst()) n = c.getString(0); c.close(); } } catch (Exception x) { } if (n == null) n = "צליל שלי"; int i = n.lastIndexOf('.'); if (i > 0) n = n.substring(0, i); p.load(u, null, n.replace('_', ' ')); }
        else if (code == Phone.SAVE && p.saving != null) { final File f = new File(p.recDir, p.saving.file); p.saving = null; new Thread() { public void run() { try { OutputStream o = getContentResolver().openOutputStream(u); try { Clips.copy(new FileInputStream(f), o); } finally { o.close(); } p.toast("נשמר"); } catch (Throwable x) { p.toast("השמירה לא הצליחה"); } } }.start(); }
    }
    static final class Screen extends View {
        final App a; final CanvasGfx g = new CanvasGfx(); final float d; Screen(Context c, App a) { super(c); this.a = a; d = c.getResources().getDisplayMetrics().density; }
        @Override protected void onDraw(Canvas c) { float w = getWidth() / d, h = getHeight() / d, m = Math.min(w, 560); g.c = c; c.save(); c.drawColor(a.barColor()); c.scale(d, d); c.translate((w - m) / 2, 0); a.draw(g, m, h, SystemClock.uptimeMillis()); c.restore(); }
        @Override public boolean onTouchEvent(MotionEvent e) {
            float o = (getWidth() / d - Math.min(getWidth() / d, 560)) / 2; int k = e.getActionMasked(), i = e.getActionIndex(); long t = e.getEventTime();
            if (k == MotionEvent.ACTION_DOWN || k == MotionEvent.ACTION_POINTER_DOWN) a.touch(0, e.getPointerId(i), e.getX(i) / d - o, e.getY(i) / d, t);
            else if (k == MotionEvent.ACTION_MOVE) for (int q = 0; q < e.getPointerCount(); q++) a.touch(1, e.getPointerId(q), e.getX(q) / d - o, e.getY(q) / d, t);
            else if (k == MotionEvent.ACTION_UP || k == MotionEvent.ACTION_POINTER_UP) { a.touch(2, e.getPointerId(i), e.getX(i) / d - o, e.getY(i) / d, t); if (k == MotionEvent.ACTION_UP) performClick(); }
            else if (k == MotionEvent.ACTION_CANCEL) for (int q = 0; q < e.getPointerCount(); q++) a.touch(3, e.getPointerId(q), 0, 0, t); return true;
        }
        @Override public boolean performClick() { return super.performClick(); }
    }
}
