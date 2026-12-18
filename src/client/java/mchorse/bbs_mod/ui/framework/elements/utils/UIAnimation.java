package mchorse.bbs_mod.ui.framework.elements.utils;

import mchorse.bbs_mod.utils.MathUtils;
import mchorse.bbs_mod.utils.interps.Lerps;
import mchorse.bbs_mod.utils.interps.easings.EasingArgs;
import mchorse.bbs_mod.utils.interps.easings.Easings;
import mchorse.bbs_mod.utils.interps.easings.IEasing;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;

/**
 * Shared animation primitives for UI transitions:
 * smooth exponential hover fading and back-out overshoot transitions
 * matching {@link mchorse.bbs_mod.ui.framework.elements.buttons.UIToggle}.
 */
public final class UIAnimation
{
    public static final long DEFAULT_OVERSHOOT_DURATION_NANOS = 240_000_000L;
    public static final long DROPDOWN_OPEN_DURATION_NANOS = 220_000_000L;
    public static final long DROPDOWN_CLOSE_DURATION_NANOS = 140_000_000L;
    public static final float DEFAULT_HOVER_SPEED = 14F;

    private static final float MAX_DELTA_SECONDS = 0.1F;
    private static final float SETTLE_EPSILON = 0.002F;

    public static final IEasing BACK_OUT_EASING = Easings.out(Easings.BACK);
    public static final EasingArgs BACK_OUT_ARGS = createBackOutArgs(2.0D);
    public static final EasingArgs TAB_BACK_OUT_ARGS = createBackOutArgs(2.2D);
    public static final EasingArgs DROPDOWN_BACK_OUT_ARGS = createBackOutArgs(2.05D);
    public static final IEasing CUBIC_OUT_EASING = Easings.out(Easings.CUBIC);
    public static final EasingArgs EMPTY_ARGS = new EasingArgs();

    private static EasingArgs createBackOutArgs(double c1)
    {
        EasingArgs args = new EasingArgs();

        /* Standard BACK easing uses c1 = 1.70158 (~10% overshoot).
         * Adding the delta raises c1 to the desired overshoot strength. */
        args.v1 = c1 - 1.70158D;

        return args;
    }

    private UIAnimation()
    {}

    /**
     * Frame-rate independent smooth exponential approach toward {@code target}.
     */
    public static float approach(float current, float target, float deltaSeconds, float speed)
    {
        float clampedDelta = MathUtils.clamp(deltaSeconds, 0F, MAX_DELTA_SECONDS);

        if (clampedDelta <= 0F)
        {
            return current;
        }

        float factor = 1F - (float) Math.exp(-clampedDelta * speed);
        float next = current + (target - current) * factor;

        if (Math.abs(target - next) <= SETTLE_EPSILON)
        {
            return target;
        }

        return next;
    }

    /**
     * Allocation-free ARGB linear interpolation.
     */
    public static int lerpColor(int a, int b, float t)
    {
        float clamped = MathUtils.clamp(t, 0F, 1F);

        if (clamped <= 0F)
        {
            return a;
        }

        if (clamped >= 1F)
        {
            return b;
        }

        int aa = (a >>> 24) & 0xFF;
        int ar = (a >>> 16) & 0xFF;
        int ag = (a >>> 8) & 0xFF;
        int ab = a & 0xFF;

        int ba = (b >>> 24) & 0xFF;
        int br = (b >>> 16) & 0xFF;
        int bg = (b >>> 8) & 0xFF;
        int bb = b & 0xFF;

        int ra = Math.round(aa + (ba - aa) * clamped);
        int rr = Math.round(ar + (br - ar) * clamped);
        int rg = Math.round(ag + (bg - ag) * clamped);
        int rb = Math.round(ab + (bb - ab) * clamped);

        return (ra << 24) | (rr << 16) | (rg << 8) | rb;
    }

    /**
     * Multiply a color's RGB channels without allocating.
     */
    public static int mulRGB(int color, float factor)
    {
        int a = (color >>> 24) & 0xFF;
        int r = Math.round(MathUtils.clamp(((color >>> 16) & 0xFF) * factor, 0F, 255F));
        int g = Math.round(MathUtils.clamp(((color >>> 8) & 0xFF) * factor, 0F, 255F));
        int b = Math.round(MathUtils.clamp((color & 0xFF) * factor, 0F, 255F));

        return (a << 24) | (r << 16) | (g << 8) | b;
    }

    /**
     * Smoothly interpolated hover/lit state backed by {@link System#nanoTime()}.
     */
    public static class SmoothFloat
    {
        private float value;
        private float speed;
        private long lastNanos;

        public SmoothFloat()
        {
            this(0F, DEFAULT_HOVER_SPEED);
        }

        public SmoothFloat(float initialValue)
        {
            this(initialValue, DEFAULT_HOVER_SPEED);
        }

        public SmoothFloat(float initialValue, float speed)
        {
            this.value = initialValue;
            this.speed = speed;
            this.lastNanos = 0L;
        }

        public float update(boolean active)
        {
            return this.update(active ? 1F : 0F);
        }

        public float update(float target)
        {
            long nowNanos = System.nanoTime();

            if (this.lastNanos == 0L)
            {
                this.lastNanos = nowNanos;

                return this.value;
            }

            long elapsedNanos = nowNanos - this.lastNanos;
            this.lastNanos = nowNanos;

            float deltaSeconds = elapsedNanos / 1_000_000_000F;
            this.value = approach(this.value, target, deltaSeconds, this.speed);

            return this.value;
        }

        public float get()
        {
            return this.value;
        }

        public void snap(float value)
        {
            this.value = value;
            this.lastNanos = System.nanoTime();
        }
    }

    /**
     * Overshoot (back-out) transition between float values.
     * Sampling before retargeting keeps mid-flight interruptions seamless.
     */
    public static class OvershootFloat
    {
        private final long durationNanos;
        private final EasingArgs easingArgs;

        private float from;
        private float target;
        private float current;
        private long startNanos;
        private boolean animating;

        public OvershootFloat()
        {
            this(DEFAULT_OVERSHOOT_DURATION_NANOS, BACK_OUT_ARGS);
        }

        public OvershootFloat(long durationNanos, EasingArgs easingArgs)
        {
            this.durationNanos = durationNanos;
            this.easingArgs = easingArgs;
        }

        public void snap(float value)
        {
            this.from = value;
            this.target = value;
            this.current = value;
            this.startNanos = 0L;
            this.animating = false;
        }

        public void setTarget(float target)
        {
            if (Math.abs(this.target - target) <= SETTLE_EPSILON && !this.animating)
            {
                return;
            }

            if (Math.abs(this.target - target) <= SETTLE_EPSILON)
            {
                return;
            }

            long nowNanos = System.nanoTime();
            float sampled = this.sample(nowNanos);

            this.from = sampled;
            this.target = target;
            this.current = sampled;
            this.startNanos = nowNanos;
            this.animating = true;
        }

        public void start(float from, float target)
        {
            this.from = from;
            this.target = target;
            this.current = from;
            this.startNanos = System.nanoTime();
            this.animating = true;
        }

        public float getTarget()
        {
            return this.target;
        }

        public boolean isAnimating()
        {
            return this.animating;
        }

        public float sample()
        {
            return this.sample(System.nanoTime());
        }

        public float sample(long nowNanos)
        {
            if (!this.animating)
            {
                return this.current;
            }

            long elapsedNanos = nowNanos - this.startNanos;

            if (elapsedNanos <= 0L)
            {
                return this.from;
            }

            if (elapsedNanos >= this.durationNanos)
            {
                this.animating = false;
                this.current = this.target;

                return this.current;
            }

            double fraction = (double) elapsedNanos / (double) this.durationNanos;
            float eased = (float) BACK_OUT_EASING.calculate(this.easingArgs, fraction);
            float value = Lerps.lerp(this.from, this.target, eased);

            this.current = value;

            return value;
        }
    }

    /**
     * Tracks smooth per-item hover values for virtualized/stateless lists and grids.
     * Settled zero entries are pruned every frame so memory stays proportional to active animations.
     */
    public static class FloatStateMap<K>
    {
        private final Map<K, Float> values = new HashMap<>();
        private final float speed;
        private long lastNanos;
        private float frameDeltaSeconds;

        public FloatStateMap()
        {
            this(DEFAULT_HOVER_SPEED);
        }

        public FloatStateMap(float speed)
        {
            this.speed = speed;
        }

        public void beginFrame()
        {
            long nowNanos = System.nanoTime();

            if (this.lastNanos == 0L)
            {
                this.lastNanos = nowNanos;
                this.frameDeltaSeconds = 0F;

                return;
            }

            long elapsedNanos = nowNanos - this.lastNanos;
            this.lastNanos = nowNanos;
            this.frameDeltaSeconds = MathUtils.clamp(elapsedNanos / 1_000_000_000F, 0F, MAX_DELTA_SECONDS);
        }

        public float update(K key, boolean active)
        {
            float target = active ? 1F : 0F;
            Float stored = this.values.get(key);
            float current = stored == null ? 0F : stored;

            if (current == target)
            {
                return target;
            }

            float next = approach(current, target, this.frameDeltaSeconds, this.speed);

            if (next <= SETTLE_EPSILON && !active)
            {
                this.values.remove(key);

                return 0F;
            }

            this.values.put(key, next);

            return next;
        }

        public float get(K key)
        {
            Float stored = this.values.get(key);

            return stored == null ? 0F : stored;
        }

        public void fadeOutMissing(java.util.function.Predicate<K> seenThisFrame)
        {
            Iterator<Map.Entry<K, Float>> iterator = this.values.entrySet().iterator();

            while (iterator.hasNext())
            {
                Map.Entry<K, Float> entry = iterator.next();

                if (!seenThisFrame.test(entry.getKey()))
                {
                    float next = approach(entry.getValue(), 0F, this.frameDeltaSeconds, this.speed);

                    if (next <= SETTLE_EPSILON)
                    {
                        iterator.remove();
                    }
                    else
                    {
                        entry.setValue(next);
                    }
                }
            }
        }

        public void clear()
        {
            this.values.clear();
        }
    }
}
