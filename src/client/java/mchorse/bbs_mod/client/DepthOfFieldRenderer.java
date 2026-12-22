package mchorse.bbs_mod.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.logging.LogUtils;
import mchorse.bbs_mod.BBSModClient;
import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.camera.clips.misc.DofClip;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.Framebuffer;
import net.minecraft.client.gl.GlUniform;
import net.minecraft.client.gl.PostEffectPass;
import net.minecraft.client.gl.SimpleFramebuffer;
import org.joml.Matrix4f;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;
import org.lwjgl.opengl.GL13;
import org.lwjgl.opengl.GL14;
import org.lwjgl.opengl.GL30;
import org.slf4j.Logger;

/**
 * Depth-of-field post-process renderer driven by {@link DofClip}.
 * Reuses the existing Dual Kawase pyramid ({@code bbs_kawase_down} / {@code bbs_kawase_up})
 * into offscreen targets so {@code main}'s depth attachment is never sampled while bound
 * for writing, then blends sharp and blurred colour by linearized view-space depth.
 *
 * <p>Outside video export, rendering is gated by {@link BBSSettings#depthOfFieldPreview}
 * so editing stays responsive.</p>
 */
public class DepthOfFieldRenderer
{
    private static final Logger LOGGER = LogUtils.getLogger();

    private static final String DOWN_PROGRAM = "bbs_kawase_down";
    private static final String UP_PROGRAM = "bbs_kawase_up";
    private static final String COMPOSITE_PROGRAM = "bbs_dof_composite";

    private static final int MAX_LEVELS = 5;
    private static final int MIN_SIZE = 16;

    private static final float[] OFFSETS = {0.5F, 1.0F, 1.5F, 2.0F, 2.5F, 3.0F};
    private static final float MAX_CLEAN_OFFSET = 1.5F;
    private static final float MIN_OFFSET = 0.25F;

    private static final float[][] SIGMA = {
        {0.96F, 1.44F, 2.01F, 2.61F, 3.14F, 3.71F},
        {2.14F, 3.23F, 4.50F, 5.85F, 7.04F, 8.35F},
        {4.39F, 6.61F, 9.33F, 11.98F, 14.34F, 17.02F},
        {8.83F, 13.31F, 18.95F, 24.10F, 28.75F, 34.08F},
        {17.68F, 26.65F, 38.17F, 48.27F, 57.48F, 68.07F},
    };

    private static final int IDLE_RELEASE_FRAMES = 120;

    private static Framebuffer mainRef;
    private static Framebuffer sharpBuffer;
    private static Framebuffer blurBuffer;
    private static Framebuffer depthBuffer;
    /** chain[0] is sharpBuffer for down[0], chain[1..levels] are downsampled targets. */
    private static Framebuffer[] chain;
    private static PostEffectPass[] downPasses;
    private static PostEffectPass[] upPasses;
    private static GlUniform[] downOffsetUniforms;
    private static GlUniform[] upOffsetUniforms;
    private static PostEffectPass compositePass;
    private static GlUniform focusDepthUniform;
    private static GlUniform rangeUniform;
    private static GlUniform fadeSizeUniform;
    private static GlUniform blurForegroundUniform;
    private static GlUniform nearUniform;
    private static GlUniform farUniform;
    private static final Matrix4f orthoMatrix = new Matrix4f();

    private static int levels;
    private static int width;
    private static int height;
    private static int idleFrames;
    private static boolean broken;

    private static float nearPlane = 0.05F;
    private static float farPlane = 256F;
    private static boolean perspective = true;

    public static void captureProjection(Matrix4f projection)
    {
        if (projection == null)
        {
            return;
        }

        if (Math.abs(projection.m33()) > 0.0001F)
        {
            perspective = false;

            return;
        }

        float m22 = projection.m22();
        float m32 = projection.m32();
        float nearDenom = m22 - 1.0F;
        float farDenom = m22 + 1.0F;

        if (Math.abs(nearDenom) < 0.00001F || Math.abs(farDenom) < 0.00001F)
        {
            perspective = false;

            return;
        }

        float computedNear = m32 / nearDenom;
        float computedFar = m32 / farDenom;

        if (Float.isFinite(computedNear) && Float.isFinite(computedFar) && computedNear > 0.0F && computedFar > computedNear)
        {
            nearPlane = Math.max(0.01F, computedNear);
            farPlane = Math.max(nearPlane + 0.1F, computedFar);
            perspective = true;
        }
    }

    public static boolean isRenderingEnabled()
    {
        if (BBSModClient.getVideoRecorder().isRecording())
        {
            return true;
        }

        return BBSSettings.depthOfFieldPreview != null && BBSSettings.depthOfFieldPreview.get();
    }

    public static void apply(DofClip.DofState state)
    {
        if (broken)
        {
            return;
        }

        if (!isRenderingEnabled())
        {
            if (compositePass != null)
            {
                close();
            }

            idleFrames = 0;

            return;
        }

        if (state == null || !state.active || state.blurSize <= 0.001F || !perspective)
        {
            if (compositePass != null)
            {
                idleFrames += 1;

                if (idleFrames >= IDLE_RELEASE_FRAMES)
                {
                    close();
                    idleFrames = 0;
                }
            }

            return;
        }

        idleFrames = 0;

        MinecraftClient mc = MinecraftClient.getInstance();
        Framebuffer main = mc.getFramebuffer();

        if (main == null || main.getDepthAttachment() <= 0 || main.textureWidth < MIN_SIZE * 2 || main.textureHeight < MIN_SIZE * 2)
        {
            return;
        }

        if (mainRef != main || main.textureWidth != width || main.textureHeight != height || compositePass == null)
        {
            if (!rebuild(mc, main))
            {
                main.beginWrite(true);

                return;
            }
        }

        int prevReadFbo = GL30.glGetInteger(GL30.GL_READ_FRAMEBUFFER_BINDING);
        int prevDrawFbo = GL30.glGetInteger(GL30.GL_DRAW_FRAMEBUFFER_BINDING);
        int prevDepthFunc = GL11.glGetInteger(GL11.GL_DEPTH_FUNC);
        boolean prevDepthTest = GL11.glIsEnabled(GL11.GL_DEPTH_TEST);
        boolean prevDepthMask = GL11.glGetBoolean(GL11.GL_DEPTH_WRITEMASK);
        int prevMainFilter = main.texFilter;

        try
        {
            copyMainBuffers(main);

            RenderSystem.disableDepthTest();
            RenderSystem.depthMask(false);
            RenderSystem.disableBlend();

            float radius = Math.max(0.5F, state.blurSize);
            float targetSigma = (float) Math.sqrt(radius * (radius + 1.0F) / 3.0D);
            int passCount = pickLevels(targetSigma);
            float offset = pickOffset(passCount, targetSigma);

            for (int i = 0; i < passCount; i++)
            {
                runKawasePass(downPasses[i], downOffsetUniforms[i], offset);
            }

            for (int i = passCount - 1; i >= 0; i--)
            {
                runKawasePass(upPasses[i], upOffsetUniforms[i], offset);
            }

            runCompositePass(state);
        }
        finally
        {
            GL30.glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, prevReadFbo);
            GL30.glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, prevDrawFbo);

            if (main.texFilter != prevMainFilter)
            {
                main.setTexFilter(prevMainFilter);
            }

            main.beginWrite(true);
            RenderSystem.depthMask(prevDepthMask);
            RenderSystem.depthFunc(prevDepthFunc);

            if (prevDepthTest)
            {
                RenderSystem.enableDepthTest();
            }
            else
            {
                RenderSystem.disableDepthTest();
            }

            RenderSystem.enableBlend();
            RenderSystem.defaultBlendFunc();
            RenderSystem.activeTexture(GL13.GL_TEXTURE0);
        }
    }

    private static void copyMainBuffers(Framebuffer main)
    {
        int w = main.textureWidth;
        int h = main.textureHeight;

        GL30.glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, main.fbo);
        GL30.glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, sharpBuffer.fbo);
        GL30.glBlitFramebuffer(0, 0, w, h, 0, 0, w, h, GL11.GL_COLOR_BUFFER_BIT, GL11.GL_NEAREST);

        GL30.glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, depthBuffer.fbo);
        GL30.glBlitFramebuffer(0, 0, w, h, 0, 0, w, h, GL11.GL_DEPTH_BUFFER_BIT, GL11.GL_NEAREST);
    }

    private static void configureDepthTexture(Framebuffer buffer)
    {
        int depthTexId = buffer.getDepthAttachment();

        RenderSystem.bindTexture(depthTexId);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL14.GL_TEXTURE_COMPARE_MODE, GL11.GL_NONE);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_NEAREST);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_NEAREST);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_S, GL12.GL_CLAMP_TO_EDGE);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_T, GL12.GL_CLAMP_TO_EDGE);
    }

    private static void runKawasePass(PostEffectPass pass, GlUniform offsetUniform, float offset)
    {
        if (offsetUniform != null)
        {
            offsetUniform.set(offset);
        }

        pass.render(0F);
    }

    private static void runCompositePass(DofClip.DofState state)
    {
        setUniform(focusDepthUniform, state.focusDistance);
        setUniform(rangeUniform, state.range);
        setUniform(fadeSizeUniform, state.fadeSize);
        setUniform(blurForegroundUniform, state.blurForeground ? 1.0F : 0.0F);
        setUniform(nearUniform, nearPlane);
        setUniform(farUniform, farPlane);

        compositePass.render(0F);
    }

    private static void setUniform(GlUniform uniform, float value)
    {
        if (uniform != null)
        {
            uniform.set(value);
        }
    }

    private static int pickLevels(float target)
    {
        for (int n = 1; n < levels; n++)
        {
            if (sigma(n, MAX_CLEAN_OFFSET) >= target)
            {
                return n;
            }
        }

        return levels;
    }

    private static float pickOffset(int n, float target)
    {
        float[] row = SIGMA[n - 1];
        int last = OFFSETS.length - 1;
        int i = 0;

        while (i < last - 1 && row[i + 1] < target)
        {
            i++;
        }

        float t = (target - row[i]) / (row[i + 1] - row[i]);
        float offset = OFFSETS[i] + t * (OFFSETS[i + 1] - OFFSETS[i]);

        return Math.max(MIN_OFFSET, Math.min(OFFSETS[last], offset));
    }

    private static float sigma(int n, float offset)
    {
        float[] row = SIGMA[n - 1];

        for (int i = 0; i < OFFSETS.length - 1; i++)
        {
            if (offset <= OFFSETS[i + 1])
            {
                float t = (offset - OFFSETS[i]) / (OFFSETS[i + 1] - OFFSETS[i]);

                return row[i] + t * (row[i + 1] - row[i]);
            }
        }

        return row[row.length - 1];
    }

    private static boolean rebuild(MinecraftClient mc, Framebuffer main)
    {
        close();

        try
        {
            int w = main.textureWidth;
            int h = main.textureHeight;
            int count = 0;

            while (count < MAX_LEVELS && w / 2 >= MIN_SIZE && h / 2 >= MIN_SIZE)
            {
                w /= 2;
                h /= 2;
                count++;
            }

            if (count == 0)
            {
                return false;
            }

            mainRef = main;
            width = main.textureWidth;
            height = main.textureHeight;
            levels = count;

            sharpBuffer = new SimpleFramebuffer(width, height, false, MinecraftClient.IS_SYSTEM_MAC);
            sharpBuffer.setTexFilter(GL11.GL_LINEAR);

            blurBuffer = new SimpleFramebuffer(width, height, false, MinecraftClient.IS_SYSTEM_MAC);
            blurBuffer.setTexFilter(GL11.GL_LINEAR);

            depthBuffer = new SimpleFramebuffer(width, height, true, MinecraftClient.IS_SYSTEM_MAC);
            configureDepthTexture(depthBuffer);

            chain = new Framebuffer[count + 1];
            downPasses = new PostEffectPass[count];
            upPasses = new PostEffectPass[count];
            downOffsetUniforms = new GlUniform[count];
            upOffsetUniforms = new GlUniform[count];
            chain[0] = sharpBuffer;

            w = width;
            h = height;

            for (int i = 1; i <= count; i++)
            {
                w /= 2;
                h /= 2;

                Framebuffer target = new SimpleFramebuffer(w, h, false, MinecraftClient.IS_SYSTEM_MAC);

                target.setTexFilter(GL11.GL_LINEAR);
                chain[i] = target;
            }

            for (int i = 0; i < count; i++)
            {
                Framebuffer upOutput = i == 0 ? blurBuffer : chain[i];

                downPasses[i] = createPass(mc, DOWN_PROGRAM, chain[i], chain[i + 1]);
                upPasses[i] = createPass(mc, UP_PROGRAM, chain[i + 1], upOutput);
                downOffsetUniforms[i] = downPasses[i].getProgram().getUniformByName("Offset");
                upOffsetUniforms[i] = upPasses[i].getProgram().getUniformByName("Offset");
            }

            compositePass = createPass(mc, COMPOSITE_PROGRAM, sharpBuffer, main);
            compositePass.addAuxTarget("BlurSampler", () -> blurBuffer.getColorAttachment(), width, height);
            compositePass.addAuxTarget("DepthSampler", () -> depthBuffer.getDepthAttachment(), width, height);
            focusDepthUniform = compositePass.getProgram().getUniformByName("FocusDepth");
            rangeUniform = compositePass.getProgram().getUniformByName("Range");
            fadeSizeUniform = compositePass.getProgram().getUniformByName("FadeSize");
            blurForegroundUniform = compositePass.getProgram().getUniformByName("BlurForeground");
            nearUniform = compositePass.getProgram().getUniformByName("Near");
            farUniform = compositePass.getProgram().getUniformByName("Far");

            return true;
        }
        catch (Exception e)
        {
            LOGGER.error("Failed to initialize depth-of-field post-process shaders", e);

            close();
            broken = true;

            return false;
        }
    }

    private static PostEffectPass createPass(MinecraftClient mc, String program, Framebuffer input, Framebuffer output) throws Exception
    {
        PostEffectPass pass = new PostEffectPass(mc.getResourceManager(), program, input, output, true);

        orthoMatrix.setOrtho(0F, output.textureWidth, 0F, output.textureHeight, 0.1F, 1000F);
        pass.setProjectionMatrix(orthoMatrix);

        return pass;
    }

    private static void close()
    {
        if (compositePass != null)
        {
            compositePass.close();
            compositePass = null;
        }

        if (downPasses != null)
        {
            for (int i = 0; i < downPasses.length; i++)
            {
                if (downPasses[i] != null) downPasses[i].close();
                if (upPasses[i] != null) upPasses[i].close();
            }
        }

        if (chain != null)
        {
            for (int i = 1; i < chain.length; i++)
            {
                if (chain[i] != null) chain[i].delete();
            }
        }

        if (sharpBuffer != null)
        {
            sharpBuffer.delete();
            sharpBuffer = null;
        }

        if (blurBuffer != null)
        {
            blurBuffer.delete();
            blurBuffer = null;
        }

        if (depthBuffer != null)
        {
            depthBuffer.delete();
            depthBuffer = null;
        }

        mainRef = null;
        chain = null;
        downPasses = null;
        upPasses = null;
        downOffsetUniforms = null;
        upOffsetUniforms = null;
        focusDepthUniform = null;
        rangeUniform = null;
        fadeSizeUniform = null;
        blurForegroundUniform = null;
        nearUniform = null;
        farUniform = null;
        levels = 0;
        idleFrames = 0;
    }
}
