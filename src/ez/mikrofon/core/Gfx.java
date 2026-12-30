package ez.mikrofon.core;
/** Drawing surface; one implementation for the phone and one for testing. All sizes are in dp. */
public interface Gfx {
    void rect(float x, float y, float w, float h, float r, int c);
    void frame(float x, float y, float w, float h, float r, float sw, int c);
    void circle(float x, float y, float r, int c);
    void ring(float x, float y, float r, float sw, int c);
    void line(float x1, float y1, float x2, float y2, float sw, int c);
    /** SVG-like path with absolute M L C Q Z; sw 0 fills */
    void path(String d, float x, float y, float scale, float sw, int c);
    /** align: 0 centre, 1 right edge at x, -1 left edge at x; y is the baseline */
    void text(String s, float x, float y, float size, boolean bold, int c, int align);
    float width(String s, float size, boolean bold);
    void push(float dx, float dy); void clip(float x, float y, float w, float h); void pop();
}
