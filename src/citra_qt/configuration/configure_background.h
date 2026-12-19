// Copyright 2026 Azahar Emulator Project
// Licensed under GPLv2 or any later version
// Refer to the misc/licenses/gplv2.txt file included.

#pragma once

#include <QDialog>
#include "citra_qt/background.h"

namespace Layout {
struct FramebufferLayout;
}

class ConfigureBackground final : public QDialog {
    Q_OBJECT

public:
    ConfigureBackground(QWidget* parent, const Background::Options& initial,
                        const Layout::FramebufferLayout& layout);

    Background::Options options;
};
