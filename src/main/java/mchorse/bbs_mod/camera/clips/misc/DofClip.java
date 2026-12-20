package mchorse.bbs_mod.camera.clips.misc;

import mchorse.bbs_mod.camera.clips.modifiers.EntityClip;
import mchorse.bbs_mod.camera.data.Point;
import mchorse.bbs_mod.camera.data.Position;
import mchorse.bbs_mod.forms.entities.IEntity;
import mchorse.bbs_mod.settings.values.numeric.ValueBoolean;
import mchorse.bbs_mod.utils.MathUtils;
import mchorse.bbs_mod.utils.clips.Clip;
import mchorse.bbs_mod.utils.clips.ClipContext;
import mchorse.bbs_mod.utils.interps.Lerps;
import mchorse.bbs_mod.utils.joml.Matrices;
import mchorse.bbs_mod.utils.keyframes.KeyframeChannel;
import mchorse.bbs_mod.utils.keyframes.KeyframeSegment;
import mchorse.bbs_mod.utils.keyframes.factories.KeyframeFactories;
import org.joml.Vector3f;

import java.util.List;

/**
 * Depth-of-field camera clip modelled after Mine-imator: a sharp focal band
 * ({@code range}) centred at {@code focusDistance}, smoothing over {@code fadeSize}
 * blocks up to {@code blurSize}. Optionally locks {@code focusDistance} onto a
 * film actor using {@link EntityClip}'s selector and offset.
 */
public class DofClip extends EntityClip
{
    public static final double DEFAULT_FOCUS_DISTANCE = 10D;
    public static final double DEFAULT_RANGE = 6D;
    public static final double DEFAULT_FADE_SIZE = 6D;
    public static final double DEFAULT_BLUR_SIZE = 8D;

    private static final String CLIP_DATA_KEY = "dof_data";

    public final KeyframeChannel<Double> focusDistance = new KeyframeChannel<>("focus_distance", KeyframeFactories.DOUBLE);
    public final KeyframeChannel<Double> range = new KeyframeChannel<>("range", KeyframeFactories.DOUBLE);
    public final KeyframeChannel<Double> fadeSize = new KeyframeChannel<>("fade_size", KeyframeFactories.DOUBLE);
    public final KeyframeChannel<Double> blurSize = new KeyframeChannel<>("blur_size", KeyframeFactories.DOUBLE);

    public final ValueBoolean blurForeground = new ValueBoolean("blur_foreground", true);

    public final KeyframeChannel<Double>[] channels;

    public static DofState getState(ClipContext context)
    {
        return context.clipData.get(CLIP_DATA_KEY, DofState::new);
    }

    public static DofState peekState(ClipContext context)
    {
        return context.clipData.peek(CLIP_DATA_KEY);
    }

    @SuppressWarnings("unchecked")
    public DofClip()
    {
        super();

        this.channels = new KeyframeChannel[] {
            this.focusDistance,
            this.range,
            this.fadeSize,
            this.blurSize
        };

        for (KeyframeChannel<Double> channel : this.channels)
        {
            this.add(channel);
        }

        this.add(this.blurForeground);

        this.focusDistance.insert(0F, DEFAULT_FOCUS_DISTANCE);
        this.range.insert(0F, DEFAULT_RANGE);
        this.fadeSize.insert(0F, DEFAULT_FADE_SIZE);
        this.blurSize.insert(0F, DEFAULT_BLUR_SIZE);
    }

    @Override
    protected void applyClip(ClipContext context, Position position)
    {
        float time = context.relativeTick + context.transition;
        float envelopeFactor = this.envelope.factorEnabled(this.duration.get(), time);
        float resolvedBlurSize = (float) this.evaluateChannel(this.blurSize, time, DEFAULT_BLUR_SIZE) * envelopeFactor;

        DofState state = getState(context);

        if (resolvedBlurSize <= 0.001F)
        {
            state.active = false;
            state.blurSize = 0F;

            return;
        }

        float resolvedFocus = this.resolveFocusDistance(context, position, time);
        float resolvedRange = (float) Math.max(0D, this.evaluateChannel(this.range, time, DEFAULT_RANGE));
        float resolvedFade = (float) Math.max(0.001D, this.evaluateChannel(this.fadeSize, time, DEFAULT_FADE_SIZE));

        state.active = true;
        state.focusDistance = Math.max(0.05F, resolvedFocus);
        state.range = resolvedRange;
        state.fadeSize = resolvedFade;
        state.blurSize = Math.min(30F, resolvedBlurSize);
        state.blurForeground = this.blurForeground.get();
    }

    private float resolveFocusDistance(ClipContext context, Position cameraPosition, float time)
    {
        List<IEntity> entities = this.getEntities(context);

        if (!entities.isEmpty())
        {
            double targetX = 0D;
            double targetY = 0D;
            double targetZ = 0D;
            double count = entities.size();

            for (IEntity entity : entities)
            {
                targetX += Lerps.lerp(entity.getPrevX(), entity.getX(), context.transition) / count;
                targetY += Lerps.lerp(entity.getPrevY(), entity.getY(), context.transition) / count;
                targetZ += Lerps.lerp(entity.getPrevZ(), entity.getZ(), context.transition) / count;
            }

            Point offsetPoint = this.offset.get();
            double deltaX = targetX + offsetPoint.x - cameraPosition.point.x;
            double deltaY = targetY + offsetPoint.y - cameraPosition.point.y;
            double deltaZ = targetZ + offsetPoint.z - cameraPosition.point.z;

            float pitchRad = MathUtils.toRad(cameraPosition.angle.pitch);
            float yawRad = MathUtils.PI - MathUtils.toRad(cameraPosition.angle.yaw);
            Vector3f lookDirection = Matrices.rotation(pitchRad, yawRad);

            double projectedDepth = deltaX * lookDirection.x + deltaY * lookDirection.y + deltaZ * lookDirection.z;

            if (projectedDepth > 0.05D)
            {
                return (float) projectedDepth;
            }
        }

        return (float) this.evaluateChannel(this.focusDistance, time, DEFAULT_FOCUS_DISTANCE);
    }

    private double evaluateChannel(KeyframeChannel<Double> channel, float time, double fallback)
    {
        if (channel.isEmpty())
        {
            return fallback;
        }

        return channel.interpolate(time);
    }

    @Override
    protected void breakDownClip(Clip original, int offset)
    {
        super.breakDownClip(original, offset);

        for (KeyframeChannel<Double> channel : this.channels)
        {
            channel.moveX(-offset);

            KeyframeSegment<Double> segment = channel.find(0);

            if (segment != null)
            {
                while (segment.a != channel.get(0))
                {
                    channel.remove(0);
                }
            }
        }

        DofClip originalDof = (DofClip) original;

        for (KeyframeChannel<Double> channel : originalDof.channels)
        {
            KeyframeSegment<Double> segment = channel.find(offset);

            if (segment != null)
            {
                while (segment.b != channel.get(channel.getKeyframes().size() - 1))
                {
                    channel.remove(channel.getKeyframes().size() - 1);
                }
            }
        }
    }

    @Override
    protected Clip create()
    {
        return new DofClip();
    }

    public static final class DofState
    {
        public boolean active;
        public float focusDistance;
        public float range;
        public float fadeSize;
        public float blurSize;
        public boolean blurForeground;
    }
}
