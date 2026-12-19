// Copyright 2026 Azahar Emulator Project
// Licensed under GPLv2 or any later version
// Refer to the misc/licenses/gplv2.txt file included.

#pragma once

#include <memory>
#include <QColor>
#include <QImage>
#include <QString>
#include "core/frontend/background.h"

class QPainter;
class QSettings;

namespace Background {

enum class Mode { Solid, Gradient, Image };

struct Options {
    Mode mode = Mode::Solid;
    QColor color = Qt::black;
    QColor end_color = QColor(55, 96, 180);
    int angle = 90;
    QString path;
    Frontend::BackgroundFit fit = Frontend::BackgroundFit::Fill;
    int zoom = 100;
    int x = 0;
    int y = 0;
    int opacity = 100;
    int rotation = 0;
    bool mirror = false;

    bool operator==(const Options&) const = default;
    void Read(QSettings& config);
    void Write(QSettings& config) const;
    void Apply() const;
    void SetPlacement(Frontend::BackgroundImage& image) const;
};

QImage Load(const QString& path);
QImage Transform(const QImage& source, const Options& options);
void Paint(QPainter& painter, const QSize& size, const Frontend::BackgroundImage& placement,
           const QImage& image);
std::shared_ptr<const Frontend::BackgroundImage> Current();

} // namespace Background
