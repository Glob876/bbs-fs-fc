package mchorse.bbs_mod.ui.framework.elements.buttons;

import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.utils.FontRenderer;
import mchorse.bbs_mod.ui.framework.elements.utils.UIAnimation;
import mchorse.bbs_mod.ui.utils.Area;
import mchorse.bbs_mod.ui.utils.context.UIChoiceMenu;
import mchorse.bbs_mod.ui.utils.icons.Icon;
import mchorse.bbs_mod.ui.utils.icons.Icons;
import mchorse.bbs_mod.utils.colors.Colors;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.RotationAxis;

import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Predicate;

/**
 * A button that shows which option is active and opens the list to change it: the trigger
 * half of {@link UIChoiceMenu}, for choices that are visible all the time rather than hidden
 * behind a hotkey.
 *
 * <p>The label is the active option's name and its icon sits on the left, in plain white —
 * the colour cue, where a set has one, lives in the dropdown, not on the trigger.
 *
 * <p>Where a choice needs no permanent trigger, a plain {@link mchorse.bbs_mod.ui.framework.elements.UIIcon}
 * over {@code UIChoiceMenu.open} is the smaller half of the same pattern (the preview's
 * camera mode does that).
 *
 * @param <T> the option type — an enum, usually.
 */
public class UIChoiceButton <T> extends UIButton
{
    private final UIChoiceMenu<T> menu;
    private final Function<T, Icon> icon;
    private final Function<T, IKey> labels;

    private T value;
    private Consumer<T> callback;
    private boolean opened;

    private final UIAnimation.SmoothFloat hoverAnimation = new UIAnimation.SmoothFloat();
    private final UIAnimation.SmoothFloat openTintAnimation = new UIAnimation.SmoothFloat();
    private final UIAnimation.OvershootFloat chevronAnimation = new UIAnimation.OvershootFloat(UIAnimation.DROPDOWN_OPEN_DURATION_NANOS, UIAnimation.DROPDOWN_BACK_OUT_ARGS);

    public UIChoiceButton(Iterable<T> options, Function<T, Icon> icon, Function<T, IKey> label)
    {
        super(IKey.EMPTY, (b) -> ((UIChoiceButton<?>) b).open());

        this.icon = icon;
        this.labels = label;
        this.menu = UIChoiceMenu.of(options).icon(icon).label(label);
    }

    /** @see UIChoiceMenu#unavailable */
    public UIChoiceButton<T> unavailable(Predicate<T> available, Function<T, IKey> label)
    {
        this.menu.unavailable(available, label);

        return this;
    }

    /** @see UIChoiceMenu#color */
    public UIChoiceButton<T> color(Function<T, Integer> color)
    {
        this.menu.color(color);

        return this;
    }

    /** What to do with a picked option, beyond becoming the button's value. */
    public UIChoiceButton<T> callback(Consumer<T> callback)
    {
        this.callback = callback;

        return this;
    }

    public T getValue()
    {
        return this.value;
    }

    /** Sets the active option without running the callback — for the initial value. */
    public UIChoiceButton<T> setValue(T value)
    {
        this.value = value;

        if (value != null)
        {
            this.label = this.labels.apply(value);
        }

        return this;
    }

    public void open()
    {
        this.opened = true;
        this.chevronAnimation.setTarget(1F);
        this.menu.current(this.value).open(this.getContext(), this, this::pick, () ->
        {
            this.opened = false;
            this.chevronAnimation.setTarget(0F);
        });
    }

    private void pick(T value)
    {
        this.setValue(value);

        if (this.callback != null)
        {
            this.callback.accept(value);
        }
    }

    @Override
    protected void renderSkin(UIContext context)
    {
        float hoverAmount = this.hoverAnimation.update(this.hover && this.isEnabled());
        float openAmount = this.openTintAnimation.update(this.opened);
        float chevronProgress = this.chevronAnimation.sample();
        Icon currentIcon = this.value != null ? this.icon.apply(this.value) : null;

        renderDropdownTrigger(context, this.area, this.label, currentIcon, hoverAmount, openAmount, chevronProgress, this.textColor, this.textShadow);
        this.renderLockedArea(context);
    }

    /**
     * Shared dropdown trigger visual used across {@link UIChoiceButton}, {@link UICirculate}
     * and {@link UIDropdownButton}: recessed input surface, smooth hover/open border,
     * optional left icon, and rotating {@link Icons#MOVE_DOWN} chevron.
     */
    public static void renderDropdownTrigger(
        UIContext context,
        Area area,
        IKey labelKey,
        Icon icon,
        float hoverAmount,
        float openAmount,
        float chevronProgress,
        int textColor,
        boolean textShadow
    )
    {
        int surface = BBSSettings.inputSurface();
        int hoverSurface = UIAnimation.lerpColor(surface, Colors.WHITE, 0.07F);
        int fill = UIAnimation.lerpColor(surface, hoverSurface, Math.max(hoverAmount * 0.85F, openAmount));
        int accent = BBSSettings.primaryColor.get() & Colors.RGB;
        int restBorder = Colors.setA(Colors.WHITE, 0.1F);
        int hoverBorder = Colors.setA(accent, 0.45F);
        int openBorder = Colors.setA(accent, 0.85F);
        int border = UIAnimation.lerpColor(UIAnimation.lerpColor(restBorder, hoverBorder, hoverAmount), openBorder, openAmount);

        context.batcher.box(area.x, area.y, area.ex(), area.ey(), fill);
        context.batcher.outline(area.x, area.y, area.ex(), area.ey(), border);

        if (openAmount > 0.01F)
        {
            context.batcher.box(area.x, area.ey() - 1, area.ex(), area.ey(), Colors.setA(accent, openAmount));
        }

        int textX = area.x + 5;
        int chevronZone = 16;

        if (icon != null && icon != Icons.NONE)
        {
            context.batcher.icon(icon, Colors.WHITE, area.x + 3, area.my(), 0F, 0.5F);
            textX = area.x + 21;
        }

        FontRenderer font = context.batcher.getFont();
        String rawLabel = labelKey == null ? "" : labelKey.get();
        int maxTextWidth = Math.max(0, area.w - (textX - area.x) - chevronZone);
        String label = font.limitToWidth(rawLabel, maxTextWidth);
        int litTextColor = UIAnimation.lerpColor(Colors.mulA(textColor, 0.9F), textColor, Math.max(hoverAmount, openAmount));

        context.batcher.text(label, textX, area.my(font.getHeight()), litTextColor, textShadow);

        float chevronX = area.ex() - 9F;
        float chevronY = area.my();
        int chevronColor = UIAnimation.lerpColor(Colors.setA(Colors.WHITE, 0.65F), Colors.WHITE, Math.max(hoverAmount, openAmount));
        MatrixStack matrices = context.batcher.getContext().getMatrices();

        matrices.push();
        matrices.translate(chevronX, chevronY, 0F);
        matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(chevronProgress * 180F), 0F, 0F, 0F);
        context.batcher.icon(Icons.MOVE_DOWN, chevronColor, 0, 0, 0.5F, 0.5F);
        matrices.pop();
    }
}
