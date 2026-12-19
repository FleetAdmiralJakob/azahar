// Copyright 2026 Azahar Emulator Project
// Licensed under GPLv2 or any later version
// Refer to the misc/licenses/gplv2.txt file included.

#pragma once

#include <memory>
#include "core/frontend/background.h"

namespace AndroidBackground {

std::shared_ptr<const Frontend::BackgroundImage> Current();
void Set(std::shared_ptr<const Frontend::BackgroundImage> image);
void Clear();

} // namespace AndroidBackground
