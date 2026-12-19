// Copyright 2026 Azahar Emulator Project
// Licensed under GPLv2 or any later version
// Refer to the misc/licenses/gplv2.txt file included.

#include <functional>
#include <QCheckBox>
#include <QColorDialog>
#include <QComboBox>
#include <QCoreApplication>
#include <QDialogButtonBox>
#include <QDir>
#include <QFileDialog>
#include <QFileInfo>
#include <QFormLayout>
#include <QHBoxLayout>
#include <QIcon>
#include <QLabel>
#include <QMenu>
#include <QMouseEvent>
#include <QPainter>
#include <QPixmap>
#include <QPushButton>
#include <QSlider>
#include <QSpinBox>
#include <QTransform>
#include <QVBoxLayout>
#include "citra_qt/configuration/configure_background.h"
#include "core/frontend/framebuffer_layout.h"

namespace {

class Preview final : public QWidget {
public:
    Preview(const Background::Options& options_, const Layout::FramebufferLayout& layout_)
        : options(options_), layout(layout_) {
        setMinimumSize(360, 220);
        setSizePolicy(QSizePolicy::Expanding, QSizePolicy::Expanding);
    }

    void Refresh() {
        image = Background::Transform(source, options);
        setCursor(CanDrag() ? Qt::OpenHandCursor : Qt::ArrowCursor);
        update();
    }

    QImage source;
    bool show_screens = true;
    std::function<void(int, int)> move_image;

private:
    bool CanDrag() const {
        return options.mode == Background::Mode::Image && !image.isNull();
    }

    QRectF Canvas() const {
        QSizeF scaled(layout.width, layout.height);
        scaled.scale(size(), Qt::KeepAspectRatio);
        return {(width() - scaled.width()) / 2, (height() - scaled.height()) / 2, scaled.width(),
                scaled.height()};
    }

    void mousePressEvent(QMouseEvent* event) override {
        if (event->button() == Qt::LeftButton && CanDrag()) {
            origin = event->position();
            initial = QPoint(options.x, options.y);
            setCursor(Qt::ClosedHandCursor);
        }
    }

    void mouseMoveEvent(QMouseEvent* event) override {
        if (event->buttons().testFlag(Qt::LeftButton) && CanDrag()) {
            const auto delta = event->position() - origin;
            move_image(initial.x() + qRound(100 * delta.x() / Canvas().width()),
                       initial.y() + qRound(100 * delta.y() / Canvas().height()));
        }
    }

    void mouseReleaseEvent(QMouseEvent*) override {
        setCursor(CanDrag() ? Qt::OpenHandCursor : Qt::ArrowCursor);
    }

    void paintEvent(QPaintEvent*) override {
        QPainter painter(this);
        const auto canvas = Canvas();
        const QSize target(layout.width, layout.height);
        painter.setClipRect(canvas);
        painter.fillRect(canvas, options.color);
        painter.translate(canvas.topLeft());
        painter.scale(canvas.width() / layout.width, canvas.height() / layout.height);
        if (!image.isNull()) {
            Frontend::BackgroundImage placement;
            placement.width = image.width();
            placement.height = image.height();
            options.SetPlacement(placement);
            painter.save();
            if (options.mode == Background::Mode::Image) {
                painter.setOpacity(options.opacity / 100.0);
            }
            Background::Paint(painter, target, placement, image);
            painter.restore();
        }
        if (!show_screens) {
            return;
        }

        // Draw the masks in widget pixels so their labels remain legible on a 4K display.
        painter.resetTransform();
        const auto screen = [&](const Common::Rectangle<u32>& rect, float opacity,
                                const QString& label) {
            const double scale = canvas.width() / layout.width;
            QRectF area(canvas.x() + rect.left * scale, canvas.y() + rect.top * scale,
                        rect.GetWidth() * scale, rect.GetHeight() * scale);
            painter.setOpacity(opacity);
            painter.fillRect(area, QColor(35, 38, 44));
            painter.setPen(QColor(160, 165, 175));
            painter.drawRect(area.adjusted(0, 0, -1, -1));
            if (area.width() > fontMetrics().horizontalAdvance(label) + 10 && area.height() > 24) {
                painter.setPen(Qt::white);
                painter.drawText(area, Qt::AlignCenter, label);
            }
        };
        if (layout.top_screen_enabled) {
            screen(layout.top_screen, layout.top_opacity, tr("Top screen"));
        }
        if (layout.bottom_screen_enabled) {
            screen(layout.bottom_screen, layout.bottom_opacity, tr("Touch screen"));
        }
        if (layout.additional_screen_enabled) {
            screen(layout.additional_screen, 1, {});
        }
    }

    const Background::Options& options;
    const Layout::FramebufferLayout layout;
    QImage image;
    QPointF origin;
    QPoint initial;
};

void SetSwatch(QPushButton* button, const QColor& color) {
    QPixmap swatch(24, 16);
    swatch.fill(color);
    button->setIcon(QIcon(swatch));
    button->setText(color.name().toUpper());
}

} // namespace

ConfigureBackground::ConfigureBackground(QWidget* parent, const Background::Options& initial,
                                         const Layout::FramebufferLayout& layout)
    : QDialog(parent), options(initial) {
    setWindowTitle(tr("Customize Background"));
    resize(820, 410);
    auto* outer = new QVBoxLayout(this);
    auto* body = new QHBoxLayout;
    body->setSpacing(18);
    outer->addLayout(body, 1);
    auto* left = new QVBoxLayout;
    body->addLayout(left);
    auto* controls = new QFormLayout;
    left->addLayout(controls);
    auto* mode = new QComboBox;
    mode->addItems({tr("Solid color"), tr("Gradient"), tr("Image")});
    mode->setCurrentIndex(static_cast<int>(options.mode));
    controls->addRow(tr("Background"), mode);

    auto* preview = new Preview(options, layout);
    auto* right = new QVBoxLayout;
    body->addLayout(right, 1);
    right->addWidget(preview, 1);
    auto* screens = new QCheckBox(tr("Show screen positions"));
    screens->setChecked(true);
    right->addWidget(screens);
    connect(screens, &QCheckBox::toggled, this, [preview](bool checked) {
        preview->show_screens = checked;
        preview->update();
    });

    const auto colorButton = [this, preview](QColor& color) {
        auto* button = new QPushButton;
        SetSwatch(button, color);
        connect(button, &QPushButton::clicked, this, [this, button, preview, &color] {
            const QColor chosen = QColorDialog::getColor(color, this);
            if (chosen.isValid()) {
                color = chosen;
                SetSwatch(button, color);
                preview->Refresh();
            }
        });
        return button;
    };
    controls->addRow(tr("Base color"), colorButton(options.color));
    auto* gradient = new QWidget;
    auto* gradient_form = new QFormLayout(gradient);
    gradient_form->setContentsMargins(0, 0, 0, 0);
    gradient_form->addRow(tr("End color"), colorButton(options.end_color));
    auto* angle = new QSpinBox;
    angle->setRange(0, 359);
    angle->setWrapping(true);
    angle->setSuffix(tr("°"));
    angle->setValue(options.angle);
    gradient_form->addRow(tr("Angle"), angle);
    connect(angle, &QSpinBox::valueChanged, this, [this, preview](int value) {
        options.angle = value;
        preview->Refresh();
    });
    left->addWidget(gradient);

    auto* image = new QWidget;
    auto* image_form = new QFormLayout(image);
    image_form->setContentsMargins(0, 0, 0, 0);
    auto* browse = new QPushButton(tr("Choose image…"));
    auto* filename = new QLabel;
    filename->setTextFormat(Qt::PlainText);
    auto* image_picker = new QHBoxLayout;
    image_picker->addWidget(browse, 1);
    image_form->addRow(image_picker);
    image_form->addRow(filename);
    auto* fit = new QComboBox;
    fit->addItems({tr("Fill (crop)"), tr("Fit (whole image)"), tr("Stretch"), tr("Original size"),
                   tr("Tile")});
    fit->setCurrentIndex(static_cast<int>(options.fit));
    image_form->addRow(tr("Sizing"), fit);
    connect(fit, &QComboBox::currentIndexChanged, this, [this, preview](int value) {
        options.fit = static_cast<Frontend::BackgroundFit>(value);
        preview->update();
    });

    const auto percent = [this, image_form, preview](const QString& name, int& setting, int min,
                                                     int max, bool slider) {
        auto* spin = new QSpinBox;
        spin->setRange(min, max);
        spin->setSuffix(tr("%"));
        spin->setValue(setting);
        connect(spin, &QSpinBox::valueChanged, this, [preview, &setting](int value) {
            setting = value;
            preview->update();
        });
        if (slider) {
            auto* row = new QHBoxLayout;
            auto* range = new QSlider(Qt::Horizontal);
            range->setRange(min, max);
            range->setValue(setting);
            connect(range, &QSlider::valueChanged, spin, &QSpinBox::setValue);
            connect(spin, &QSpinBox::valueChanged, range, &QSlider::setValue);
            row->addWidget(range);
            row->addWidget(spin);
            image_form->addRow(name, row);
        } else {
            image_form->addRow(name, spin);
        }
        return spin;
    };
    auto* zoom = percent(tr("Zoom"), options.zoom, 5, 500, true);
    auto* opacity = percent(tr("Opacity"), options.opacity, 0, 100, true);
    auto* x = percent(tr("Horizontal"), options.x, -500, 500, false);
    auto* y = percent(tr("Vertical"), options.y, -500, 500, false);
    preview->move_image = [x, y](int dx, int dy) {
        x->setValue(dx);
        y->setValue(dy);
    };
    auto* rotation = new QComboBox;
    rotation->addItems({tr("0°"), tr("90°"), tr("180°"), tr("270°")});
    rotation->setCurrentIndex(options.rotation);
    image_form->addRow(tr("Rotate"), rotation);
    connect(rotation, &QComboBox::currentIndexChanged, this, [this, preview](int index) {
        options.rotation = index;
        preview->Refresh();
    });
    auto* mirror = new QCheckBox(tr("Mirror horizontally"));
    mirror->setChecked(options.mirror);
    image_form->addRow(mirror);
    connect(mirror, &QCheckBox::toggled, this, [this, preview](bool checked) {
        options.mirror = checked;
        preview->Refresh();
    });
    auto* reset = new QPushButton(tr("Reset image adjustments"));
    image_form->addRow(reset);
    connect(reset, &QPushButton::clicked, this, [=] {
        fit->setCurrentIndex(0);
        zoom->setValue(100);
        opacity->setValue(100);
        x->setValue(0);
        y->setValue(0);
        rotation->setCurrentIndex(0);
        mirror->setChecked(false);
    });
    left->addWidget(image);
    left->addStretch();
    auto* hint = new QLabel;
    hint->setWordWrap(true);
    right->addWidget(hint);
    auto* buttons = new QDialogButtonBox(QDialogButtonBox::Ok | QDialogButtonBox::Cancel);
    connect(buttons, &QDialogButtonBox::accepted, this, &QDialog::accept);
    connect(buttons, &QDialogButtonBox::rejected, this, &QDialog::reject);
    outer->addWidget(buttons);

    const auto refresh = [=, this] {
        const bool use_image = options.mode == Background::Mode::Image;
        image->setVisible(use_image);
        gradient->setVisible(options.mode == Background::Mode::Gradient);
        if (use_image && preview->source.isNull()) {
            preview->source = Background::Load(options.path);
        }
        const bool available = !preview->source.isNull();
        filename->setVisible(!options.path.isEmpty());
        filename->setText(
            fontMetrics().elidedText(QFileInfo(options.path).fileName(), Qt::ElideMiddle, 235));
        filename->setToolTip(options.path);
        hint->setVisible(use_image);
        hint->setText(available ? tr("Drag the image in the preview to reposition it.")
                      : options.path.isEmpty()
                          ? tr("Choose an image to get started.")
                          : tr("Cannot load this image. Choose a readable image up to 64 "
                               "megapixels or switch to a solid color."));
        buttons->button(QDialogButtonBox::Ok)->setEnabled(!use_image || available);
        preview->Refresh();
    };
    connect(mode, &QComboBox::currentIndexChanged, this, [this, refresh](int index) {
        options.mode = static_cast<Background::Mode>(index);
        refresh();
    });
    const auto select_image = [this, preview, refresh](const QString& path) {
        if (!path.isEmpty()) {
            options.path = path;
            preview->source = {};
            refresh();
        }
    };
    connect(browse, &QPushButton::clicked, this, [this, select_image] {
        select_image(QFileDialog::getOpenFileName(
            this, tr("Choose Background Image"), options.path,
            tr("Images (*.png *.jpg *.jpeg *.bmp *.gif);;All files (*)")));
    });
    const QDir folder(QCoreApplication::applicationDirPath() + QStringLiteral("/Backgrounds"));
    const auto presets = folder.entryInfoList(
        {QStringLiteral("*.png"), QStringLiteral("*.jpg"), QStringLiteral("*.jpeg")},
        QDir::Files | QDir::Readable, QDir::Name);
    if (!presets.isEmpty()) {
        auto* button = new QPushButton(tr("Presets"));
        auto* menu = new QMenu(button);
        for (const auto& file : presets) {
            menu->addAction(file.completeBaseName(), this,
                            [select_image, file] { select_image(file.absoluteFilePath()); });
        }
        button->setMenu(menu);
        image_picker->addWidget(button);
    }
    refresh();
}
