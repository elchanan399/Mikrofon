package ez.mikrofon.core;
/** Draws the little character of each voice from a few simple shapes. */
final class Face {
    static final int[] COL = {0xFF4F86C6, 0xFF2F5D9B, 0xFF3C7D8C, 0xFF5A6FA8, 0xFFC4574A, 0xFF9A7B5B, 0xFFD98A4B, 0xFF52617A, 0xFFE3A72F, 0xFFD9779A, 0xFF9A6BC0, 0xFF4FA9C9, 0xFFC98A3A, 0xFF7A83B8, 0xFF5E9E63};
    static void draw(Gfx g, V v, float cx, float cy, float r) {
        int c = COL[v.fc], d = App.mixc(c, 0xFF0B1626, .35f), l = App.mixc(c, 0xFFFFFFFF, .72f), w = 0xFFFFFFFF, k = 0xFF14243A, hc = 0xFF45597A; float u = r / 24;
        g.push(cx, cy);
        switch (v.fx) { // behind the head
            case 4: g.circle(-15 * u, -14 * u, 8 * u, d); g.circle(15 * u, -14 * u, 8 * u, d); g.circle(-15 * u, -14 * u, 4 * u, l); g.circle(15 * u, -14 * u, 4 * u, l); break;
            case 6: g.path("M-15 -10 Q-20 -22 -12 -25 Q-12 -17 -6 -15 Z M15 -10 Q20 -22 12 -25 Q12 -17 6 -15 Z", 0, 0, u, 0, d); break;
            case 9: g.path("M-24 -8 Q-28 0 -24 8 M24 -8 Q28 0 24 8", 0, 0, u, 2.4f * u, l); break;
            case 10: g.ring(0, 0, 25.5f * u, 1.6f * u, App.alpha(c, 110)); g.ring(0, 0, 22.3f * u, 1.6f * u, App.alpha(c, 170)); break;
            case 11: for (int i = 0; i < 14; i++) { double a = i * Math.PI * 2 / 14; g.circle((float) Math.cos(a) * 17.5f * u, (float) Math.sin(a) * 17.5f * u, 6 * u, d); } break;
            case 1: g.line(0, -14 * u, 0, -23 * u, 2.2f * u, d); g.circle(0, -23 * u, 3 * u, 0xFFE3A72F); break;
            case 13: g.rect(-23 * u, -4 * u, 46 * u, 8 * u, 2 * u, d); break;
        }
        float s = v.fx == 10 ? .82f : 1; float q = u * s;
        switch (v.fs) {
            case 1: g.rect(-17 * q, -16 * q, 34 * q, 33 * q, 6 * q, c); break;
            case 2: g.path("M0 -20 C14 -14 18 -2 16 7 C14 17 6 19 0 19 C-6 19 -14 17 -16 7 C-18 -2 -14 -14 0 -20 Z", 0, 0, q, 0, c); break;
            case 3: g.rect(-20 * q, -14 * q, 40 * q, 30 * q, 14 * q, c); break;
            case 4: g.rect(-15 * q, -20 * q, 30 * q, 40 * q, 13 * q, c); break;
            case 5: g.path("M-4 -18 C8 -22 18 -14 18 -3 C22 8 14 19 3 17 C-8 22 -20 13 -18 2 C-21 -9 -14 -17 -4 -18 Z", 0, 0, q, 0, c); break;
            default: g.circle(0, 0, 18 * q, c);
        }
        if (v.fx == 2) g.path("M-15 2 C-15 18 -7 23 0 23 C7 23 15 18 15 2 C10 6 5 4 0 5 C-5 4 -10 6 -15 2 Z", 0, 0, q, 0, 0xFFF1F4F8);
        float ey = -4 * q, ex = 7 * q;
        switch (v.fe) {
            case 1: g.path("M-10 -4 Q-7 -1 -4 -4 M4 -4 Q7 -1 10 -4", 0, 0, q, 2 * q, k); break;
            case 2: g.circle(-ex, ey + q, 3 * q, w); g.circle(ex, ey + q, 3 * q, w); g.circle(-ex, ey + q, 1.7f * q, k); g.circle(ex, ey + q, 1.7f * q, k); g.path("M-12 -10 L-4 -7 M12 -10 L4 -7", 0, 0, q, 2.2f * q, k); break;
            case 3: g.path("M-10 -4 Q-7 -7 -4 -4 M4 -4 Q7 -7 10 -4", 0, 0, q, 2 * q, k); g.ring(-ex, ey, 5.2f * q, 1.4f * q, k); g.ring(ex, ey, 5.2f * q, 1.4f * q, k); g.line(-1.8f * q, ey, 1.8f * q, ey, 1.4f * q, k); break;
            case 4: g.circle(-ex, ey, 5.4f * q, w); g.circle(ex, ey, 5.4f * q, w); g.circle(-ex + q, ey, 2.6f * q, k); g.circle(ex + q, ey, 2.6f * q, k); break;
            case 5: g.circle(-ex, ey, 5 * q, w); g.circle(ex, ey, 3.4f * q, w); g.circle(-ex, ey + 2 * q, 2.1f * q, k); g.circle(ex, ey - q, 1.7f * q, k); break;
            case 6: g.rect(-11 * q, ey - 4 * q, 7.5f * q, 7.5f * q, 1.5f * q, 0xFFFFE9A8); g.rect(3.5f * q, ey - 4 * q, 7.5f * q, 7.5f * q, 1.5f * q, 0xFFFFE9A8); g.rect(-8.7f * q, ey - 1.8f * q, 3 * q, 3 * q, 0, k); g.rect(5.8f * q, ey - 1.8f * q, 3 * q, 3 * q, 0, k); break;
            case 7: g.circle(0, ey, 7 * q, w); g.circle(0, ey, 3.6f * q, k); g.circle(1.4f * q, ey - 1.4f * q, 1.2f * q, w); break;
            default: g.circle(-ex, ey, 2.7f * q, k); g.circle(ex, ey, 2.7f * q, k);
        }
        int mo = v.fx == 2 ? 0xFFB4574E : k;
        if (v.fx == 14) g.path("M-9 4 Q0 -1 9 4 Q0 13 -9 4 Z", 0, 0, q, 0, 0xFFF08A2C);
        else switch (v.fm) {
            case 1: g.line(-5 * q, 8 * q, 5 * q, 8 * q, 2.2f * q, mo); break;
            case 2: g.path("M-7 5 L7 5 Q6 14 0 14 Q-6 14 -7 5 Z", 0, 0, q, 0, mo); g.path("M-4 12 Q0 9 4 12 Q0 15 -4 12 Z", 0, 0, q, 0, 0xFFE47B6C); break;
            case 3: g.path("M-8 9 Q-4 5 0 8 Q4 11 8 7", 0, 0, q, 2.2f * q, mo); break;
            case 4: g.path("M-8 6 L8 6 L8 12 L-8 12 Z", 0, 0, q, 0, mo); g.path("M-8 6 L-5 9 L-2.500 6 Z M2.500 6 L5 9 L8 6 Z M-3 12 L0 9 L3 12 Z", 0, 0, q, 0, w); break;
            case 5: g.circle(0, 8 * q, 3.4f * q, mo); break;
            case 6: g.rect(-9 * q, 5 * q, 18 * q, 7 * q, 2 * q, k); g.path("M-4.500 5.500 L-4.500 11.500 M0 5.500 L0 11.500 M4.500 5.500 L4.500 11.500", 0, 0, q, 1.4f * q, 0xFFFFE9A8); break;
            default: g.path("M-7 6 Q0 13 7 6", 0, 0, q, 2.3f * q, mo);
        }
        switch (v.fx) {
            case 7: g.path("M-18 0 C-18 -25 18 -25 18 0", 0, 0, u, 2.6f * u, hc); g.rect(-22 * u, -5 * u, 7 * u, 12 * u, 3 * u, hc); g.rect(15 * u, -5 * u, 7 * u, 12 * u, 3 * u, hc); g.path("M-18 6 Q-16 15 -8 14", 0, 0, u, 1.8f * u, hc); break;
            case 8: g.circle(0, 0, 21.500f * u, 0x33FFFFFF); g.ring(0, 0, 21.500f * u, 2.6f * u, l); g.path("M-14 -10 Q-9 -17 -2 -17", 0, 0, u, 2 * u, w); break;
            case 12: g.path("M-12 -17 L-12 -24 Q0 -28 12 -24 L12 -17 Z", 0, 0, u, 0, hc); g.rect(-16 * u, -18 * u, 32 * u, 3.600f * u, 1.800f * u, hc); break;
        }
        g.pop();
    }
}
