// SlopUI: Spinner (Java: Spinner, the same numbers and order).
#include <algorithm>
#include <cmath>
#include <list>
#include <memory>
#include <vector>

#include "slopui/ui.hpp"

namespace slopui {

namespace {

constexpr float TRACK = 0.14f, PLANET = 0.55f, MOON_DARKEST = 2 * TRACK;
constexpr double PI = 3.14159265358979323846;
/** Pictures a turn (60 a second); the left half of the orbit is the right half's mirrored. */
constexpr int FRAMES = 144;
/** Frames kept: a quarter turn each way of the front. */
constexpr int KEPT = FRAMES / 2 + 1;
/** Sizes kept (newest first). */
constexpr size_t SIZES = 4;

/** The frames of one size on one painter (made as they are first shown). */
struct Frames {
    Painter* painter;
    int n;
    float sizePx;
    std::shared_ptr<Image> images[KEPT];
};

std::list<Frames>& cache() {
    static std::list<Frames> c;
    return c;
}

Frames& frames(Painter& p, int n, float sizePx) {
    auto& c = cache();
    for (auto it = c.begin(); it != c.end(); ++it) {
        if (it->painter == &p && it->n == n && it->sizePx == sizePx) {
            c.splice(c.begin(), c, it);
            return c.front();
        }
    }
    c.push_front(Frames{&p, n, sizePx, {}});
    if (c.size() > SIZES) {
        c.pop_back();
    }
    return c.front();
}

/** How much a soft (one pixel) edge at distance d inside it covers: 1 well inside, 0 outside. */
float cover(float d) {
    return std::clamp(d + 0.5f, 0.0f, 1.0f);
}

/**
 * One picture, n x n pixels, the spinner size pixels wide in its middle, the moon at angle ang (0: right, pi / 2:
 * in front): its alpha per pixel (ARGB, white). From the back: the orbit's far half (hidden by the planet and the
 * moon), the moon behind (hidden by the planet), the planet, the near half (hidden by the moon), the moon in front.
 */
std::vector<argb> picture(int n, float size, double ang) {
    float pr = size * 0.17f;
    float rx = size * 0.40f, ry = size * 0.13f;
    float hw = std::max(0.5f, size * 0.018f);
    float depth = float(std::sin(ang));
    float b = 0.5f + 0.5f * depth;
    float bright = MOON_DARKEST + (1 - MOON_DARKEST) * float(std::pow(b, 1.3));
    float mr = size * 0.075f * (0.82f + 0.18f * b);
    float mx = rx * float(std::cos(ang)), my = ry * depth;
    float c = n / 2.0f;
    std::vector<argb> out(size_t(n) * n);
    for (int py = 0; py < n; py++) {
        float y = py + 0.5f - c;
        for (int px = 0; px < n; px++) {
            float x = px + 0.5f - c;
            float dp = std::sqrt(x * x + y * y);
            float dm = std::sqrt((x - mx) * (x - mx) + (y - my) * (y - my));
            float planet = cover(pr - dp), moon = cover(mr - dm);
            float ex = x / rx, ey = y / ry;
            float q = std::sqrt(ex * ex + ey * ey);
            float track = 0;
            if (q > 0) {
                float gx = ex / rx, gy = ey / ry;
                float d = std::fabs(q - 1) * q / std::sqrt(gx * gx + gy * gy);
                track = hw >= 0.5f ? TRACK * cover(hw - d) : TRACK * 2 * hw * std::max(0.0f, 1 - d);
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
            out[size_t(py) * n + px] = argb(std::lround(a * 255)) << 24 | 0xFFFFFFu;
        }
    }
    return out;
}

}  // namespace

void Spinner::draw(Ui& ui, Painter& p) {
    ui.animating = true;
    float s = std::min(w, h);
    draw(p, x + w / 2, y + h / 2, s, colour_ != 0 ? colour_ : ui.theme.c[Theme::TEXT], ui.time, 1 / ui.unit);
}

void Spinner::draw(Painter& p, float cx, float cy, float size, argb colour, double time, float pixel) {
    float sizePx = size / pixel;
    int n = int(std::ceil(sizePx)) + 2;
    Frames& f = frames(p, n, sizePx);
    double t = std::fmod(time / PERIOD, 1.0);
    if (t < 0) {
        t += 1;
    }
    int i = int(std::floor(t * FRAMES + 0.5)) % FRAMES;
    bool mirror = i > FRAMES / 4 && i < 3 * FRAMES / 4;
    int j = mirror ? ((FRAMES / 2 - i) % FRAMES + FRAMES) % FRAMES : i;
    int slot = j <= FRAMES / 4 ? j : j - 3 * FRAMES / 4 + FRAMES / 4 + 1;
    if (!f.images[slot]) {
        std::vector<argb> px = picture(n, sizePx, 2 * PI * j / FRAMES);
        f.images[slot] = p.createImage(n, n, px.data(), false, false);
    }
    float x = cx - n * pixel / 2, y = cy - n * pixel / 2, w = n * pixel;
    if (mirror) {
        Shapes::image(p, *f.images[slot], float(n), 0, float(-n), float(n), x, y, w, w, colour);
    } else {
        Shapes::image(p, *f.images[slot], 0, 0, float(n), float(n), x, y, w, w, colour);
    }
}

void Spinner::forget(Painter& p) {
    cache().remove_if([&p](const Frames& f) { return f.painter == &p; });
}

}  // namespace slopui
