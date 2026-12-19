// Copyright 2026 Azahar Emulator Project
// Licensed under GPLv2 or any later version
// Refer to the misc/licenses/gplv2.txt file included.

#include <cmath>
#include <mutex>
#include <QImageReader>
#include <QPainter>
#include <QSettings>
#include <QTransform>
#include <QtMath>
#include "citra_qt/background.h"
#include "common/settings.h"

namespace Background {
namespace {
std::mutex image_mutex;
std::shared_ptr<const Frontend::BackgroundImage> current;

QImage Gradient(const Options& options) {
    QImage result(1024, 1024, QImage::Format_RGBA8888);
    const double radians = qDegreesToRadians(options.angle);
    const QPointF direction(std::cos(radians), std::sin(radians));
    const QPointF center(512, 512);
    const QPointF span = direction * (512 * direction.manhattanLength());
    QLinearGradient gradient(center - span, center + span);
    gradient.setColorAt(0, options.color);
    gradient.setColorAt(1, options.end_color);
    QPainter painter(&result);
    painter.fillRect(result.rect(), gradient);
    return result;
}
} // namespace

void Options::Read(QSettings& config) {
    config.beginGroup(QStringLiteral("Background"));
    mode = static_cast<Mode>(std::clamp(config.value(QStringLiteral("mode"), 0).toInt(), 0, 2));
    color = QColor::fromRgbF(Settings::values.bg_red.GetValue(true),
                             Settings::values.bg_green.GetValue(true),
                             Settings::values.bg_blue.GetValue(true));
    end_color =
        QColor(config.value(QStringLiteral("end_color"), QStringLiteral("#3760b4")).toString());
    if (!end_color.isValid()) {
        end_color = QColor(55, 96, 180);
    }
    angle = std::clamp(config.value(QStringLiteral("angle"), 90).toInt(), 0, 359);
    path = config.value(QStringLiteral("path")).toString();
    fit = static_cast<Frontend::BackgroundFit>(
        std::clamp(config.value(QStringLiteral("fit"), 0).toInt(), 0, 4));
    zoom = std::clamp(config.value(QStringLiteral("zoom"), 100).toInt(), 5, 500);
    x = std::clamp(config.value(QStringLiteral("x"), 0).toInt(), -500, 500);
    y = std::clamp(config.value(QStringLiteral("y"), 0).toInt(), -500, 500);
    opacity = std::clamp(config.value(QStringLiteral("opacity"), 100).toInt(), 0, 100);
    rotation = std::clamp(config.value(QStringLiteral("rotation"), 0).toInt(), 0, 3);
    mirror = config.value(QStringLiteral("mirror"), false).toBool();
    config.endGroup();
    Apply();
}

void Options::Write(QSettings& config) const {
    config.beginGroup(QStringLiteral("Background"));
    config.setValue(QStringLiteral("mode"), static_cast<int>(mode));
    config.setValue(QStringLiteral("end_color"), end_color.name());
    config.setValue(QStringLiteral("angle"), angle);
    config.setValue(QStringLiteral("path"), path);
    config.setValue(QStringLiteral("fit"), static_cast<int>(fit));
    config.setValue(QStringLiteral("zoom"), zoom);
    config.setValue(QStringLiteral("x"), x);
    config.setValue(QStringLiteral("y"), y);
    config.setValue(QStringLiteral("opacity"), opacity);
    config.setValue(QStringLiteral("rotation"), rotation);
    config.setValue(QStringLiteral("mirror"), mirror);
    config.endGroup();
}

QImage Load(const QString& path) {
    if (path.isEmpty()) {
        return {};
    }
    QImageReader reader(path);
    reader.setAutoTransform(true);
    const auto size = reader.size();
    // Azahar disables Qt's global decoder limit for game textures. Bound wallpaper memory here.
    if (size.isEmpty() || qint64(size.width()) * size.height() > 64000000) {
        return {};
    }
    if (size.width() > 4096 || size.height() > 4096) {
        reader.setScaledSize(size.scaled(4096, 4096, Qt::KeepAspectRatio).expandedTo({1, 1}));
    }
    auto image = reader.read();
    image.setDevicePixelRatio(1);
    return image;
}

QImage Transform(const QImage& source, const Options& options) {
    if (options.mode == Mode::Gradient) {
        return Gradient(options);
    }
    if (options.mode != Mode::Image || source.isNull()) {
        return {};
    }
    QTransform transform;
    transform.rotate(90 * options.rotation);
    if (options.mirror) {
        transform.scale(-1, 1);
    }
    return source.transformed(transform);
}

void Options::SetPlacement(Frontend::BackgroundImage& image) const {
    image.fit = mode == Mode::Image ? fit : Frontend::BackgroundFit::Stretch;
    image.zoom = mode == Mode::Image ? zoom / 100.f : 1.f;
    image.offset_x = mode == Mode::Image ? x / 100.f : 0.f;
    image.offset_y = mode == Mode::Image ? y / 100.f : 0.f;
}

void Options::Apply() const {
    const auto source = Transform(mode == Mode::Image ? Load(path) : QImage{}, *this);
    std::shared_ptr<Frontend::BackgroundImage> next;
    if (!source.isNull()) {
        next = std::make_shared<Frontend::BackgroundImage>();
        next->width = source.width();
        next->height = source.height();
        SetPlacement(*next);
        next->pixels.resize(next->width * next->height * 4);
        QImage canvas(next->pixels.data(), source.width(), source.height(),
                      QImage::Format_RGBA8888);
        canvas.fill(color);
        QPainter painter(&canvas);
        painter.setOpacity(mode == Mode::Image ? opacity / 100.0 : 1.0);
        painter.drawImage(0, 0, source);
    }
    std::scoped_lock lock{image_mutex};
    current = std::move(next);
}

std::shared_ptr<const Frontend::BackgroundImage> Current() {
    std::scoped_lock lock{image_mutex};
    return current;
}

void Paint(QPainter& painter, const QSize& size, const Frontend::BackgroundImage& placement,
           const QImage& image) {
    const auto p = placement.Place(size.width(), size.height());
    painter.setRenderHint(QPainter::SmoothPixmapTransform);
    if (placement.fit == Frontend::BackgroundFit::Tile) {
        QBrush brush(image);
        QTransform transform;
        transform.translate(placement.offset_x * size.width(), placement.offset_y * size.height());
        transform.scale(placement.zoom, placement.zoom);
        brush.setTransform(transform);
        painter.fillRect(QRect(QPoint{}, size), brush);
    } else {
        painter.drawImage(QRectF(p.x, p.y, p.width, p.height), image);
    }
}

} // namespace Background
