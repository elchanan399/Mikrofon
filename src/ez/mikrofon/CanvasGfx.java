package ez.mikrofon;
import android.graphics.*;
import ez.mikrofon.core.*;
import java.util.*;
final class CanvasGfx implements Gfx {
    Canvas c; final Paint f = new Paint(Paint.ANTI_ALIAS_FLAG), s = new Paint(Paint.ANTI_ALIAS_FLAG), t = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG); final RectF r = new RectF(); final Typeface n = Typeface.create("sans-serif", Typeface.NORMAL), b = Typeface.create("sans-serif", Typeface.BOLD); final Map<String, Path> paths = new HashMap<String, Path>();
    CanvasGfx() { s.setStyle(Paint.Style.STROKE); s.setStrokeCap(Paint.Cap.ROUND); s.setStrokeJoin(Paint.Join.ROUND); }
    public void rect(float x, float y, float w, float h, float q, int k) { f.setColor(k); r.set(x, y, x + w, y + h); if (q <= 0) c.drawRect(r, f); else c.drawRoundRect(r, q, q, f); }
    public void frame(float x, float y, float w, float h, float q, float sw, int k) { s.setColor(k); s.setStrokeWidth(sw); r.set(x, y, x + w, y + h); c.drawRoundRect(r, q, q, s); }
    public void circle(float x, float y, float q, int k) { f.setColor(k); c.drawCircle(x, y, q, f); }
    public void ring(float x, float y, float q, float sw, int k) { s.setColor(k); s.setStrokeWidth(sw); c.drawCircle(x, y, q, s); }
    public void line(float a, float d, float e, float g, float sw, int k) { s.setColor(k); s.setStrokeWidth(sw); c.drawLine(a, d, e, g, s); }
    public void path(String d, float x, float y, float k, float sw, int col) {
        Path p = paths.get(d); if (p == null) { p = make(d); paths.put(d, p); } c.save(); c.translate(x, y); c.scale(k, k); if (sw > 0) { s.setColor(col); s.setStrokeWidth(sw / k); c.drawPath(p, s); } else { f.setColor(col); c.drawPath(p, f); } c.restore();
    }
    static Path make(String d) {
        Path p = new Path(); String[] t = PathP.tok(d); int i = 0; char m = 'M'; float[] v = new float[6];
        while (i < t.length) { char q = t[i].charAt(0); if (Character.isLetter(q)) { m = q; i++; } if (m == 'Z') { p.close(); continue; } int n = m == 'C' ? 6 : m == 'Q' ? 4 : 2; for (int j = 0; j < n; j++) v[j] = Float.parseFloat(t[i++]); if (m == 'M') { p.moveTo(v[0], v[1]); m = 'L'; } else if (m == 'L') p.lineTo(v[0], v[1]); else if (m == 'Q') p.quadTo(v[0], v[1], v[2], v[3]); else p.cubicTo(v[0], v[1], v[2], v[3], v[4], v[5]); }
        return p;
    }
    void font(float z, boolean bold) { t.setTextSize(z); t.setTypeface(bold ? b : n); }
    public void text(String x, float a, float y, float z, boolean bold, int k, int al) { font(z, bold); t.setColor(k); t.setTextAlign(al == 0 ? Paint.Align.CENTER : al == 1 ? Paint.Align.RIGHT : Paint.Align.LEFT); c.drawText(x, a, y, t); }
    public float width(String x, float z, boolean bold) { font(z, bold); return t.measureText(x); }
    public void push(float x, float y) { c.save(); c.translate(x, y); } public void clip(float x, float y, float w, float h) { c.clipRect(x, y, x + w, y + h); } public void pop() { c.restore(); }
}
