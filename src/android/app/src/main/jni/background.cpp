// Copyright 2026 Azahar Emulator Project
// Licensed under GPLv2 or any later version
// Refer to the misc/licenses/gplv2.txt file included.

#include <cmath>
#include <cstddef>
#include <cstring>
#include <exception>
#include <memory>
#include <mutex>
#include <utility>
#include <jni.h>
#include "common/logging/log.h"
#include "jni/background.h"

namespace AndroidBackground {
namespace {

std::mutex image_mutex;
std::shared_ptr<const Frontend::BackgroundImage> current;

} // namespace

std::shared_ptr<const Frontend::BackgroundImage> Current() {
    std::scoped_lock lock{image_mutex};
    return current;
}

void Set(std::shared_ptr<const Frontend::BackgroundImage> image) {
    std::scoped_lock lock{image_mutex};
    current = std::move(image);
}

void Clear() {
    Set({});
}

} // namespace AndroidBackground

extern "C" {

JNIEXPORT void JNICALL Java_org_citra_citra_1emu_NativeLibrary_setEmulationBackground(
    JNIEnv* env, [[maybe_unused]] jobject obj, jobject pixels, jint width, jint height, jint fit,
    jfloat zoom, jfloat offset_x, jfloat offset_y) {
    const auto reject = [] {
        LOG_WARNING(Frontend, "Rejecting invalid emulation background");
        AndroidBackground::Clear();
    };

    if (width <= 0 || height <= 0 || width > 4096 || height > 4096 ||
        width * height > 16'000'000 || fit < 0 || fit > 4 || !std::isfinite(zoom) ||
        zoom < 0.05f || zoom > 5.f || !std::isfinite(offset_x) || std::abs(offset_x) > 5.f ||
        !std::isfinite(offset_y) || std::abs(offset_y) > 5.f || pixels == nullptr) {
        reject();
        return;
    }

    const std::size_t byte_size = static_cast<std::size_t>(width) * height * 4;

    const auto* source = static_cast<const u8*>(env->GetDirectBufferAddress(pixels));
    const jlong capacity = env->GetDirectBufferCapacity(pixels);
    if (source == nullptr || capacity < 0 ||
        static_cast<u64>(capacity) < static_cast<u64>(byte_size)) {
        reject();
        return;
    }

    try {
        auto next = std::make_shared<Frontend::BackgroundImage>();
        next->width = static_cast<u32>(width);
        next->height = static_cast<u32>(height);
        next->fit = static_cast<Frontend::BackgroundFit>(fit);
        next->zoom = zoom;
        next->offset_x = offset_x;
        next->offset_y = offset_y;
        next->pixels.resize(byte_size);
        std::memcpy(next->pixels.data(), source, byte_size);
        AndroidBackground::Set(std::move(next));
    } catch (const std::exception& e) {
        LOG_ERROR(Frontend, "Failed to set emulation background: {}", e.what());
        AndroidBackground::Clear();
    }
}

JNIEXPORT void JNICALL Java_org_citra_citra_1emu_NativeLibrary_clearEmulationBackground(
    [[maybe_unused]] JNIEnv* env, [[maybe_unused]] jobject obj) {
    AndroidBackground::Clear();
}

} // extern "C"
