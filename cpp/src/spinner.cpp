// SlopUI: Spinner (Java: Spinner, the same numbers and order).
#include <algorithm>
#include <cmath>
#include <vector>

#include "slopui/ui.hpp"

namespace slopui {

namespace {

constexpr float TRACK = 0.14f, PLANET = 0.55f, MOON_DARKEST = 2 * TRACK;
constexpr double PI = 3.14159265358979323846;

/** How much of (x, y) a disc at (hx, hy) of radius hr leaves showing (0 inside, soft at its edge). */
float uncovered(float x, float y, float hx, float hy, float hr, float pixel) {
    if (hr <= 0) {
        return 1;
    }
    float d = float(std::hypot(x - hx, y - hy)) - hr;
    return std::clamp(d / pixel + 0.5f, 0.0f, 1.0f);
}

struct Mesh {
    std::vector<float> xy;
    std::vector<argb> c;

    void tri(float x1, float y1, argb c1, float x2, float y2, argb c2, float x3, float y3, argb c3) {
        xy.insert(xy.end(), {x1, y1, x2, y2, x3, y3});
        c.insert(c.end(), {c1, c2, c3});
    }

    void quad(float ax, float ay, argb ca, float bx, float by, argb cb, float dx, float dy, argb cd, float ex, float ey,
              argb ce) {
        tri(ax, ay, ca, bx, by, cb, dx, dy, cd);
        tri(ax, ay, ca, dx, dy, cd, ex, ey, ce);
    }

    static argb col(argb colour, float a, float x, float y, float hx, float hy, float hr, float pixel) {
        return Shapes::alpha(colour, a * uncovered(x, y, hx, hy, hr, pixel));
    }

    /** A disc of radius r, alpha a, soft over a pixel; the parts under the disc (hx, hy, hr) hidden (hr 0: none). */
    void disc(float x, float y, float r, float pixel, argb colour, float a, float hx, float hy, float hr) {
        int seg = std::max(16, std::min(160, int(std::ceil(2 * PI * r / (pixel * 1.5f)))));
        int rings = hr > 0 ? std::max(2, std::min(8, int(std::ceil(r / pixel)))) : 1;
        float inner = std::max(0.0f, r - pixel / 2), outer = r + pixel / 2;
        std::vector<float> radii(rings + 2), alpha(rings + 2);
        for (int k = 0; k <= rings; k++) {
            radii[k] = inner * k / rings;
            alpha[k] = a;
        }
        radii[rings + 1] = outer;
        alpha[rings + 1] = 0;
        for (int i = 0; i < seg; i++) {
            double a0 = 2 * PI * i / seg, a1 = 2 * PI * (i + 1) / seg;
            float c0 = float(std::cos(a0)), s0 = float(std::sin(a0)), c1 = float(std::cos(a1)), s1 = float(std::sin(a1));
            for (int k = 0; k <= rings; k++) {
                float ra = radii[k], rb = radii[k + 1];
                float ax = x + c0 * ra, ay = y + s0 * ra, bx = x + c1 * ra, by = y + s1 * ra;
                float dx = x + c1 * rb, dy = y + s1 * rb, ex = x + c0 * rb, ey = y + s0 * rb;
                argb ca = col(colour, alpha[k], ax, ay, hx, hy, hr, pixel);
                argb cb = col(colour, alpha[k], bx, by, hx, hy, hr, pixel);
                argb cd = col(colour, alpha[k + 1], dx, dy, hx, hy, hr, pixel);
                argb ce = col(colour, alpha[k + 1], ex, ey, hx, hy, hr, pixel);
                if (k == 0) {
                    tri(ax, ay, ca, dx, dy, cd, ex, ey, ce);
                } else {
                    quad(ax, ay, ca, bx, by, cb, dx, dy, cd, ex, ey, ce);
                }
            }
        }
    }

    /** Half the orbit's track (far: above the middle, hidden under the planet), hidden under the moon too. */
    void track(float cx, float cy, float rx, float ry, float hw, float pixel, argb colour, float a, bool far, float pr,
               float mx, float my, float mr) {
        int seg = std::max(32, std::min(192, int(std::ceil(PI * (rx + ry) / (pixel * 2)))));
        float off[4] = {-hw - pixel / 2, -hw + pixel / 2, hw - pixel / 2, hw + pixel / 2};
        float al[4] = {0, a, a, 0};
        if (hw < pixel / 2) {
            float f = 2 * hw / pixel;
            float o2[4] = {-pixel, 0, 0, pixel}, a2[4] = {0, a * f, a * f, 0};
            std::copy(o2, o2 + 4, off);
            std::copy(a2, a2 + 4, al);
        }
        auto band = [&](double t, float out[4][2]) {
            float px = cx + rx * float(std::cos(t)), py = cy + ry * float(std::sin(t));
            float nx = ry * float(std::cos(t)), ny = rx * float(std::sin(t));
            float l = float(std::hypot(nx, ny));
            nx /= l;
            ny /= l;
            for (int k = 0; k < 4; k++) {
                out[k][0] = px + nx * off[k];
                out[k][1] = py + ny * off[k];
            }
        };
        auto tcol = [&](float a2, const float* pt) {
            return Shapes::alpha(colour, a2 * uncovered(pt[0], pt[1], cx, cy, pr, pixel)
                                         * uncovered(pt[0], pt[1], mx, my, mr, pixel));
        };
        for (int i = 0; i < seg; i++) {
            double a0 = PI * i / seg, a1 = PI * (i + 1) / seg;
            if (far) {
                a0 += PI;
                a1 += PI;
            }
            float p0[4][2], p1[4][2];
            band(a0, p0);
            band(a1, p1);
            for (int k = 0; k < 3; k++) {
                argb c00 = tcol(al[k], p0[k]), c10 = tcol(al[k], p1[k]);
                argb c11 = tcol(al[k + 1], p1[k + 1]), c01 = tcol(al[k + 1], p0[k + 1]);
                if ((c00 >> 24) == 0 && (c10 >> 24) == 0 && (c11 >> 24) == 0 && (c01 >> 24) == 0) {
                    continue;
                }
                quad(p0[k][0], p0[k][1], c00, p1[k][0], p1[k][1], c10, p1[k + 1][0], p1[k + 1][1], c11, p0[k + 1][0],
                     p0[k + 1][1], c01);
            }
        }
    }

    void flush(Painter& p) {
        int n = int(c.size());
        if (n > 0) {
            std::vector<float> uv(size_t(n) * 2, 0.0f);
            p.triangles(nullptr, xy.data(), uv.data(), c.data(), n);
        }
    }
};

}  // namespace

void Spinner::draw(Ui& ui, Painter& p) {
    ui.animating = true;
    float s = std::min(w, h);
    draw(p, x + w / 2, y + h / 2, s, colour_ != 0 ? colour_ : ui.theme.c[Theme::TEXT], ui.time, 1 / ui.unit);
}

void Spinner::draw(Painter& p, float cx, float cy, float size, argb colour, double time, float pixel) {
    double t = std::fmod(time / PERIOD, 1.0);
    float pr = size * 0.17f;
    float rx = size * 0.40f, ry = size * 0.13f;
    float hw = std::max(pixel * 0.5f, size * 0.018f);
    double ang = 2 * PI * t;
    float depth = float(std::sin(ang));
    float b = 0.5f + 0.5f * depth;
    float bright = MOON_DARKEST + (1 - MOON_DARKEST) * float(std::pow(b, 1.3));
    float mr = size * 0.075f * (0.82f + 0.18f * b);
    float mx = cx + rx * float(std::cos(ang)), my = cy + ry * depth;
    Mesh m;
    m.track(cx, cy, rx, ry, hw, pixel, colour, TRACK, true, pr, mx, my, mr);
    if (depth < 0) {
        m.disc(mx, my, mr, pixel, colour, bright, cx, cy, pr);
    }
    m.disc(cx, cy, pr, pixel, colour, PLANET, 0, 0, 0);
    m.track(cx, cy, rx, ry, hw, pixel, colour, TRACK, false, 0, mx, my, mr);
    if (depth >= 0) {
        m.disc(mx, my, mr, pixel, colour, bright, 0, 0, 0);
    }
    m.flush(p);
}

}  // namespace slopui
