package ez.mikrofon;
import android.content.Context;
import android.media.*;
import android.net.Uri;
import java.io.*;
import java.nio.*;
/** Reading and writing sound files. */
final class Clips {
    /** Records without ever holding up the live thread. */
    static final class Writer extends Thread implements Runner.Tap {
        final short[] ring = new short[1 << 18]; volatile long w = 0; long r = 0; volatile boolean go = true, full = false; final File tmp, dir; final int sr; final Runnable done; final ez.mikrofon.core.Clean clean; File result; final boolean room;
        Writer(File dir, int sr, boolean room, boolean isolate, Runnable done) { super("mic-record"); this.dir = dir; this.sr = sr; this.done = done; this.room = room; clean = isolate ? new ez.mikrofon.core.Clean(sr) : null; tmp = new File(dir, "tmp_" + System.currentTimeMillis() + "_" + sr + (room ? "_h" : "_m") + ".raw"); }
        public void audio(short[] d, int n) { long p = w; for (int i = 0; i < n; i++) ring[(int) (p++ & (ring.length - 1))] = d[i]; w = p; }
        int secs() { return (int) (w / sr); }
        @Override public void run() {
            try {
                OutputStream o = new BufferedOutputStream(new FileOutputStream(tmp), 1 << 16); byte[] b = new byte[8192]; short[] q = new short[4096]; int check = 0;
                try { while (go || r < w) { int n = (int) Math.min(4096, w - r); if (n == 0) { Thread.sleep(40); continue; } for (int i = 0; i < n; i++) q[i] = ring[(int) (r++ & (ring.length - 1))]; if (clean != null) clean.run(q, n); for (int i = 0; i < n; i++) { b[2 * i] = (byte) q[i]; b[2 * i + 1] = (byte) (q[i] >> 8); } o.write(b, 0, n * 2); if (++check % 500 == 0 && dir.getUsableSpace() < 80000000L + tmp.length() / 4) { full = true; break; } } } finally { o.close(); }
            } catch (Throwable x) { full = true; }
            result = finish(tmp); done.run();
        }
    }
    /** turns the temporary file into a normal recording; also used after a sudden shutdown */
    static File finish(File tmp) {
        try {
            String[] a = tmp.getName().split("[_.]"); int sr = Integer.parseInt(a[2]); long total = tmp.length() / 2; if (total < sr / 2) { tmp.delete(); return null; } String base = "rec_" + a[1] + "_" + total / sr + (a[3].equals("h") ? "_h" : ""); File m = new File(tmp.getParentFile(), base + ".part"), to = new File(tmp.getParentFile(), base + ".m4a");
            try { aac(tmp, m, sr); if (!m.renameTo(to)) throw new IOException(); } catch (Throwable x) { m.delete(); to = new File(tmp.getParentFile(), base + ".wav"); wav(tmp, to, sr); } tmp.delete(); return to;
        } catch (Throwable x) { return null; }
    }
    static void wav(File raw, File to, int sr) throws IOException {
        long n = raw.length(); ByteBuffer h = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN); h.put("RIFF".getBytes("US-ASCII")).putInt((int) (36 + n)).put("WAVEfmt ".getBytes("US-ASCII")).putInt(16).putShort((short) 1).putShort((short) 1).putInt(sr).putInt(sr * 2).putShort((short) 2).putShort((short) 16).put("data".getBytes("US-ASCII")).putInt((int) n);
        OutputStream o = new FileOutputStream(to); try { o.write(h.array()); copy(new FileInputStream(raw), o); } finally { o.close(); }
    }
    static void copy(InputStream i, OutputStream o) throws IOException { try { byte[] b = new byte[16384]; int n; while ((n = i.read(b)) > 0) o.write(b, 0, n); } finally { i.close(); } }
    static void aac(File raw, File to, int sr) throws Exception {
        MediaFormat f = MediaFormat.createAudioFormat("audio/mp4a-latm", sr, 1); f.setInteger(MediaFormat.KEY_AAC_PROFILE, MediaCodecInfo.CodecProfileLevel.AACObjectLC); f.setInteger(MediaFormat.KEY_BIT_RATE, 128000); f.setInteger(MediaFormat.KEY_MAX_INPUT_SIZE, 16384);
        MediaCodec c = MediaCodec.createEncoderByType("audio/mp4a-latm"); MediaMuxer m = null; InputStream in = new BufferedInputStream(new FileInputStream(raw)); boolean on = false;
        try {
            c.configure(f, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE); c.start(); m = new MediaMuxer(to.getPath(), MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4); MediaCodec.BufferInfo bi = new MediaCodec.BufferInfo(); byte[] b = new byte[4096]; long fr = 0; boolean eof = false; int track = -1, idle = 0;
            while (true) {
                if (!eof) { int i = c.dequeueInputBuffer(5000); if (i >= 0) { ByteBuffer q = c.getInputBuffer(i); q.clear(); int want = Math.min(b.length, q.remaining()) & ~1, n = 0; while (n < want) { int k = in.read(b, n, want - n); if (k <= 0) break; n += k; } n &= ~1; q.put(b, 0, n); long us = fr * 1000000L / sr; fr += n / 2; eof = n < want; c.queueInputBuffer(i, 0, n, us, eof ? MediaCodec.BUFFER_FLAG_END_OF_STREAM : 0); } }
                int o = c.dequeueOutputBuffer(bi, 5000); if (o == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) { track = m.addTrack(c.getOutputFormat()); m.start(); on = true; }
                else if (o >= 0) { idle = 0; ByteBuffer q = c.getOutputBuffer(o); if ((bi.flags & MediaCodec.BUFFER_FLAG_CODEC_CONFIG) == 0 && bi.size > 0 && on) { q.position(bi.offset); q.limit(bi.offset + bi.size); m.writeSampleData(track, q, bi); } c.releaseOutputBuffer(o, false); if ((bi.flags & MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) break; }
                else if (eof && ++idle > 1000) throw new IOException("encoder stuck");
            }
            m.stop();
        } finally { in.close(); try { c.stop(); } catch (Exception x) { } c.release(); if (m != null) try { m.release(); } catch (Exception x) { } }
    }
    static final int MAX = 48000 * 180;
    /** any audio file -> 48 kHz mono, up to three minutes */
    static short[] decode(Context ctx, Uri u, String path) throws Exception {
        MediaExtractor ex = new MediaExtractor(); MediaCodec c = null; short[] out = new short[48000 * 10]; int n = 0;
        try {
            if (path != null) ex.setDataSource(path); else ex.setDataSource(ctx, u, null); MediaFormat f = null; for (int i = 0; i < ex.getTrackCount(); i++) { MediaFormat q = ex.getTrackFormat(i); if (q.getString(MediaFormat.KEY_MIME).startsWith("audio/")) { ex.selectTrack(i); f = q; break; } } if (f == null) throw new IOException("no audio");
            c = MediaCodec.createDecoderByType(f.getString(MediaFormat.KEY_MIME)); c.configure(f, null, null, 0); c.start(); int sr = f.getInteger(MediaFormat.KEY_SAMPLE_RATE), ch = f.getInteger(MediaFormat.KEY_CHANNEL_COUNT); boolean eof = false; MediaCodec.BufferInfo bi = new MediaCodec.BufferInfo(); double pos = 0; float prev = 0; int idle = 0;
            while (n < MAX) {
                if (!eof) { int i = c.dequeueInputBuffer(5000); if (i >= 0) { int k = ex.readSampleData(c.getInputBuffer(i), 0); if (k < 0) { eof = true; c.queueInputBuffer(i, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM); } else { c.queueInputBuffer(i, 0, k, ex.getSampleTime(), 0); ex.advance(); } } }
                int o = c.dequeueOutputBuffer(bi, 5000); if (o == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) { MediaFormat q = c.getOutputFormat(); sr = q.getInteger(MediaFormat.KEY_SAMPLE_RATE); ch = q.getInteger(MediaFormat.KEY_CHANNEL_COUNT); }
                else if (o >= 0) { idle = 0; ByteBuffer q = c.getOutputBuffer(o); q.position(bi.offset); q.limit(bi.offset + bi.size); ShortBuffer s = q.order(ByteOrder.nativeOrder()).asShortBuffer(); int fr = s.remaining() / ch; double step = sr / 48000.0;
                    for (int i = 0; i < fr; i++) { float v = 0; for (int k = 0; k < ch; k++) v += s.get(); v /= ch; while (pos < 1 && n < MAX) { if (n == out.length) out = java.util.Arrays.copyOf(out, Math.min(MAX, n * 2)); out[n++] = (short) (prev + (v - prev) * pos); pos += step; } pos -= 1; prev = v; }
                    c.releaseOutputBuffer(o, false); if ((bi.flags & MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) break; }
                else if (eof && ++idle > 1000) break;
            }
        } finally { if (c != null) { try { c.stop(); } catch (Exception x) { } c.release(); } ex.release(); }
        if (n < 100) throw new IOException("empty"); out = java.util.Arrays.copyOf(out, n); int pk = 1; for (short s : out) pk = Math.max(pk, Math.abs((int) s)); float g = Math.min(4, 29000f / pk); if (g > 1.1f) for (int i = 0; i < n; i++) out[i] = (short) (out[i] * g); return out;
    }
    static void raw(File f, short[] d) throws IOException { ByteBuffer b = ByteBuffer.allocate(d.length * 2).order(ByteOrder.LITTLE_ENDIAN); b.asShortBuffer().put(d); OutputStream o = new FileOutputStream(f); try { o.write(b.array()); } finally { o.close(); } }
    static short[] raw(File f) throws IOException { byte[] b = new byte[(int) f.length()]; DataInputStream i = new DataInputStream(new FileInputStream(f)); try { i.readFully(b); } finally { i.close(); } short[] s = new short[b.length / 2]; ByteBuffer.wrap(b).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer().get(s); return s; }
}
