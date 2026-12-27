package mchorse.bbs_mod.ui.film.controller;

import mchorse.bbs_mod.settings.values.ui.ValueReferenceImage;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.UIElement;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIIcon;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIToggle;
import mchorse.bbs_mod.ui.framework.elements.context.UIContextMenu;
import mchorse.bbs_mod.ui.framework.elements.input.UISliderTrackpad;
import mchorse.bbs_mod.ui.framework.elements.input.UITexturePicker;
import mchorse.bbs_mod.ui.framework.elements.input.UITrackpad;
import mchorse.bbs_mod.ui.utils.UI;
import mchorse.bbs_mod.ui.utils.icons.Icons;
import mchorse.bbs_mod.utils.Direction;

/**
 * Context menu opened from the preview toolbar to configure the reference image overlay.
 */
public class UIReferenceImageContextMenu extends UIContextMenu
{
    public UIIcon enable;
    public UIIcon pick;
    public UIIcon clear;
    public UIIcon reset;

    public UISliderTrackpad opacity;
    public UISliderTrackpad scale;
    public UITrackpad offsetX;
    public UITrackpad offsetY;

    public UIToggle stretch;
    public UIToggle flipX;
    public UIToggle smooth;
    public UIToggle cameraOnly;

    private UIElement column;
    private ValueReferenceImage referenceImage;

    public UIReferenceImageContextMenu(ValueReferenceImage referenceImage)
    {
        this.referenceImage = referenceImage;

        this.enable = new UIIcon(
            () -> this.referenceImage.enabled.get() ? Icons.VISIBLE : Icons.INVISIBLE,
            (button) -> this.referenceImage.enabled.toggle()
        );
        this.enable.highlight(this.referenceImage.enabled::get, Direction.BOTTOM);
        this.enable.tooltip(UIKeys.FILM_CONTROLLER_REFERENCE_IMAGE_ENABLE);

        this.pick = new UIIcon(Icons.IMAGE, (button) -> this.openTexturePicker());
        this.pick.tooltip(UIKeys.FILM_CONTROLLER_REFERENCE_IMAGE_PICK);

        this.clear = new UIIcon(Icons.CLOSE, (button) ->
        {
            this.referenceImage.texture.set(null);
            this.referenceImage.enabled.set(false);
        });
        this.clear.tooltip(UIKeys.FILM_CONTROLLER_REFERENCE_IMAGE_CLEAR);

        this.reset = new UIIcon(Icons.REFRESH, (button) -> this.resetTransform());
        this.reset.tooltip(UIKeys.FILM_CONTROLLER_REFERENCE_IMAGE_RESET);

        this.opacity = new UISliderTrackpad((value) ->
        {
            float normalizedOpacity = (float) (value / 100D);
            this.referenceImage.opacity.set(normalizedOpacity);
        });
        this.opacity.limit(0D, 100D, true).setValue(Math.round(this.referenceImage.opacity.get() * 100F));

        this.scale = new UISliderTrackpad((value) -> this.referenceImage.scale.set(value.floatValue()));
        this.scale.limit(0.1D, 5D, false).increment(0.05D).setValue(this.referenceImage.scale.get());

        this.offsetX = new UITrackpad((value) -> this.referenceImage.offsetX.set(value.floatValue()));
        this.offsetX.limit(-2D, 2D, false).increment(0.01D).setValue(this.referenceImage.offsetX.get());

        this.offsetY = new UITrackpad((value) -> this.referenceImage.offsetY.set(value.floatValue()));
        this.offsetY.limit(-2D, 2D, false).increment(0.01D).setValue(this.referenceImage.offsetY.get());

        this.stretch = new UIToggle(
            UIKeys.FILM_CONTROLLER_REFERENCE_IMAGE_STRETCH,
            this.referenceImage.stretch.get(),
            (toggle) -> this.referenceImage.stretch.set(toggle.getValue())
        );
        this.flipX = new UIToggle(
            UIKeys.FILM_CONTROLLER_REFERENCE_IMAGE_FLIP_X,
            this.referenceImage.flipX.get(),
            (toggle) -> this.referenceImage.flipX.set(toggle.getValue())
        );
        this.smooth = new UIToggle(
            UIKeys.FILM_CONTROLLER_REFERENCE_IMAGE_SMOOTH,
            this.referenceImage.smooth.get(),
            (toggle) -> this.referenceImage.smooth.set(toggle.getValue())
        );
        this.cameraOnly = new UIToggle(
            UIKeys.FILM_CONTROLLER_REFERENCE_IMAGE_CAMERA_ONLY,
            this.referenceImage.cameraOnly.get(),
            (toggle) -> this.referenceImage.cameraOnly.set(toggle.getValue())
        );

        UIElement buttonRow = UI.row(this.enable, this.pick, this.clear, this.reset);
        UIElement offsetRow = UI.row(this.offsetX, this.offsetY);

        this.column = UI.column(4, 8,
            buttonRow,
            UI.label(UIKeys.FILM_CONTROLLER_REFERENCE_IMAGE_OPACITY),
            this.opacity,
            UI.label(UIKeys.FILM_CONTROLLER_REFERENCE_IMAGE_SCALE),
            this.scale,
            UI.label(UIKeys.FILM_CONTROLLER_REFERENCE_IMAGE_OFFSET),
            offsetRow,
            this.stretch,
            this.flipX,
            this.smooth,
            this.cameraOnly
        );
        this.column.relative(this).w(180);

        this.add(this.column);
        this.column.resize();
    }

    private void openTexturePicker()
    {
        UIContext context = this.getContext();

        if (context == null)
        {
            return;
        }

        context.replaceContextMenu((UIContextMenu) null);

        UITexturePicker.open(context, this.referenceImage.texture.get(), (selectedLink) ->
        {
            this.referenceImage.texture.set(selectedLink);

            if (selectedLink != null)
            {
                this.referenceImage.enabled.set(true);
            }
        });
    }

    private void resetTransform()
    {
        this.referenceImage.resetTransform();
        this.scale.setValue(this.referenceImage.scale.get());
        this.offsetX.setValue(this.referenceImage.offsetX.get());
        this.offsetY.setValue(this.referenceImage.offsetY.get());
        this.flipX.setValue(this.referenceImage.flipX.get());
    }

    @Override
    public boolean isEmpty()
    {
        return false;
    }

    @Override
    public void setMouse(UIContext context)
    {
        this.xy(context.mouseX(), context.mouseY())
            .wh(this.column.area.w, this.column.area.h)
            .bounds(context.menu.overlay, 5);
    }
}
