package mchorse.bbs_mod.utils.keyframes;

import mchorse.bbs_mod.data.types.MapType;
import mchorse.bbs_mod.film.replays.tracks.TrackId;
import mchorse.bbs_mod.utils.colors.Color;
import mchorse.bbs_mod.utils.interps.IInterp;
import mchorse.bbs_mod.utils.interps.Interpolations;
import mchorse.bbs_mod.utils.keyframes.factories.KeyframeFactories;

/** Standalone checks for color overlay keyframe enabled toggle; run main with test runtime classpath. */
public class ColorOverlayEnabledTest
{
    private static final float EPS = 1e-4F;
    private static int checks;

    public static void main(String[] args)
    {
        testChannelDetection();
        testSerializationAndCompatibility();
        testFadeOutAndInWithoutHueShift();
        testTwoDisabledKeysStayOff();
        testRegularColorChannelIgnoresEnabledFlag();
        testLoopSeamIntoDisabledOverlayKeyframe();
        testCompareKeyframesAccountsForEnabledFlag();

        System.out.println("PASS: " + checks + " checks");
    }

    private static void testChannelDetection()
    {
        check(TrackId.isColorOverlayChannel("color_overlay"), "root color_overlay");
        check(TrackId.isColorOverlayChannel("0/color_overlay"), "child form color_overlay");
        check(TrackId.isColorOverlayChannel("0/1/color_overlay"), "nested form color_overlay");
        check(TrackId.isColorOverlayChannel("materials.Head.color_overlay"), "material color_overlay");
        check(TrackId.isColorOverlayChannel("0/materials.Material.001.color_overlay"), "material with dot color_overlay");
        check(TrackId.isColorOverlayChannel("materials.*.color_overlay"), "default material color_overlay");

        check(!TrackId.isColorOverlayChannel("color"), "root color excluded");
        check(!TrackId.isColorOverlayChannel("0/color"), "child color excluded");
        check(!TrackId.isColorOverlayChannel("materials.Head.color"), "material color excluded");
        check(!TrackId.isColorOverlayChannel("pose.bones.color_overlay"), "bone named color_overlay excluded");
        check(!TrackId.isColorOverlayChannel(""), "empty id excluded");
        check(!TrackId.isColorOverlayChannel(null), "null id excluded");
    }

    private static void testSerializationAndCompatibility()
    {
        KeyframeChannel<Color> channel = new KeyframeChannel<>("color_overlay", KeyframeFactories.COLOR);
        int index = channel.insert(0F, new Color(1F, 0.2F, 0.1F, 0.8F));
        Keyframe<Color> keyframe = channel.get(index);

        check(keyframe.isEnabled(), "keyframe enabled defaults to true");

        MapType defaultData = keyframe.toData().asMap();
        check(!defaultData.has("enabled"), "enabled=true is omitted from serialized data");

        int initialHash = keyframe.contentHash();
        keyframe.setEnabled(false);
        check(!keyframe.isEnabled(), "setEnabled(false) updates state");
        check(initialHash != keyframe.contentHash(), "contentHash changes with enabled flag");

        MapType disabledData = keyframe.toData().asMap();
        check(disabledData.has("enabled") && !disabledData.getBool("enabled"), "enabled=false is serialized");

        Keyframe<Color> restored = new Keyframe<>("kf", KeyframeFactories.COLOR);
        restored.fromData(disabledData);
        check(!restored.isEnabled(), "fromData restores enabled=false");
        check(keyframe.equals(restored), "equals compares enabled flag");

        Keyframe<Color> legacy = new Keyframe<>("kf", KeyframeFactories.COLOR);
        legacy.fromData(defaultData);
        check(legacy.isEnabled(), "legacy data without enabled defaults to true");

        Keyframe<Color> copied = new Keyframe<>("kf", KeyframeFactories.COLOR);
        copied.copy(keyframe);
        check(!copied.isEnabled(), "copy preserves enabled=false");

        Keyframe<Color> extraTarget = new Keyframe<>("kf", KeyframeFactories.COLOR, 10F, new Color(1F, 1F, 1F, 1F));
        extraTarget.copyOverExtra(keyframe);
        check(extraTarget.isEnabled(), "copyOverExtra does not copy enabled=false");
    }

    private static void testFadeOutAndInWithoutHueShift()
    {
        KeyframeChannel<Color> channel = new KeyframeChannel<>("0/materials.Material.001.color_overlay", KeyframeFactories.COLOR);
        int i0 = channel.insert(0F, new Color(1F, 0F, 0F, 1F));
        int i1 = channel.insert(20F, new Color(0F, 1F, 0F, 1F));
        Keyframe<Color> k0 = channel.get(i0);
        Keyframe<Color> k1 = channel.get(i1);
        k1.setEnabled(false);

        for (IInterp interp : new IInterp[] {Interpolations.LINEAR, Interpolations.QUAD_IN, Interpolations.CUBIC_OUT})
        {
            k0.getInterpolation().setInterp(interp);
            float expectedAlpha = interp.interpolate(1F, 0F, 0.25F);
            Color value = channel.interpolate(5F);

            near(value.r, 1F, "fade out keeps active R for " + interp.getKey());
            near(value.g, 0F, "fade out keeps active G for " + interp.getKey());
            near(value.b, 0F, "fade out keeps active B for " + interp.getKey());
            near(value.a, expectedAlpha, "fade out alpha follows " + interp.getKey());
        }

        k0.getInterpolation().setInterp(Interpolations.CONST);
        Color held = channel.interpolate(10F);
        near(held.a, 1F, "const holds active overlay before disabled key");
        Color atDisabled = channel.interpolate(20F);
        near(atDisabled.a, 0F, "at disabled key alpha is zero");
        near(atDisabled.r, 0F, "at disabled key original R preserved");
        near(atDisabled.g, 1F, "at disabled key original G preserved");

        k0.setEnabled(false);
        k1.setEnabled(true);
        k0.getInterpolation().setInterp(Interpolations.QUAD_IN);
        Color fadingIn = channel.interpolate(10F);
        near(fadingIn.r, 0F, "fade in uses destination R");
        near(fadingIn.g, 1F, "fade in uses destination G");
        near(fadingIn.b, 0F, "fade in uses destination B");
        near(fadingIn.a, Interpolations.QUAD_IN.interpolate(0F, 1F, 0.5F), "fade in alpha follows quad_in");
    }

    private static void testTwoDisabledKeysStayOff()
    {
        KeyframeChannel<Color> channel = new KeyframeChannel<>("color_overlay", KeyframeFactories.COLOR);
        channel.insert(0F, new Color(1F, 0F, 0F, 1F));
        Keyframe<Color> off1 = channel.get(channel.insert(10F, new Color(1F, 0F, 0F, 1F)));
        Keyframe<Color> off2 = channel.get(channel.insert(20F, new Color(1F, 0F, 0F, 1F)));
        channel.insert(30F, new Color(1F, 0F, 0F, 1F));

        off1.setEnabled(false);
        off2.setEnabled(false);
        off1.getInterpolation().setInterp(Interpolations.AUTO);
        near(channel.interpolate(15F).a, 0F, "disabled segment stays at zero under AUTO");

        off1.getInterpolation().setInterp(Interpolations.BACK_IN);
        near(channel.interpolate(15F).a, 0F, "disabled segment stays at zero under BACK_IN");
    }

    private static void testRegularColorChannelIgnoresEnabledFlag()
    {
        KeyframeChannel<Color> channel = new KeyframeChannel<>("color", KeyframeFactories.COLOR);
        Keyframe<Color> single = channel.get(channel.insert(0F, new Color(0.2F, 0.4F, 0.6F, 1F)));
        single.setEnabled(false);

        Color value = channel.interpolate(0F);
        near(value.a, 1F, "regular color channel keeps alpha even when enabled=false");
        near(value.r, 0.2F, "regular color channel keeps R");
    }

    private static void testLoopSeamIntoDisabledOverlayKeyframe()
    {
        KeyframeChannel<Color> channel = new KeyframeChannel<>("color_overlay", KeyframeFactories.COLOR);
        channel.insert(0F, new Color(1F, 0F, 0F, 1F));
        channel.insert(10F, new Color(1F, 0F, 0F, 1F));
        Keyframe<Color> endKey = channel.get(channel.insert(30F, new Color(0F, 0F, 1F, 1F)));
        endKey.setEnabled(false);
        channel.putLoop(new KeyframeLoop("loop1", 0F, 10F, 20F));

        Color value = channel.interpolate(25F);
        near(value.r, 1F, "loop seam fade out keeps active R");
        near(value.b, 0F, "loop seam fade out keeps active B");
        near(value.a, 0.5F, "loop seam fade out interpolates alpha linearly");
    }

    private static void testCompareKeyframesAccountsForEnabledFlag()
    {
        KeyframeChannel<Color> overlayChannel = new KeyframeChannel<>("color_overlay", KeyframeFactories.COLOR);
        Keyframe<Color> onKey = overlayChannel.get(overlayChannel.insert(0F, new Color(1F, 1F, 1F, 1F)));
        Keyframe<Color> offKey = overlayChannel.get(overlayChannel.insert(10F, new Color(1F, 1F, 1F, 1F)));
        Keyframe<Color> offKey2 = overlayChannel.get(overlayChannel.insert(20F, new Color(1F, 1F, 1F, 1F)));
        offKey.setEnabled(false);
        offKey2.setEnabled(false);

        check(!KeyframeFactories.COLOR.compareKeyframes(onKey, offKey), "overlay enabled vs disabled keyframes must not compare equal");
        check(KeyframeFactories.COLOR.compareKeyframes(offKey, offKey2), "overlay disabled keyframes with same color compare equal");

        Keyframe<Color> transparentOnKey = overlayChannel.get(overlayChannel.insert(30F, new Color(1F, 1F, 1F, 0F)));
        check(KeyframeFactories.COLOR.compareKeyframes(offKey, transparentOnKey), "overlay disabled key matches zero-alpha key of same RGB");

        KeyframeChannel<Color> regularChannel = new KeyframeChannel<>("color", KeyframeFactories.COLOR);
        Keyframe<Color> regularOn = regularChannel.get(regularChannel.insert(0F, new Color(1F, 1F, 1F, 1F)));
        Keyframe<Color> regularOff = regularChannel.get(regularChannel.insert(10F, new Color(1F, 1F, 1F, 1F)));
        regularOff.setEnabled(false);

        check(KeyframeFactories.COLOR.compareKeyframes(regularOn, regularOff), "regular color channel ignores enabled flag in comparison");
    }

    private static void check(boolean condition, String message)
    {
        checks++;

        if (!condition)
        {
            throw new AssertionError("FAIL: " + message);
        }
    }

    private static void near(float actual, float expected, String message)
    {
        check(Math.abs(actual - expected) <= EPS, message + " (expected " + expected + ", got " + actual + ")");
    }
}
