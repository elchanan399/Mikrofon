package ez.mikrofon;
import android.content.Context;
import android.media.*;
import android.os.*;
import ez.mikrofon.core.Engine;
/** The live loop: microphone -> engine -> speaker, on its own high-priority thread. */
final class Runner extends Thread {
    interface Tap { void audio(short[] d, int n); }
    final Engine e; final AudioDeviceInfo mic, spk; static boolean safe = false; static final java.util.Map<Integer, Integer> learned = new java.util.HashMap<Integer, Integer>(); final int burst; final int sr, block; final Runnable failed; volatile boolean go = true, hold = false; volatile Tap tap; volatile boolean rawTap = false; volatile int delay = 0;
    Runner(Engine e, AudioDeviceInfo mic, AudioDeviceInfo spk, int burst, Runnable failed) { super("mic-live"); this.e = e; this.mic = mic; this.spk = spk; this.burst = burst; sr = (int) e.sr; block = Math.max(128, Math.min(480, burst)); this.failed = failed; }
    static int rate(Context c) { try { int r = Integer.parseInt(am(c).getProperty(AudioManager.PROPERTY_OUTPUT_SAMPLE_RATE)); return r == 44100 ? 44100 : 48000; } catch (Exception x) { return 48000; } }
    static int burst(Context c) { try { return Integer.parseInt(am(c).getProperty(AudioManager.PROPERTY_OUTPUT_FRAMES_PER_BUFFER)); } catch (Exception x) { return 256; } }
    static AudioManager am(Context c) { return (AudioManager) c.getSystemService(Context.AUDIO_SERVICE); }
    static int call(Object o, String m, int def, int... a) { try { return ((Number) (a.length == 0 ? o.getClass().getMethod(m).invoke(o) : o.getClass().getMethod(m, int.class).invoke(o, a[0]))).intValue(); } catch (Throwable x) { return def; } }

    AudioRecord openMic() {
        int[] src = {MediaRecorder.AudioSource.VOICE_RECOGNITION, MediaRecorder.AudioSource.MIC}; int min = AudioRecord.getMinBufferSize(sr, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT); if (min <= 0) min = sr / 5;
        for (int s : src) { AudioRecord r = null; try { r = new AudioRecord(s, sr, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT, Math.max(min, block * 8)); if (r.getState() == AudioRecord.STATE_INITIALIZED) { if (mic != null) r.setPreferredDevice(mic); r.startRecording(); if (r.getRecordingState() == AudioRecord.RECORDSTATE_RECORDING) return r; } } catch (Exception x) { } if (r != null) r.release(); }
        return null;
    }
    AudioTrack openOut(int bytes) {
        AudioAttributes at = new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build(); AudioFormat f = new AudioFormat.Builder().setSampleRate(sr).setEncoding(AudioFormat.ENCODING_PCM_16BIT).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build();
        for (int k = safe ? 1 : 0; k < 2; k++) { try { AudioTrack.Builder b = new AudioTrack.Builder().setAudioAttributes(at).setAudioFormat(f).setBufferSizeInBytes(bytes).setTransferMode(AudioTrack.MODE_STREAM); if (k == 0) try { AudioTrack.Builder.class.getMethod("setPerformanceMode", int.class).invoke(b, 1); } catch (Throwable x) { } AudioTrack t = b.build(); if (t.getState() == AudioTrack.STATE_INITIALIZED) return t; t.release(); } catch (Exception x) { } }
        return null;
    }
    @Override public void run() {
        android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_URGENT_AUDIO); AudioRecord in = null; AudioTrack out = null; boolean bad = false;
        try {
            int min = AudioTrack.getMinBufferSize(sr, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT); if (min <= 0) min = sr / 5; in = openMic(); out = openOut(Math.max(min, block * 8) * 2);
            if (in == null || out == null) { bad = true; return; }
            int cap = Math.max(min / 2, block * 3), key = spk == null ? 1 : 0, size = Math.max(block * 2, Math.min(sr / 25, burst * 3)); synchronized (learned) { Integer q = learned.get(key); if (q != null) size = q; } size = Math.max(size, call(out, "setBufferSizeInFrames", cap, size)); int start = Math.min(size, sr / 10); short[] x = new short[block], y = new short[block]; long wrote = 0; boolean checked = false; if (spk != null) out.setPreferredDevice(spk); out.play();
            for (int i = 0; i < start / block; i++) { int w = out.write(y, 0, block); if (w > 0) wrote += w; }
            int quick = 0, und = call(out, "getUnderrunCount", 0), errs = 0, tick = 0, fast = 0; short last = 0; AudioTimestamp ts = new AudioTimestamp(); long limit = (long) (block * 1e9 / sr / 12);
            while (go) {
                long t0 = System.nanoTime(); int n = in.read(x, 0, block); if (n <= 0) { if (++errs > 20) { bad = true; break; } SystemClock.sleep(5); continue; } errs = 0;
                // sound is waiting in line: throw the oldest part away so that the delay never grows
                if (System.nanoTime() - t0 < limit) quick++; else quick = 0;
                if (quick > 60) { quick = 0; int guard = 0; while (guard++ < 40) { int m = in.read(x, 0, block, AudioRecord.READ_NON_BLOCKING); if (m < block) { if (m > 0) n = m; break; } n = m; } for (int i = 0; i < n && i < 64; i++) x[i] = (short) (last + (x[i] - last) * i / 64); }
                last = x[n - 1]; if (hold) java.util.Arrays.fill(x, 0, n, (short) 0);
                e.process(x, y, n); Tap p = tap; if (p != null) p.audio(rawTap ? e.mon : y, n); int w = out.write(y, 0, n); if (w < 0) { if (w == -6 || w == AudioTrack.ERROR_INVALID_OPERATION) { bad = true; break; } } else wrote += w;
                if (!checked && wrote > sr * 3L) { checked = true; if (out.getPlaybackHeadPosition() == 0 && !safe) { safe = true; bad = true; break; } } // some phones stay silent in the fast mode: start again in the ordinary one
                if (++fast % 6 == 0) { int u = call(out, "getUnderrunCount", 0); if (u > und) { und = u; size = Math.min(size + Math.max(block, burst), sr / 8); call(out, "setBufferSizeInFrames", 0, size); synchronized (learned) { learned.put(key, size); } java.util.Arrays.fill(y, (short) 0); w = out.write(y, 0, block, AudioTrack.WRITE_NON_BLOCKING); if (w > 0) wrote += w; } }
                if (++tick * block > sr) { tick = 0; if (out.getTimestamp(ts) && ts.framePosition > 0) { double pl = ts.framePosition + (System.nanoTime() - ts.nanoTime) * 1e-9 * sr; double ms = (wrote - pl + 2 * block) * 1000 / sr + 10; delay = ms > 5 && ms < 900 ? (int) ms : 0; } }
            }
        } catch (Throwable t) { bad = true; } finally { try { if (in != null) { in.stop(); in.release(); } } catch (Exception x) { if (in != null) in.release(); } try { if (out != null) { out.pause(); out.flush(); out.release(); } } catch (Exception x) { } if (bad && go) failed.run(); }
    }
    void end() { go = false; if (Thread.currentThread() != this) try { join(600); } catch (InterruptedException x) { } }
}
