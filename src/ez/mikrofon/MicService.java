package ez.mikrofon;
import android.app.*;
import android.content.*;
import android.os.*;
/** Keeps the microphone working with the screen off, always with a visible notification. */
public final class MicService extends Service implements Runnable {
    static MicService it; PowerManager.WakeLock wl; final Handler h = new Handler(Looper.getMainLooper()); long nextBeep = 0; boolean wasMuted, wasRoom;
    @Override public IBinder onBind(Intent i) { return null; }
    @Override public int onStartCommand(Intent i, int f, int id) {
        Phone p = Phone.get(this); String a = i == null ? null : i.getAction(); it = this; try { startForeground(1, note()); } catch (Throwable x) { p.toast("הטלפון לא מאפשר עבודה ברקע, השאר את האפליקציה פתוחה"); }
        if ("stop".equals(a)) { p.stop(); stopSelf(); return START_NOT_STICKY; } if ("mute".equals(a) && p.engine != null) { p.engine.muted = !p.engine.muted; p.autoMuted = false; p.redraw(); refresh(); return START_NOT_STICKY; }
        if (!p.running()) { stopSelf(); return START_NOT_STICKY; }
        if (wl == null) { wl = ((PowerManager) getSystemService(POWER_SERVICE)).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "mikrofon:live"); wl.setReferenceCounted(false); wl.acquire(); } h.removeCallbacks(this); h.post(this); return START_NOT_STICKY;
    }
    @Override public void run() { Phone p = Phone.get(this); if (!p.running()) { stopSelf(); return; } p.tick(); if (p.engine != null && (p.engine.muted != wasMuted || p.room != wasRoom)) refresh(); h.postDelayed(this, 1000); }
    static void refresh() { MicService s = it; if (s != null) try { ((NotificationManager) s.getSystemService(NOTIFICATION_SERVICE)).notify(1, s.note()); if (Phone.it != null && Phone.it.room && !s.wasRoom2) { s.h.removeCallbacks(s); s.h.post(s); } s.wasRoom2 = Phone.it != null && Phone.it.room; } catch (Throwable x) { } } boolean wasRoom2;
    PendingIntent act(String a) { return PendingIntent.getService(this, a.hashCode(), new Intent(this, MicService.class).setAction(a), PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE); }
    @SuppressWarnings("deprecation") Notification note() {
        Phone p = Phone.get(this); boolean mu = p.engine != null && p.engine.muted; wasMuted = mu; wasRoom = p.room; Notification.Builder b = null;
        if (Build.VERSION.SDK_INT >= 26) try { Class<?> k = Class.forName("android.app.NotificationChannel"); Object ch = k.getConstructor(String.class, CharSequence.class, int.class).newInstance("live", "המיקרופון פועל", 2); k.getMethod("setLockscreenVisibility", int.class).invoke(ch, 1); NotificationManager.class.getMethod("createNotificationChannel", k).invoke(getSystemService(NOTIFICATION_SERVICE), ch); b = Notification.Builder.class.getConstructor(Context.class, String.class).newInstance(this, "live"); } catch (Throwable x) { }
        if (b == null) b = new Notification.Builder(this); Intent o = new Intent(this, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP | Intent.FLAG_ACTIVITY_NEW_TASK);
        b.setSmallIcon(R.drawable.note).setContentTitle(p.room ? p.rec != null ? "האזנה לחדר: המיקרופון פועל ומקליט" : "האזנה לחדר: המיקרופון פועל" : mu ? "המיקרופון מושתק" : "המיקרופון פועל").setContentText(p.room ? p.rec != null ? "הקול בחדר נשמע באוזניות ונשמר בטלפון" : "הקול בחדר נשמע באוזניות" : "הקול שלך יוצא ברמקול").setColor(0xFF1F4E8C).setOngoing(true).setShowWhen(false).setVisibility(Notification.VISIBILITY_PUBLIC).setContentIntent(PendingIntent.getActivity(this, 0, o, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE)); b.addAction(new Notification.Action.Builder(null, "עצירה", act("stop")).build()); if (!p.room) b.addAction(new Notification.Action.Builder(null, mu ? "ביטול השתקה" : "השתקה", act("mute")).build());
        if (Build.VERSION.SDK_INT >= 31) try { Notification.Builder.class.getMethod("setForegroundServiceBehavior", int.class).invoke(b, 1); } catch (Throwable x) { } return b.build();
    }
    @Override public void onDestroy() { h.removeCallbacks(this); if (wl != null && wl.isHeld()) wl.release(); wl = null; if (it == this) it = null; super.onDestroy(); }
}
