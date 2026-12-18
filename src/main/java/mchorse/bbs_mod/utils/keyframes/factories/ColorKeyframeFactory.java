package mchorse.bbs_mod.utils.keyframes.factories;

import mchorse.bbs_mod.data.types.BaseType;
import mchorse.bbs_mod.data.types.IntType;
import mchorse.bbs_mod.film.replays.tracks.TrackId;
import mchorse.bbs_mod.utils.MathUtils;
import mchorse.bbs_mod.utils.colors.Color;
import mchorse.bbs_mod.utils.colors.Colors;
import mchorse.bbs_mod.utils.interps.IInterp;
import mchorse.bbs_mod.utils.keyframes.Keyframe;
import mchorse.bbs_mod.utils.keyframes.KeyframeChannel;

public class ColorKeyframeFactory implements IKeyframeFactory<Color>
{
    private Color i = new Color();

    @Override
    public Color fromData(BaseType data)
    {
        if (!data.isNumeric())
        {
            return new Color();
        }

        return Color.rgba(data.asNumeric().intValue());
    }

    @Override
    public BaseType toData(Color value)
    {
        return new IntType(value.getARGBColor());
    }

    @Override
    public Color createEmpty()
    {
        return new Color().set(Colors.WHITE);
    }

    @Override
    public Color copy(Color value)
    {
        return value.copy();
    }

    @Override
    public boolean compareKeyframes(Keyframe<Color> a, Keyframe<Color> b)
    {
        if (isColorOverlayKeyframe(a) || isColorOverlayKeyframe(b))
        {
            return this.compare(this.resolveSingle(a), this.resolveSingle(b));
        }

        return this.compare(a.getValue(), b.getValue());
    }

    @Override
    public Color resolveSingle(Keyframe<Color> keyframe)
    {
        Color result = this.copy(keyframe.getValue());

        if (isColorOverlayKeyframe(keyframe) && !keyframe.isEnabled())
        {
            result.a = 0F;
        }

        return result;
    }

    @Override
    public Color interpolate(Keyframe<Color> preA, Keyframe<Color> a, Keyframe<Color> b, Keyframe<Color> postB, IInterp interpolation, float x)
    {
        if (!isColorOverlayKeyframe(a) && !isColorOverlayKeyframe(b))
        {
            return this.interpolate(preA.getValue(), a.getValue(), b.getValue(), postB.getValue(), interpolation, x);
        }

        boolean aEnabled = a.isEnabled();
        boolean bEnabled = b.isEnabled();

        if (aEnabled && bEnabled)
        {
            return this.interpolate(
                effectiveOverlayColor(preA, a),
                a.getValue(),
                b.getValue(),
                effectiveOverlayColor(postB, b),
                interpolation,
                x
            );
        }

        if (!aEnabled && !bEnabled)
        {
            Color fallback = a.getValue();

            this.i.set(fallback.r, fallback.g, fallback.b, 0F);

            return this.i;
        }

        Keyframe<Color> activeAnchor = aEnabled ? a : b;
        Color aColor = effectiveOverlayColor(a, activeAnchor);
        Color bColor = effectiveOverlayColor(b, activeAnchor);
        Color preAColor = effectiveOverlayColor(preA, activeAnchor);
        Color postBColor = effectiveOverlayColor(postB, activeAnchor);

        return this.interpolate(preAColor, aColor, bColor, postBColor, interpolation, x);
    }

    @Override
    public Color interpolate(Color preA, Color a, Color b, Color postB, IInterp interpolation, float x)
    {
        this.i.r = MathUtils.clamp((float) interpolation.interpolate(IInterp.context.set(preA.r, a.r, b.r, postB.r, x)), 0F, 1F);
        this.i.g = MathUtils.clamp((float) interpolation.interpolate(IInterp.context.set(preA.g, a.g, b.g, postB.g, x)), 0F, 1F);
        this.i.b = MathUtils.clamp((float) interpolation.interpolate(IInterp.context.set(preA.b, a.b, b.b, postB.b, x)), 0F, 1F);
        this.i.a = MathUtils.clamp((float) interpolation.interpolate(IInterp.context.set(preA.a, a.a, b.a, postB.a, x)), 0F, 1F);

        return this.i;
    }

    private static boolean isColorOverlayKeyframe(Keyframe<Color> keyframe)
    {
        if (keyframe == null)
        {
            return false;
        }

        if (keyframe.getParent() instanceof KeyframeChannel<?> channel)
        {
            return TrackId.isColorOverlayChannel(channel.getId());
        }

        return false;
    }

    /**
     * When a color overlay keyframe is disabled, preserve the active neighbour's RGB
     * so fading out/in only animates strength toward/from zero instead of shifting hue.
     */
    private static Color effectiveOverlayColor(Keyframe<Color> target, Keyframe<Color> fallback)
    {
        if (target.isEnabled())
        {
            return target.getValue();
        }

        Color rgbSource = fallback != null && fallback.isEnabled() ? fallback.getValue() : target.getValue();

        return new Color(rgbSource.r, rgbSource.g, rgbSource.b, 0F);
    }
}