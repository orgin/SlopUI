package slopui;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;

import org.junit.jupiter.api.Test;

/**
 * 0.3.3: the Spinner's pictures made from the still planet and track and the moon's square are the same, byte for
 * byte, as every pixel worked out (and as 0.3.2's code, kept here as it was), for every picture of a turn at
 * several sizes, whole and fractional.
 */
class SpinnerTest {
    private static final float TRACK = 0.14f, PLANET = 0.55f, MOON_DARKEST = 2 * TRACK;

    private static float cover(float d) {
        return Math.max(0, Math.min(1, d + 0.5f));
    }

    /** 0.3.2's Spinner.picture, unchanged. */
    static int[] old(int n, float size, double ang) {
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

    @Test
    void sameAsEveryPixel() {
        float[] sizes = {20, 24, 40, 60, 90, 120, 160, 180, 240, 37.5f, 61.3f};
        long whole = 0, fast = 0;
        for (float size : sizes) {
            int n = (int) Math.ceil(size) + 2;
            int[] still = Spinner.still(n, size);
            for (int j = 0; j < Spinner.FRAMES; j++) {
                double ang = 2 * Math.PI * j / Spinner.FRAMES;
                long t0 = System.nanoTime();
                int[] a = old(n, size, ang);
                long t1 = System.nanoTime();
                int[] b = Spinner.picture(n, size, ang, still);
                long t2 = System.nanoTime();
                whole += t1 - t0;
                fast += t2 - t1;
                assertArrayEquals(a, b, "size " + size + " frame " + j);
                assertArrayEquals(a, Spinner.picture(n, size, ang), "size " + size + " frame " + j + " (whole)");
            }
        }
        System.out.printf("spinner pictures: every pixel %.1f ms, from the still layer %.1f ms%n", whole / 1e6, fast / 1e6);
    }
}
