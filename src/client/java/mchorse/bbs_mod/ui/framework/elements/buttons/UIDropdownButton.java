package mchorse.bbs_mod.ui.framework.elements.buttons;

import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.utils.UIAnimation;
import mchorse.bbs_mod.ui.utils.context.UIChoiceMenu;
import mchorse.bbs_mod.ui.utils.icons.Icon;

import java.util.function.Consumer;

/**
 * A dropdown trigger button with the shared recessed select-box styling,
 * hover/open border fade, and rotating {@link mchorse.bbs_mod.ui.utils.icons.Icons#MOVE_DOWN} chevron.
 */
public class UIDropdownButton extends UIButton
{
    public Icon icon;

    private boolean opened;
    private final UIAnimation.SmoothFloat hoverAnimation = new UIAnimation.SmoothFloat();
    private final UIAnimation.SmoothFloat openTintAnimation = new UIAnimation.SmoothFloat();
    private final UIAnimation.OvershootFloat chevronAnimation = new UIAnimation.OvershootFloat(UIAnimation.DROPDOWN_OPEN_DURATION_NANOS, UIAnimation.DROPDOWN_BACK_OUT_ARGS);

    public UIDropdownButton(IKey label, Consumer<UIButton> callback)
    {
        super(label, callback);
    }

    public UIDropdownButton icon(Icon icon)
    {
        this.icon = icon;

        return this;
    }

    public <T> void openChoiceMenu(UIContext context, UIChoiceMenu<T> menu, Consumer<T> onPick)
    {
        this.setOpened(true);
        menu.open(context, this, onPick, () -> this.setOpened(false));
    }

    public void setOpened(boolean opened)
    {
        if (this.opened == opened)
        {
            return;
        }

        this.opened = opened;
        this.chevronAnimation.setTarget(opened ? 1F : 0F);
    }

    @Override
    protected void renderSkin(UIContext context)
    {
        float hoverAmount = this.hoverAnimation.update(this.hover && this.isEnabled());
        float openAmount = this.openTintAnimation.update(this.opened);
        float chevronProgress = this.chevronAnimation.sample();

        UIChoiceButton.renderDropdownTrigger(context, this.area, this.label, this.icon, hoverAmount, openAmount, chevronProgress, this.textColor, this.textShadow);
        this.renderLockedArea(context);
    }
}
