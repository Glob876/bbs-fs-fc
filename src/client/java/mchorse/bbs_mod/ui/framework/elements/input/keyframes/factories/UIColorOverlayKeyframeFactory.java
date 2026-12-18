package mchorse.bbs_mod.ui.framework.elements.input.keyframes.factories;

import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIToggle;
import mchorse.bbs_mod.ui.framework.elements.input.UIColor;
import mchorse.bbs_mod.ui.framework.elements.input.keyframes.UIKeyframes;
import mchorse.bbs_mod.utils.colors.Color;
import mchorse.bbs_mod.utils.keyframes.Keyframe;

/**
 * Keyframe editor for {@code color_overlay} tracks (whole form and model materials).
 * Adds an enabled toggle (on by default) so the overlay can fade back to normal
 * using the keyframe's interpolation without losing the chosen color or alpha.
 */
public class UIColorOverlayKeyframeFactory extends UIKeyframeFactory<Color>
{
    private UIToggle enabled;
    private UIColor color;

    public UIColorOverlayKeyframeFactory(Keyframe<Color> keyframe, UIKeyframes editor)
    {
        super(keyframe, editor);

        this.enabled = new UIToggle(UIKeys.KEYFRAMES_COLOR_OVERLAY_ENABLED, keyframe.isEnabled(), (toggle) ->
        {
            this.editor.getGraph().setEnabled(toggle.getValue(), true);
        });
        this.enabled.tooltip(UIKeys.KEYFRAMES_COLOR_OVERLAY_ENABLED_TOOLTIP);

        this.color = new UIColor((c) -> this.setValue(Color.rgba(c)));
        this.color.setColor(keyframe.getValue().getARGBColor());
        this.color.withAlpha();

        this.scroll.add(this.enabled, this.color);
    }

    @Override
    public void update()
    {
        super.update();

        this.enabled.setValue(this.keyframe.isEnabled());

        if (!this.color.isUserEditing())
        {
            this.color.setColor(this.keyframe.getValue().getARGBColor());
        }
    }
}
