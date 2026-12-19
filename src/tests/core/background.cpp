// Copyright 2026 Azahar Emulator Project
// Licensed under GPLv2 or any later version
// Refer to the misc/licenses/gplv2.txt file included.

#include <catch2/catch_approx.hpp>
#include <catch2/catch_test_macros.hpp>
#include "core/frontend/background.h"

namespace {

void RequirePlacement(const Frontend::BackgroundPlacement& placement, float x, float y,
                      float width, float height) {
    REQUIRE(placement.x == Catch::Approx(x));
    REQUIRE(placement.y == Catch::Approx(y));
    REQUIRE(placement.width == Catch::Approx(width));
    REQUIRE(placement.height == Catch::Approx(height));
}

} // namespace

TEST_CASE("Background image placement", "[core][background]") {
    Frontend::BackgroundImage image;
    image.width = 400;
    image.height = 200;

    SECTION("Fill preserves aspect ratio and crops the overflow") {
        image.fit = Frontend::BackgroundFit::Fill;
        RequirePlacement(image.Place(800, 800), -400, 0, 1600, 800);
    }

    SECTION("Fit preserves the whole image") {
        image.fit = Frontend::BackgroundFit::Fit;
        RequirePlacement(image.Place(800, 800), 0, 200, 800, 400);
    }

    SECTION("Stretch uses the entire output independently on both axes") {
        image.fit = Frontend::BackgroundFit::Stretch;
        RequirePlacement(image.Place(800, 800), 0, 0, 800, 800);
    }

    SECTION("Original size, zoom, and offsets are measured in output pixels") {
        image.fit = Frontend::BackgroundFit::Original;
        image.zoom = 2;
        image.offset_x = 0.25f;
        image.offset_y = -0.25f;
        RequirePlacement(image.Place(800, 800), 200, 0, 800, 400);
    }

    SECTION("Tile produces repeating texture coordinates") {
        image.fit = Frontend::BackgroundFit::Tile;
        image.zoom = 2;
        image.offset_x = 0.25f;
        image.offset_y = -0.25f;
        const auto placement = image.Place(800, 800);
        RequirePlacement(placement, 0, 0, 800, 800);
        REQUIRE(placement.u0 == Catch::Approx(-0.25f));
        REQUIRE(placement.v0 == Catch::Approx(0.5f));
        REQUIRE(placement.u1 == Catch::Approx(0.75f));
        REQUIRE(placement.v1 == Catch::Approx(2.5f));
    }
}
