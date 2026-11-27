package slopui;

/**
 * A busy sign: a moon circling a planet on a tilted orbit, drawn from triangles with soft (one pixel) edges in
 * one colour and its alpha. The moon is brightest in front of the planet, darkest behind it, where the planet
 * hides it; the far half of the orbit's track passes behind the planet. Its place comes from the time, so a
 * late frame shows it where it should be. {@link #draw(Painter, float, float, float, int, double, float)} draws
 * it anywhere, without a Ui.
 */
public class Spinner extends Widget {
    /** Seconds a turn. */
    public static final double PERIOD = 2.4;
    /** The orbit's track and the planet (alpha, times the colour's). */
    private static final float TRACK = 0.14f, PLANET = 0.55f;
    /** The moon's alpha behind the planet (its darkest): never darker than the track, twice it. */
    private static final float MOON_DARKEST = 2 * TRACK;

    private final float size;
    private int colour;

    /** size: its width and height (UI units); colour: ARGB (0: the theme's text colour). */
    public Spinner(float size, int colour) {
        this.size = size;
        this.colour = colour;
    }

    public void colour(int argb) {
        colour = argb;
    }

    @Override
    public float prefWidth(Ui ui) {
        return size;
    }

    @Override
    public float prefHeight(Ui ui, float width) {
        return size;
    }

    @Override
    public void draw(Ui ui, Painter p) {
        ui.animating = true;
        float s = Math.min(w, h);
        draw(p, x + w / 2, y + h / 2, s, colour != 0 ? colour : ui.theme.c[Theme.TEXT], ui.time, 1 / ui.unit);
    }

    /**
     * The spinner centred at (cx, cy), size wide, in colour (ARGB) at time (seconds); pixel: one device pixel in
     * the painter's units (the soft edges' width).
     */
    public static void draw(Painter p, float cx, float cy, float size, int colour, double time, float pixel) {
        double t = time / PERIOD % 1.0;
        float pr = size * 0.17f;                       // the planet
        float rx = size * 0.40f, ry = size * 0.13f;    // the orbit
        float hw = Math.max(pixel * 0.5f, size * 0.018f);
        double ang = 2 * Math.PI * t;
        float depth = (float) Math.sin(ang);           // 1: in front, at the middle; -1: behind
        float b = 0.5f + 0.5f * depth;
        float bright = MOON_DARKEST + (1 - MOON_DARKEST) * (float) Math.pow(b, 1.3);
        float mr = size * 0.075f * (0.82f + 0.18f * b);
        float mx = cx + rx * (float) Math.cos(ang), my = cy + ry * depth;
        Mesh m = new Mesh();
        m.track(cx, cy, rx, ry, hw, pixel, colour, TRACK, true, pr, mx, my, mr);     // its far half, behind the planet
        if (depth < 0) {
            m.disc(mx, my, mr, pixel, colour, bright, cx, cy, pr);         // the moon behind: hidden by it
        }
        m.disc(cx, cy, pr, pixel, colour, PLANET, 0, 0, 0);                 // the planet
        m.track(cx, cy, rx, ry, hw, pixel, colour, TRACK, false, 0, mx, my, mr);     // the near half
        if (depth >= 0) {
            m.disc(mx, my, mr, pixel, colour, bright, 0, 0, 0);            // the moon in front
        }
        m.flush(p);
    }

    /** Triangles with a colour per corner, gathered and drawn at once. */
    private static final class Mesh {
        float[] xy = new float[2048];
        int[] c = new int[1024];
        int n;

        void tri(float x1, float y1, int c1, float x2, float y2, int c2, float x3, float y3, int c3) {
            if (n + 3 > c.length) {
                xy = java.util.Arrays.copyOf(xy, xy.length * 2);
                c = java.util.Arrays.copyOf(c, c.length * 2);
            }
            int i = n * 2;
            xy[i] = x1;
            xy[i + 1] = y1;
            xy[i + 2] = x2;
            xy[i + 3] = y2;
            xy[i + 4] = x3;
            xy[i + 5] = y3;
            c[n] = c1;
            c[n + 1] = c2;
            c[n + 2] = c3;
            n += 3;
        }

        void quad(float ax, float ay, int ca, float bx, float by, int cb, float dx, float dy, int cd, float ex,
                  float ey, int ce) {
            tri(ax, ay, ca, bx, by, cb, dx, dy, cd);
            tri(ax, ay, ca, dx, dy, cd, ex, ey, ce);
        }

        /** How much of (x, y) a disc at (hx, hy) of radius hr leaves showing (0 inside, soft at its edge). */
        static float uncovered(float x, float y, float hx, float hy, float hr, float pixel) {
            if (hr <= 0) {
                return 1;
            }
            float d = (float) Math.hypot(x - hx, y - hy) - hr;
            return Math.max(0, Math.min(1, d / pixel + 0.5f));
        }

        /**
         * A disc of radius r, alpha a (times the colour's), its edge soft over a pixel; the parts under the disc
         * (hx, hy, hr) hidden (hr 0: none). Rings inside, so a hiding edge is soft too.
         */
        void disc(float x, float y, float r, float pixel, int colour, float a, float hx, float hy, float hr) {
            int seg = Math.max(16, Math.min(160, (int) Math.ceil(2 * Math.PI * r / (pixel * 1.5f))));
            int rings = hr > 0 ? Math.max(2, Math.min(8, (int) Math.ceil(r / pixel))) : 1;
            float inner = Math.max(0, r - pixel / 2), outer = r + pixel / 2;
            float[] radii = new float[rings + 2];
            float[] alpha = new float[rings + 2];
            for (int k = 0; k <= rings; k++) {
                radii[k] = inner * k / rings;
                alpha[k] = a;
            }
            radii[rings + 1] = outer;
            alpha[rings + 1] = 0;
            for (int i = 0; i < seg; i++) {
                double a0 = 2 * Math.PI * i / seg, a1 = 2 * Math.PI * (i + 1) / seg;
                float c0 = (float) Math.cos(a0), s0 = (float) Math.sin(a0), c1 = (float) Math.cos(a1),
                        s1 = (float) Math.sin(a1);
                for (int k = 0; k <= rings; k++) {
                    float ra = radii[k], rb = radii[k + 1];
                    float ax = x + c0 * ra, ay = y + s0 * ra, bx = x + c1 * ra, by = y + s1 * ra;
                    float dx = x + c1 * rb, dy = y + s1 * rb, ex = x + c0 * rb, ey = y + s0 * rb;
                    int ca = col(colour, alpha[k], ax, ay, hx, hy, hr, pixel);
                    int cb = col(colour, alpha[k], bx, by, hx, hy, hr, pixel);
                    int cd = col(colour, alpha[k + 1], dx, dy, hx, hy, hr, pixel);
                    int ce = col(colour, alpha[k + 1], ex, ey, hx, hy, hr, pixel);
                    if (k == 0) {
                        tri(ax, ay, ca, dx, dy, cd, ex, ey, ce);    // (the centre: one triangle)
                    } else {
                        quad(ax, ay, ca, bx, by, cb, dx, dy, cd, ex, ey, ce);
                    }
                }
            }
        }

        static int col(int colour, float a, float x, float y, float hx, float hy, float hr, float pixel) {
            return Shapes.alpha(colour, a * uncovered(x, y, hx, hy, hr, pixel));
        }

        /**
         * Half the orbit's track (far: the half above the middle, hidden where the planet of radius pr at the
         * centre is in front of it), half width hw plus a soft pixel on both sides.
         */
        void track(float cx, float cy, float rx, float ry, float hw, float pixel, int colour, float a, boolean far,
                   float pr, float mx, float my, float mr) {
            int seg = Math.max(32, Math.min(192, (int) Math.ceil(Math.PI * (rx + ry) / (pixel * 2))));
            float[] off = {-hw - pixel / 2, -hw + pixel / 2, hw - pixel / 2, hw + pixel / 2};
            float[] al = {0, a, a, 0};
            if (hw < pixel / 2) {     // (thinner than a pixel: its alpha spread over one)
                float f = 2 * hw / pixel;
                off = new float[] {-pixel, 0, 0, pixel};
                al = new float[] {0, a * f, a * f, 0};
            }
            for (int i = 0; i < seg; i++) {
                double a0 = Math.PI * i / seg, a1 = Math.PI * (i + 1) / seg;
                if (far) {
                    a0 += Math.PI;
                    a1 += Math.PI;
                }
                float[][] p0 = band(cx, cy, rx, ry, a0, off), p1 = band(cx, cy, rx, ry, a1, off);
                for (int k = 0; k < 3; k++) {
                    int c00 = trackCol(colour, al[k], p0[k], cx, cy, pr, mx, my, mr, pixel);
                    int c10 = trackCol(colour, al[k], p1[k], cx, cy, pr, mx, my, mr, pixel);
                    int c11 = trackCol(colour, al[k + 1], p1[k + 1], cx, cy, pr, mx, my, mr, pixel);
                    int c01 = trackCol(colour, al[k + 1], p0[k + 1], cx, cy, pr, mx, my, mr, pixel);
                    if (c00 >>> 24 == 0 && c10 >>> 24 == 0 && c11 >>> 24 == 0 && c01 >>> 24 == 0) {
                        continue;
                    }
                    quad(p0[k][0], p0[k][1], c00, p1[k][0], p1[k][1], c10, p1[k + 1][0], p1[k + 1][1], c11,
                            p0[k + 1][0], p0[k + 1][1], c01);
                }
            }
        }

        /** The track's colour at pt: hidden under the planet (pr 0: not) and under the moon (it is solid). */
        private static int trackCol(int colour, float a, float[] pt, float cx, float cy, float pr, float mx, float my,
                                    float mr, float pixel) {
            return Shapes.alpha(colour, a * uncovered(pt[0], pt[1], cx, cy, pr, pixel)
                    * uncovered(pt[0], pt[1], mx, my, mr, pixel));
        }

        /** The points across the ellipse at angle t, at the offsets along its normal. */
        private static float[][] band(float cx, float cy, float rx, float ry, double t, float[] off) {
            float px = cx + rx * (float) Math.cos(t), py = cy + ry * (float) Math.sin(t);
            float nx = ry * (float) Math.cos(t), ny = rx * (float) Math.sin(t);
            float l = (float) Math.hypot(nx, ny);
            nx /= l;
            ny /= l;
            float[][] r = new float[off.length][];
            for (int k = 0; k < off.length; k++) {
                r[k] = new float[] {px + nx * off[k], py + ny * off[k]};
            }
            return r;
        }

        void flush(Painter p) {
            if (n > 0) {
                p.triangles(null, java.util.Arrays.copyOf(xy, n * 2), new float[n * 2], java.util.Arrays.copyOf(c, n),
                        n);
            }
        }
    }
}
