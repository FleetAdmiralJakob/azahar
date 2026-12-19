// Copyright 2026 Azahar Emulator Project
// Licensed under GPLv2 or any later version
// Refer to the misc/licenses/gplv2.txt file included.

#pragma once

#include <algorithm>
#include <vector>
#include "common/common_types.h"

namespace Frontend {

enum class BackgroundFit { Fill, Fit, Stretch, Original, Tile };

struct BackgroundPlacement {
    float x, y, width, height;
    float u0 = 0, v0 = 0, u1 = 1, v1 = 1;
};

/// One immutable, top-down RGBA8 texture shared between the frontend and the renderer.
struct BackgroundImage {
    std::vector<u8> pixels;
    u32 width{}, height{};
    BackgroundFit fit = BackgroundFit::Fill;
    float zoom = 1;
    float offset_x = 0, offset_y = 0;

    BackgroundPlacement Place(float w, float h) const {
        float sx = w / width;
        float sy = h / height;
        switch (fit) {
        case BackgroundFit::Fill:
            sx = sy = std::max(sx, sy);
            break;
        case BackgroundFit::Fit:
            sx = sy = std::min(sx, sy);
            break;
        case BackgroundFit::Stretch:
            break;
        case BackgroundFit::Original:
        case BackgroundFit::Tile:
            sx = sy = 1;
            break;
        }
        const float iw = width * sx * zoom;
        const float ih = height * sy * zoom;
        const float x = w * offset_x;
        const float y = h * offset_y;
        if (fit == BackgroundFit::Tile) {
            return {0, 0, w, h, -x / iw, -y / ih, (w - x) / iw, (h - y) / ih};
        }
        return {(w - iw) / 2 + x, (h - ih) / 2 + y, iw, ih};
    }
};

} // namespace Frontend
