package mchorse.bbs_mod.ui.framework.elements.buttons;

import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.utils.FontRenderer;
import mchorse.bbs_mod.ui.framework.elements.utils.ITextColoring;
import mchorse.bbs_mod.ui.framework.elements.utils.UIAnimation;
import mchorse.bbs_mod.ui.utils.icons.Icons;
import mchorse.bbs_mod.utils.MathUtils;
import mchorse.bbs_mod.utils.colors.Colors;
import mchorse.bbs_mod.utils.interps.Lerps;
import mchorse.bbs_mod.utils.interps.easings.EasingArgs;
import mchorse.bbs_mod.utils.interps.easings.Easings;
import mchorse.bbs_mod.utils.interps.easings.IEasing;

import java.util.function.Consumer;

public class UIToggle extends UIClickable<UIToggle> implements ITextColoring
{
    public IKey label;
    public int color = Colors.WHITE;
    public boolean textShadow = true;
    private boolean value;

    private float animationFrom;
    private float animationTarget;
    private float visualProgress;
    private long animationStartNanos;
    private boolean animating;
    private final UIAnimation.SmoothFloat hoverAnimation = new UIAnimation.SmoothFloat();

    public UIToggle(IKey label, Consumer<UIToggle> callback)
    {
        this(label, false, callback);
    }

    public UIToggle(IKey label, boolean value, Consumer<UIToggle> callback)
    {
        super(callback);

        this.label = label;
        this.value = value;
        this.snapAnimation(value);
        this.h(14);
    }

    @Override
    public void setColor(int color, boolean shadow)
    {
        this.color(color, shadow);
    }

    public UIToggle label(IKey label)
    {
        this.label = label;

        return this;
    }

    public UIToggle setValue(boolean value)
    {
        if (this.value == value)
        {
            return this;
        }

        this.value = value;
        this.snapAnimation(value);

        return this;
    }

    public UIToggle color(int color)
    {
        return this.color(color, true);
    }

    public UIToggle color(int color, boolean textShadow)
    {
        this.color = color;
        this.textShadow = textShadow;

        return this;
    }

    public boolean getValue()
    {
        return this.value;
    }

    @Override
    protected void click(int mouseWheel)
    {
        long nowNanos = System.nanoTime();
        float currentProgress = this.sampleAnimation(nowNanos);

        this.value = !this.value;
        this.startAnimation(currentProgress, this.value, nowNanos);

        super.click(mouseWheel);
    }

    @Override
    protected UIToggle get()
    {
        return this;
    }

    private void snapAnimation(boolean targetValue)
    {
        float settledProgress = targetValue ? 1F : 0F;

        this.animationFrom = settledProgress;
        this.animationTarget = settledProgress;
        this.visualProgress = settledProgress;
        this.animationStartNanos = 0L;
        this.animating = false;
    }

    private void startAnimation(float fromProgress, boolean targetValue, long nowNanos)
    {
        this.animationFrom = fromProgress;
        this.animationTarget = targetValue ? 1F : 0F;
        this.visualProgress = fromProgress;
        this.animationStartNanos = nowNanos;
        this.animating = true;
    }

    private float sampleAnimation(long nowNanos)
    {
        if (!this.animating)
        {
            return this.visualProgress;
        }

        long elapsedNanos = nowNanos - this.animationStartNanos;

        if (elapsedNanos <= 0L)
        {
            return this.animationFrom;
        }

        if (elapsedNanos >= ANIMATION_DURATION_NANOS)
        {
            this.animating = false;
            this.visualProgress = this.animationTarget;

            return this.visualProgress;
        }

        double fraction = (double) elapsedNanos / (double) ANIMATION_DURATION_NANOS;
        float eased = (float) BACK_OUT_EASING.calculate(BACK_OUT_ARGS, fraction);
        float progress = Lerps.lerp(this.animationFrom, this.animationTarget, eased);

        this.visualProgress = progress;

        return progress;
    }

    private static final int TRACK_W = 20;
    private static final int TRACK_H = 8;
    private static final int KNOB = 10;

    private static final long ANIMATION_DURATION_NANOS = 220_000_000L;
    private static final IEasing BACK_OUT_EASING = Easings.out(Easings.BACK);
    private static final EasingArgs BACK_OUT_ARGS = createBackOutArgs();

    private static EasingArgs createBackOutArgs()
    {
        EasingArgs args = new EasingArgs();

        /* Standard BACK uses c1 = 1.70158 (10% overshoot). Adding ~0.3 sets
         * c1 = 2.0 (~13.2% overshoot, or ~1.32 px on the 10 px knob travel),
         * keeping the knob inside the widget's 2 px right margin. */
        args.v1 = 2.0D - 1.70158D;

        return args;
    }

    /** Neutral, a touch below the brightest thing the interface draws. */
    private static final int KNOB_COLOR = 0xffc4c4c4;

    @Override
    protected void renderSkin(UIContext context)
    {
        FontRenderer font = context.batcher.getFont();
        String label = font.limitToWidth(this.label.get(), this.area.w - TRACK_W - 6);

        context.batcher.text(label, this.area.x, this.area.my(font.getHeight()), this.color, this.textShadow);

        int my = this.area.my();
        int trackRight = this.area.ex() - 2;
        int trackLeft = trackRight - TRACK_W;

        float progress = this.sampleAnimation(System.nanoTime());
        float colorProgress = MathUtils.clamp(progress, 0F, 1F);

        /* The knob is centred and taller than the track; the track sits flush
         * with the knob's bottom edge, so the knob rises out of it upwards */
        float knobLeft = trackLeft + (TRACK_W - KNOB) * progress;
        int knobTop = my - KNOB / 2;
        int trackBottom = knobTop + KNOB;
        int trackTop = trackBottom - TRACK_H;

        /* No outline at all: off is a well in the surface ramp, on is the accent,
         * and the knob is light enough to stand on either without being drawn
         * around. */
        int offTrackColor = BBSSettings.deepSurface();
        int onTrackColor = Colors.A100 | BBSSettings.primaryColor.get();
        int trackFill = UIAnimation.lerpColor(offTrackColor, onTrackColor, colorProgress);

        context.batcher.box(trackLeft, trackTop, trackRight, trackBottom, trackFill);

        float hoverAmount = this.hoverAnimation.update(this.hover && this.isEnabled());
        int knobColor = UIAnimation.lerpColor(KNOB_COLOR, Colors.WHITE, 0.2F * hoverAmount);

        context.batcher.surfaceBox(knobLeft, knobTop, knobLeft + KNOB, knobTop + KNOB, knobColor, true, false);

        if (!this.isEnabled())
        {
            context.batcher.box(knobLeft, knobTop, knobLeft + KNOB, knobTop + KNOB, Colors.A50);
            context.batcher.outlinedIcon(Icons.LOCKED, trackLeft + TRACK_W / 2, my, 0.5F, 0.5F);
        }
    }
}