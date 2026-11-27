package slopui;

/**
 * A busy sign: a moon circling a planet on a tilted orbit, with soft (one pixel) edges in one colour and its
 * alpha. The moon is brightest in front of the planet, darkest behind it, where the planet
 * hides it; the far half of the orbit's track passes behind the planet. Its place comes from the time, so a
 * late frame shows it where it should be. Its pictures are worked out once per size and kept as images (0.3.2:
 * the triangles took 30 ms of CPU a picture on a slow machine). {@link #draw(Painter, float, float, float, int, double, float)} draws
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

    /** Pictures a turn (60 a second); the left half of the orbit is the right half's mirrored. */
    static final int FRAMES = 144;
    /** Frames kept: a quarter turn each way of the front (0 .. FRAMES / 4 and 3 FRAMES / 4 .. FRAMES - 1). */
    private static final int KEPT = FRAMES / 2 + 1;

    /** The frames of one size on one painter (made as they are first shown). */
    private static final class Frames {
        final Painter painter;
        final int n;
        final float sizePx;
        final Image[] images = new Image[KEPT];

        Frames(Painter painter, int n, float sizePx) {
            this.painter = painter;
            this.n = n;
            this.sizePx = sizePx;
        }

        void dispose() {
            for (Image i : images) {
                if (i != null) {
                    i.dispose();
                }
            }
        }
    }

    /** The sizes last drawn (newest first), at most {@link #SIZES}. */
    private static final java.util.ArrayList<Frames> CACHE = new java.util.ArrayList<>();
    private static final int SIZES = 4;

    /**
     * The spinner centred at (cx, cy), size wide, in colour (ARGB) at time (seconds); pixel: one device pixel in
     * the painter's units (the soft edges' width). Each of its {@link #FRAMES} pictures a turn is worked out once,
     * a pixel at a time, into an image (white, its alpha the picture's), and then drawn as one quad tinted in the
     * colour: a picture costs almost nothing after the first turn.
     */
    public static void draw(Painter p, float cx, float cy, float size, int colour, double time, float pixel) {
        float sizePx = size / pixel;
        int n = (int) Math.ceil(sizePx) + 2;
        Frames f = frames(p, n, sizePx);
        double t = time / PERIOD % 1.0;
        if (t < 0) {
            t += 1;
        }
        int i = (int) Math.floor(t * FRAMES + 0.5) % FRAMES;
        boolean mirror = i > FRAMES / 4 && i < 3 * FRAMES / 4;
        int j = mirror ? Math.floorMod(FRAMES / 2 - i, FRAMES) : i;
        int slot = j <= FRAMES / 4 ? j : j - 3 * FRAMES / 4 + FRAMES / 4 + 1;
        if (f.images[slot] == null) {
            f.images[slot] = p.createImage(n, n, picture(n, sizePx, 2 * Math.PI * j / FRAMES), false, false);
        }
        float x = cx - n * pixel / 2, y = cy - n * pixel / 2, w = n * pixel;
        if (mirror) {
            Shapes.image(p, f.images[slot], n, 0, -n, n, x, y, w, w, colour);
        } else {
            Shapes.image(p, f.images[slot], 0, 0, n, n, x, y, w, w, colour);
        }
    }

    /** The pictures kept for painter p released (its backend calls this before p or its GL context goes). */
    public static void forget(Painter p) {
        for (java.util.Iterator<Frames> it = CACHE.iterator(); it.hasNext(); ) {
            Frames f = it.next();
            if (f.painter == p) {
                f.dispose();
                it.remove();
            }
        }
    }

    private static Frames frames(Painter p, int n, float sizePx) {
        for (int k = 0; k < CACHE.size(); k++) {
            Frames f = CACHE.get(k);
            if (f.painter == p && f.n == n && f.sizePx == sizePx) {
                if (k > 0) {
                    CACHE.remove(k);
                    CACHE.add(0, f);
                }
                return f;
            }
        }
        Frames f = new Frames(p, n, sizePx);
        CACHE.add(0, f);
        if (CACHE.size() > SIZES) {
            CACHE.remove(CACHE.size() - 1).dispose();
        }
        return f;
    }

    /** How much a soft (one pixel) edge at distance d inside it covers: 1 well inside, 0 outside. */
    private static float cover(float d) {
        return Math.max(0, Math.min(1, d + 0.5f));
    }

    /**
     * One picture, n x n pixels, the spinner size pixels wide in its middle, the moon at angle ang (0: right,
     * pi / 2: in front): its alpha per pixel (ARGB, white). From the back: the orbit's far half (hidden by the
     * planet and the moon), the moon behind (hidden by the planet), the planet, the near half (hidden by the
     * moon), the moon in front.
     */
    static int[] picture(int n, float size, double ang) {
        float pr = size * 0.17f;
        float rx = size * 0.40f, ry = size * 0.13f;
        float hw = Math.max(0.5f, size * 0.018f);
        float depth = (float) Math.sin(ang);
        float b = 0.5f + 0.5f * depth;
        float bright = MOON_DARKEST + (1 - MOON_DARKEST) * (float) Math.pow(b, 1.3);
        float mr = size * 0.075f * (0.82f + 0.18f * b);
        float mx = rx * (float) Math.cos(ang), my = ry * depth;
        float c = n / 2f;
        int[] out = new int[n * n];
        for (int py = 0; py < n; py++) {
            float y = py + 0.5f - c;
            for (int px = 0; px < n; px++) {
                float x = px + 0.5f - c;
                float dp = (float) Math.sqrt(x * x + y * y);
                float dm = (float) Math.sqrt((x - mx) * (x - mx) + (y - my) * (y - my));
                float planet = cover(pr - dp), moon = cover(mr - dm);
                // the track: the distance to the ellipse (q - 1 over q's slope), soft over a pixel at both sides
                float ex = x / rx, ey = y / ry;
                float q = (float) Math.sqrt(ex * ex + ey * ey);
                float track = 0;
                if (q > 0) {
                    float gx = ex / rx, gy = ey / ry;
                    float d = Math.abs(q - 1) * q / (float) Math.sqrt(gx * gx + gy * gy);
                    track = hw >= 0.5f ? TRACK * cover(hw - d) : TRACK * 2 * hw * Math.max(0, 1 - d);
                }
                float a = 0;
                if (y < 0) {
                    a = track * (1 - planet) * (1 - moon);
                }
                if (depth < 0) {
                    float m = bright * moon * (1 - planet);
                    a = m + a * (1 - m);
                }
                float pl = PLANET * planet;
                a = pl + a * (1 - pl);
                if (y >= 0) {
                    float t = track * (1 - moon);
                    a = t + a * (1 - t);
                }
                if (depth >= 0) {
                    float m = bright * moon;
                    a = m + a * (1 - m);
                }
                out[py * n + px] = Math.round(a * 255) << 24 | 0xFFFFFF;
            }
        }
        return out;
    }
}
