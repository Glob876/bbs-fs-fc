package mchorse.bbs_mod.ui.dashboard.textures.skin;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.systems.VertexSorter;
import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.graphics.texture.Texture;
import mchorse.bbs_mod.graphics.window.Window;
import mchorse.bbs_mod.ui.dashboard.textures.skin.SkinCanvas.PaintTool;
import mchorse.bbs_mod.ui.dashboard.textures.skin.SkinCanvas.ToolSettings;
import mchorse.bbs_mod.ui.dashboard.textures.skin.SkinModelDefinition.BoxDef;
import mchorse.bbs_mod.ui.dashboard.textures.skin.SkinModelDefinition.BoxId;
import mchorse.bbs_mod.ui.dashboard.textures.skin.SkinModelDefinition.FaceDir;
import mchorse.bbs_mod.ui.dashboard.textures.skin.SkinModelDefinition.FaceUvRect;
import mchorse.bbs_mod.ui.dashboard.textures.skin.SkinModelDefinition.ModelType;
import mchorse.bbs_mod.ui.dashboard.textures.skin.SkinModelDefinition.Pose;
import mchorse.bbs_mod.ui.dashboard.textures.skin.SkinModelDefinition.RayHit;
import mchorse.bbs_mod.ui.dashboard.textures.skin.SkinModelDefinition.SkinLayerType;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.UIElement;
import mchorse.bbs_mod.ui.utils.UIUtils;
import mchorse.bbs_mod.utils.MathUtils;
import mchorse.bbs_mod.utils.MatrixStackUtils;
import net.minecraft.client.render.BufferBuilder;
import net.minecraft.client.render.BufferRenderer;
import net.minecraft.client.render.BuiltBuffer;
import net.minecraft.client.render.GameRenderer;
import net.minecraft.client.render.Tessellator;
import net.minecraft.client.render.VertexFormat;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.client.util.math.MatrixStack;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector4f;
import org.lwjgl.opengl.GL11;

/**
 * Interactive 3D Minecraft skin viewport rendered inside BBS's UI system.
 *
 * <p>Uses the exact same {@link SkinModelDefinition} geometry and {@link Matrix4f} camera
 * matrices for both rendering and raycast picking, so painting on the model surface stays
 * pixel-accurate in every model type (Classic/Slim) and pose (Stand/Walk/T-Pose).</p>
 */
public class UISkinViewport3D extends UIElement
{
    public interface Host
    {
        SkinCanvas getCanvas();
        ToolSettings getToolSettings();
        PaintTool getEffectiveTool();
        Pose getPose();
        boolean[] getVisibility();
        boolean isShowFloorGrid();
        boolean isShowPixelGrid();
        int getPrimaryColor();
        void pickColor(int colorArgb);
        void onHoverChanged(Integer u, Integer v, BoxId boxId, FaceDir face);
        Integer getHoverU();
        Integer getHoverV();
        void onCanvasModified();
    }

    private static final float DEFAULT_YAW = 0.45F;
    private static final float DEFAULT_PITCH = 0.22F;
    private static final float DEFAULT_DISTANCE = 56.0F;
    private static final float PITCH_LIMIT = (float) (Math.PI * 0.5 - 0.02);
    private static final float MIN_DISTANCE = 14.0F;
    private static final float MAX_DISTANCE = 180.0F;

    private final Host host;

    private float yaw = DEFAULT_YAW;
    private float pitch = DEFAULT_PITCH;
    private float distance = DEFAULT_DISTANCE;
    private final Vector3f target = new Vector3f(0.0F, 16.0F, 0.0F);

    /* Camera navigation state */
    private int cameraDragMode = 0; // 0 = none, 1 = orbit, 2 = pan
    private int lastMouseX;
    private int lastMouseY;

    /* Active 3D paint stroke state */
    private boolean strokeActive = false;
    private int strokeStartU = -1;
    private int strokeStartV = -1;
    private int strokePrevU = -1;
    private int strokePrevV = -1;
    private FaceUvRect strokeLockedFace = null;
    private BoxId strokeBoxId = null;

    public UISkinViewport3D(Host host)
    {
        this.host = host;
    }

    public void resetCamera()
    {
        this.yaw = DEFAULT_YAW;
        this.pitch = DEFAULT_PITCH;
        this.distance = DEFAULT_DISTANCE;
        this.target.set(0.0F, 16.0F, 0.0F);
    }

    private Vector3f getEyePosition()
    {
        float cosPitch = (float) Math.cos(this.pitch);
        float offsetX = (float) (this.distance * cosPitch * Math.sin(this.yaw));
        float offsetY = (float) (this.distance * Math.sin(this.pitch));
        float offsetZ = (float) (this.distance * cosPitch * Math.cos(this.yaw));

        return new Vector3f(this.target.x + offsetX, this.target.y + offsetY, this.target.z + offsetZ);
    }

    private Matrix4f buildViewMatrix()
    {
        return new Matrix4f().lookAt(this.getEyePosition(), this.target, new Vector3f(0.0F, 1.0F, 0.0F));
    }

    private Matrix4f buildProjectionMatrix(float aspect)
    {
        float safeAspect = Math.max(0.05F, aspect);
        float baseFov = (float) Math.toRadians(38.0);
        float fovY = baseFov;

        if (safeAspect < 0.72F)
        {
            double tanHalf = Math.tan(baseFov * 0.5) * (0.72 / safeAspect);
            fovY = (float) Math.min(Math.toRadians(72.0), 2.0 * Math.atan(tanHalf));
        }

        return new Matrix4f().perspective(fovY, safeAspect, 0.5F, 400.0F);
    }

    private RayHit raycastAt(int mouseX, int mouseY, boolean skipTransparentOverlay)
    {
        if (this.area.w <= 0 || this.area.h <= 0)
        {
            return null;
        }

        float nx = ((mouseX - this.area.x) / (float) Math.max(1, this.area.w)) * 2.0F - 1.0F;
        float ny = 1.0F - ((mouseY - this.area.y) / (float) Math.max(1, this.area.h)) * 2.0F;
        float aspect = this.area.w / (float) Math.max(1, this.area.h);

        Matrix4f vp = new Matrix4f(this.buildProjectionMatrix(aspect)).mul(this.buildViewMatrix());
        Matrix4f invVp = vp.invert();

        Vector4f nearClip = new Vector4f(nx, ny, -1.0F, 1.0F);
        Vector4f farClip = new Vector4f(nx, ny, 1.0F, 1.0F);

        invVp.transform(nearClip);
        invVp.transform(farClip);

        Vector3f nearPoint = new Vector3f(nearClip.x / nearClip.w, nearClip.y / nearClip.w, nearClip.z / nearClip.w);
        Vector3f farPoint = new Vector3f(farClip.x / farClip.w, farClip.y / farClip.w, farClip.z / farClip.w);
        Vector3f direction = new Vector3f(farPoint).sub(nearPoint).normalize();

        SkinCanvas canvas = this.host.getCanvas();
        boolean[] visibility = this.host.getVisibility();

        return SkinModelDefinition.raycast(
            nearPoint,
            direction,
            canvas.getModelType(),
            this.host.getPose(),
            visibility,
            canvas,
            skipTransparentOverlay
        );
    }

    private boolean isOverlayAllowedToPaint()
    {
        PaintTool tool = this.host.getEffectiveTool();

        return tool == PaintTool.ERASER || tool == PaintTool.EYEDROPPER || tool == PaintTool.SHADE;
    }

    @Override
    public boolean subMouseClicked(UIContext context)
    {
        if (!this.area.isInside(context))
        {
            return false;
        }

        this.lastMouseX = context.mouseX;
        this.lastMouseY = context.mouseY;

        /* Right mouse button orbits; Middle button or Shift+RMB pans */
        if (context.mouseButton == 2)
        {
            this.cameraDragMode = 2;

            return true;
        }

        if (context.mouseButton == 1)
        {
            this.cameraDragMode = Window.isShiftPressed() ? 2 : 1;

            return true;
        }

        if (context.mouseButton == 0)
        {
            if (Window.isShiftPressed())
            {
                this.cameraDragMode = 2;

                return true;
            }

            PaintTool tool = this.host.getEffectiveTool();
            boolean skipTransparent = this.isOverlayAllowedToPaint();
            RayHit hit = this.raycastAt(context.mouseX, context.mouseY, skipTransparent);

            if (hit == null && !skipTransparent)
            {
                hit = this.raycastAt(context.mouseX, context.mouseY, true);
            }

            if (hit == null)
            {
                this.cameraDragMode = 1;

                return true;
            }

            if (tool == PaintTool.SELECTION)
            {
                this.cameraDragMode = 1;

                return true;
            }

            SkinCanvas canvas = this.host.getCanvas();
            ToolSettings settings = this.host.getToolSettings();
            FaceUvRect hitFace = SkinModelDefinition.getBox(hit.boxId, canvas.getModelType()).faceUv(hit.face);

            if (tool == PaintTool.EYEDROPPER)
            {
                int sampled = canvas.getPixel(hit.u, hit.v);

                if (((sampled >>> 24) & 0xFF) > 0)
                {
                    this.host.pickColor(sampled);
                }

                return true;
            }

            if (tool == PaintTool.BUCKET)
            {
                canvas.applyBucket(hit.u, hit.v, this.host.getPrimaryColor(), settings, hitFace);
                this.host.onCanvasModified();

                return true;
            }

            this.strokeActive = true;
            this.strokeStartU = hit.u;
            this.strokeStartV = hit.v;
            this.strokePrevU = hit.u;
            this.strokePrevV = hit.v;
            this.strokeBoxId = hit.boxId;
            this.strokeLockedFace = settings.lockFace ? hitFace : null;

            if (tool == PaintTool.BRUSH || tool == PaintTool.ERASER || tool == PaintTool.SHADE)
            {
                boolean erase = tool == PaintTool.ERASER;

                canvas.applyBrushDab(hit.u, hit.v, this.host.getPrimaryColor(), settings, this.strokeLockedFace, erase);
                this.host.onCanvasModified();
            }
            else if (tool == PaintTool.LINE)
            {
                canvas.previewLine(hit.u, hit.v, hit.u, hit.v, this.host.getPrimaryColor(), settings, this.strokeLockedFace);
            }
            else if (tool == PaintTool.RECTANGLE)
            {
                canvas.previewRectangle(hit.u, hit.v, hit.u, hit.v, this.host.getPrimaryColor(), settings, this.strokeLockedFace);
            }

            return true;
        }

        return false;
    }

    @Override
    public boolean subMouseReleased(UIContext context)
    {
        this.cameraDragMode = 0;

        if (this.strokeActive)
        {
            SkinCanvas canvas = this.host.getCanvas();
            ToolSettings settings = this.host.getToolSettings();
            PaintTool tool = this.host.getEffectiveTool();

            if (tool == PaintTool.LINE)
            {
                canvas.commitLine(this.strokeStartU, this.strokeStartV, this.strokePrevU, this.strokePrevV,
                    this.host.getPrimaryColor(), settings, this.strokeLockedFace);
            }
            else if (tool == PaintTool.RECTANGLE)
            {
                canvas.commitRectangle(this.strokeStartU, this.strokeStartV, this.strokePrevU, this.strokePrevV,
                    this.host.getPrimaryColor(), settings, this.strokeLockedFace);
            }
            else
            {
                canvas.endStroke();
            }

            this.strokeActive = false;
            this.strokeLockedFace = null;
            this.strokeBoxId = null;
            this.host.onCanvasModified();

            return true;
        }

        return super.subMouseReleased(context);
    }

    @Override
    public boolean subMouseScrolled(UIContext context)
    {
        if (this.area.isInside(context) && context.mouseWheel != 0)
        {
            float factor = (float) Math.pow(0.88, context.mouseWheel);

            this.distance = MathUtils.clamp(this.distance * factor, MIN_DISTANCE, MAX_DISTANCE);

            return true;
        }

        return super.subMouseScrolled(context);
    }

    private void processPointer(UIContext context)
    {
        int dx = context.mouseX - this.lastMouseX;
        int dy = context.mouseY - this.lastMouseY;

        if (this.cameraDragMode == 1)
        {
            this.yaw -= dx * 0.011F;
            this.pitch = MathUtils.clamp(this.pitch + dy * 0.011F, -PITCH_LIMIT, PITCH_LIMIT);
            this.lastMouseX = context.mouseX;
            this.lastMouseY = context.mouseY;

            return;
        }

        if (this.cameraDragMode == 2)
        {
            Vector3f eye = this.getEyePosition();
            Vector3f forward = new Vector3f(this.target).sub(eye).normalize();
            Vector3f right = new Vector3f(forward).cross(new Vector3f(0.0F, 1.0F, 0.0F)).normalize();
            Vector3f up = new Vector3f(right).cross(forward).normalize();
            float panSpeed = this.distance * 0.0022F;

            this.target.add(new Vector3f(right).mul(-dx * panSpeed));
            this.target.add(new Vector3f(up).mul(dy * panSpeed));
            this.lastMouseX = context.mouseX;
            this.lastMouseY = context.mouseY;

            return;
        }

        if (this.area.isInside(context) || this.strokeActive)
        {
            boolean skipTransparent = this.isOverlayAllowedToPaint();
            RayHit hit = this.raycastAt(context.mouseX, context.mouseY, skipTransparent);

            if (hit != null)
            {
                this.host.onHoverChanged(hit.u, hit.v, hit.boxId, hit.face);
            }
            else if (this.area.isInside(context))
            {
                this.host.onHoverChanged(null, null, null, null);
            }

            if (this.strokeActive && hit != null)
            {
                SkinCanvas canvas = this.host.getCanvas();
                ToolSettings settings = this.host.getToolSettings();
                PaintTool tool = this.host.getEffectiveTool();

                boolean sameBox = this.strokeBoxId == null || hit.boxId == this.strokeBoxId;
                boolean sameFace = this.strokeLockedFace == null || this.strokeLockedFace.contains(hit.u, hit.v);

                if (tool == PaintTool.BRUSH || tool == PaintTool.ERASER || tool == PaintTool.SHADE)
                {
                    if (hit.u != this.strokePrevU || hit.v != this.strokePrevV)
                    {
                        boolean erase = tool == PaintTool.ERASER;

                        if (sameBox && sameFace)
                        {
                            canvas.applyBrushLine(this.strokePrevU, this.strokePrevV, hit.u, hit.v,
                                this.host.getPrimaryColor(), settings, this.strokeLockedFace, erase);
                        }
                        else if (sameFace)
                        {
                            canvas.applyBrushDab(hit.u, hit.v, this.host.getPrimaryColor(), settings, this.strokeLockedFace, erase);
                        }

                        this.strokePrevU = hit.u;
                        this.strokePrevV = hit.v;
                        this.strokeBoxId = hit.boxId;
                        this.host.onCanvasModified();
                    }
                }
                else if (tool == PaintTool.LINE)
                {
                    if (hit.u != this.strokePrevU || hit.v != this.strokePrevV)
                    {
                        canvas.previewLine(this.strokeStartU, this.strokeStartV, hit.u, hit.v,
                            this.host.getPrimaryColor(), settings, this.strokeLockedFace);
                        this.strokePrevU = hit.u;
                        this.strokePrevV = hit.v;
                    }
                }
                else if (tool == PaintTool.RECTANGLE)
                {
                    if (hit.u != this.strokePrevU || hit.v != this.strokePrevV)
                    {
                        canvas.previewRectangle(this.strokeStartU, this.strokeStartV, hit.u, hit.v,
                            this.host.getPrimaryColor(), settings, this.strokeLockedFace);
                        this.strokePrevU = hit.u;
                        this.strokePrevV = hit.v;
                    }
                }
            }
        }
    }

    @Override
    public void render(UIContext context)
    {
        this.processPointer(context);

        /* Viewport backdrop follows BBS surface hierarchy */
        this.area.render(context.batcher, BBSSettings.deepSurface());

        if (this.area.w <= 4 || this.area.h <= 4)
        {
            return;
        }

        context.batcher.clip(this.area, context);

        int[] previousViewport = UIUtils.currentViewport();
        int[] viewport = UIUtils.viewportArea(this.area);
        float aspect = Math.max(0.05F, viewport[2] / (float) Math.max(1, viewport[3]));

        Matrix4f projection = this.buildProjectionMatrix(aspect);
        Matrix4f view = this.buildViewMatrix();

        MatrixStackUtils.cacheMatrices();
        RenderSystem.setProjectionMatrix(projection, VertexSorter.BY_Z);

        GL11.glClear(GL11.GL_DEPTH_BUFFER_BIT);
        RenderSystem.enableDepthTest();
        RenderSystem.depthFunc(GL11.GL_LEQUAL);
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();

        MatrixStack stack = context.batcher.getContext().getMatrices();
        stack.push();
        MatrixStackUtils.multiply(stack, view);

        if (this.host.isShowFloorGrid())
        {
            this.renderFloorGrid(stack);
        }

        this.renderSkinModel(stack);

        if (this.host.isShowPixelGrid())
        {
            this.renderPixelGrid(stack);
        }

        this.renderHoverHighlight(stack);

        stack.pop();

        RenderSystem.enableCull();
        RenderSystem.depthMask(true);
        RenderSystem.depthFunc(GL11.GL_ALWAYS);
        RenderSystem.disableDepthTest();

        UIUtils.restoreViewport(previousViewport);
        MatrixStackUtils.restoreMatrices();

        context.batcher.unclip(context);

        super.render(context);
    }

    private void renderFloorGrid(MatrixStack stack)
    {
        Matrix4f mat = stack.peek().getPositionMatrix();
        int primary = BBSSettings.primaryColor.get();
        float accentR = ((primary >>> 16) & 0xFF) / 255.0F;
        float accentG = ((primary >>> 8) & 0xFF) / 255.0F;
        float accentB = (primary & 0xFF) / 255.0F;

        RenderSystem.setShader(GameRenderer::getPositionColorProgram);
        BufferBuilder builder = Tessellator.getInstance().begin(VertexFormat.DrawMode.DEBUG_LINES, VertexFormats.POSITION_COLOR);

        int half = 24;
        int step = 4;

        for (int i = -half; i <= half; i += step)
        {
            boolean center = i == 0;
            float r = center ? accentR : 0.35F;
            float g = center ? accentG : 0.35F;
            float b = center ? accentB : 0.38F;
            float a = center ? 0.55F : 0.22F;

            builder.vertex(mat, i, 0.0F, -half).color(r, g, b, a);
            builder.vertex(mat, i, 0.0F, half).color(r, g, b, a);

            builder.vertex(mat, -half, 0.0F, i).color(r, g, b, a);
            builder.vertex(mat, half, 0.0F, i).color(r, g, b, a);
        }

        BuiltBuffer built = builder.endNullable();

        if (built != null)
        {
            BufferRenderer.drawWithGlobalProgram(built);
        }
    }

    private void renderSkinModel(MatrixStack stack)
    {
        SkinCanvas canvas = this.host.getCanvas();
        Texture texture = canvas.getTexture();

        if (texture == null || !texture.isValid())
        {
            return;
        }

        ModelType modelType = canvas.getModelType();
        Pose pose = this.host.getPose();
        boolean[] visibility = this.host.getVisibility();
        BoxDef[] boxes = SkinModelDefinition.buildBoxes(modelType);

        RenderSystem.setShader(GameRenderer::getPositionTexColorProgram);
        RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
        RenderSystem.setShaderTexture(0, texture.id);
        RenderSystem.disableCull();

        /* Pass 1: opaque pixels of base & overlay (write depth, skip alpha == 0) */
        RenderSystem.depthMask(true);
        this.renderLayerPass(stack, canvas, boxes, visibility, pose, SkinLayerType.BASE, false);
        this.renderLayerPass(stack, canvas, boxes, visibility, pose, SkinLayerType.OVERLAY, false);

        /* Pass 2: semi-transparent pixels (0 < alpha < 255) without writing depth */
        RenderSystem.depthMask(false);
        this.renderLayerPass(stack, canvas, boxes, visibility, pose, SkinLayerType.BASE, true);
        this.renderLayerPass(stack, canvas, boxes, visibility, pose, SkinLayerType.OVERLAY, true);
        RenderSystem.depthMask(true);
    }

    private void renderLayerPass(MatrixStack stack, SkinCanvas canvas, BoxDef[] boxes, boolean[] visibility,
                                 Pose pose, SkinLayerType layer, boolean translucentOnly)
    {
        BufferBuilder builder = Tessellator.getInstance().begin(VertexFormat.DrawMode.QUADS, VertexFormats.POSITION_TEXTURE_COLOR);
        boolean anyVertex = false;
        float sizeInv = 1.0F / SkinModelDefinition.SKIN_SIZE;

        for (int i = 0; i < boxes.length; i++)
        {
            BoxDef box = boxes[i];

            if (box.id.layer != layer)
            {
                continue;
            }

            if (visibility != null && i < visibility.length && !visibility[i])
            {
                continue;
            }

            Matrix4f world = new Matrix4f(stack.peek().getPositionMatrix()).mul(box.worldTransform(pose));

            for (FaceDir face : FaceDir.ALL)
            {
                FaceUvRect uv = box.faceUv(face);
                Vector3f[] quad = box.faceQuadLocal(face);
                float shade = Math.min(1.0F, face.shade);

                /* Emit only visible pixels so transparent areas never write depth. */
                Vector3f p00 = quad[0];
                Vector3f eU = new Vector3f(quad[1]).sub(p00);
                Vector3f eV = new Vector3f(quad[3]).sub(p00);

                for (int ly = 0; ly < uv.h; ly++)
                {
                    float t0 = ly / (float) uv.h;
                    float t1 = (ly + 1) / (float) uv.h;
                    float v0 = (uv.v + ly) * sizeInv;
                    float v1 = (uv.v + ly + 1) * sizeInv;

                    for (int lx = 0; lx < uv.w; lx++)
                    {
                        int argb = canvas.getDisplayPixel(uv.u + lx, uv.v + ly);
                        int alpha = (argb >>> 24) & 0xFF;

                        if (alpha == 0)
                        {
                            continue;
                        }

                        boolean isTranslucent = alpha < 255;

                        if (isTranslucent != translucentOnly)
                        {
                            continue;
                        }

                        float s0 = lx / (float) uv.w;
                        float s1 = (lx + 1) / (float) uv.w;
                        float u0 = (uv.u + lx) * sizeInv;
                        float u1 = (uv.u + lx + 1) * sizeInv;

                        Vector3f c00 = new Vector3f(p00).fma(s0, eU).fma(t0, eV);
                        Vector3f c10 = new Vector3f(p00).fma(s1, eU).fma(t0, eV);
                        Vector3f c11 = new Vector3f(p00).fma(s1, eU).fma(t1, eV);
                        Vector3f c01 = new Vector3f(p00).fma(s0, eU).fma(t1, eV);

                        builder.vertex(world, c00.x, c00.y, c00.z).texture(u0, v0).color(shade, shade, shade, 1.0F);
                        builder.vertex(world, c10.x, c10.y, c10.z).texture(u1, v0).color(shade, shade, shade, 1.0F);
                        builder.vertex(world, c11.x, c11.y, c11.z).texture(u1, v1).color(shade, shade, shade, 1.0F);
                        builder.vertex(world, c01.x, c01.y, c01.z).texture(u0, v1).color(shade, shade, shade, 1.0F);
                        anyVertex = true;
                    }
                }
            }
        }

        if (anyVertex)
        {
            BuiltBuffer built = builder.endNullable();

            if (built != null)
            {
                BufferRenderer.drawWithGlobalProgram(built);
            }
        }
    }

    private void renderPixelGrid(MatrixStack stack)
    {
        SkinCanvas canvas = this.host.getCanvas();
        BoxDef[] boxes = SkinModelDefinition.buildBoxes(canvas.getModelType());
        Pose pose = this.host.getPose();
        boolean[] visibility = this.host.getVisibility();

        RenderSystem.setShader(GameRenderer::getPositionColorProgram);
        BufferBuilder builder = Tessellator.getInstance().begin(VertexFormat.DrawMode.DEBUG_LINES, VertexFormats.POSITION_COLOR);
        boolean any = false;

        for (int i = 0; i < boxes.length; i++)
        {
            if (visibility != null && i < visibility.length && !visibility[i])
            {
                continue;
            }

            BoxDef box = boxes[i];
            Matrix4f world = new Matrix4f(stack.peek().getPositionMatrix()).mul(box.worldTransform(pose));
            float alpha = box.id.layer == SkinLayerType.OVERLAY ? 0.16F : 0.22F;

            for (FaceDir face : FaceDir.ALL)
            {
                FaceUvRect uv = box.faceUv(face);
                Vector3f[] quad = box.faceQuadLocal(face);
                Vector3f n = face.localNormal().mul(0.02F);
                Vector3f p00 = new Vector3f(quad[0]).add(n);
                Vector3f p10 = new Vector3f(quad[1]).add(n);
                Vector3f p01 = new Vector3f(quad[3]).add(n);
                Vector3f eU = new Vector3f(p10).sub(p00);
                Vector3f eV = new Vector3f(p01).sub(p00);

                for (int x = 0; x <= uv.w; x++)
                {
                    float s = x / (float) uv.w;
                    Vector3f a = new Vector3f(eU).mul(s).add(p00);
                    Vector3f b = new Vector3f(a).add(eV);

                    builder.vertex(world, a.x, a.y, a.z).color(1.0F, 1.0F, 1.0F, alpha);
                    builder.vertex(world, b.x, b.y, b.z).color(1.0F, 1.0F, 1.0F, alpha);
                    any = true;
                }

                for (int y = 0; y <= uv.h; y++)
                {
                    float t = y / (float) uv.h;
                    Vector3f a = new Vector3f(eV).mul(t).add(p00);
                    Vector3f b = new Vector3f(a).add(eU);

                    builder.vertex(world, a.x, a.y, a.z).color(1.0F, 1.0F, 1.0F, alpha);
                    builder.vertex(world, b.x, b.y, b.z).color(1.0F, 1.0F, 1.0F, alpha);
                    any = true;
                }
            }
        }

        if (any)
        {
            BuiltBuffer built = builder.endNullable();

            if (built != null)
            {
                BufferRenderer.drawWithGlobalProgram(built);
            }
        }
    }

    private void renderHoverHighlight(MatrixStack stack)
    {
        Integer hu = this.host.getHoverU();
        Integer hv = this.host.getHoverV();

        if (hu == null || hv == null)
        {
            return;
        }

        SkinCanvas canvas = this.host.getCanvas();
        ModelType modelType = canvas.getModelType();
        Pose pose = this.host.getPose();
        boolean[] visibility = this.host.getVisibility();
        int primary = BBSSettings.primaryColor.get();
        float r = ((primary >>> 16) & 0xFF) / 255.0F;
        float g = ((primary >>> 8) & 0xFF) / 255.0F;
        float b = (primary & 0xFF) / 255.0F;

        RenderSystem.setShader(GameRenderer::getPositionColorProgram);
        BufferBuilder builder = Tessellator.getInstance().begin(VertexFormat.DrawMode.DEBUG_LINES, VertexFormats.POSITION_COLOR);
        boolean any = this.emitPixelOutline(builder, stack, modelType, pose, visibility, hu, hv, r, g, b, 0.95F);

        if (this.host.getToolSettings().mirrorX)
        {
            int[] mirror = SkinModelDefinition.mirrorPixelX(hu, hv, modelType);

            if (mirror != null && !(mirror[0] == hu && mirror[1] == hv))
            {
                any |= this.emitPixelOutline(builder, stack, modelType, pose, visibility, mirror[0], mirror[1], 1.0F, 1.0F, 1.0F, 0.75F);
            }
        }

        if (any)
        {
            BuiltBuffer built = builder.endNullable();

            if (built != null)
            {
                BufferRenderer.drawWithGlobalProgram(built);
            }
        }
    }

    private boolean emitPixelOutline(BufferBuilder builder, MatrixStack stack, ModelType modelType, Pose pose,
                                       boolean[] visibility, int u, int v, float r, float g, float b, float a)
    {
        FaceUvRect rect = SkinModelDefinition.findFaceAtUv(u, v, modelType);

        if (rect == null)
        {
            return false;
        }

        if (visibility != null && !visibility[rect.boxId.index])
        {
            return false;
        }

        BoxDef box = SkinModelDefinition.getBox(rect.boxId, modelType);
        Matrix4f world = new Matrix4f(stack.peek().getPositionMatrix()).mul(box.worldTransform(pose));
        Vector3f[] quad = box.faceQuadLocal(rect.face);
        Vector3f n = rect.face.localNormal().mul(0.05F);
        Vector3f p00 = new Vector3f(quad[0]).add(n);
        Vector3f eU = new Vector3f(quad[1]).add(n).sub(p00);
        Vector3f eV = new Vector3f(quad[3]).add(n).sub(p00);

        float s0 = (u - rect.u) / (float) rect.w;
        float s1 = (u - rect.u + 1) / (float) rect.w;
        float t0 = (v - rect.v) / (float) rect.h;
        float t1 = (v - rect.v + 1) / (float) rect.h;

        Vector3f c00 = new Vector3f(p00).fma(s0, eU).fma(t0, eV);
        Vector3f c10 = new Vector3f(p00).fma(s1, eU).fma(t0, eV);
        Vector3f c11 = new Vector3f(p00).fma(s1, eU).fma(t1, eV);
        Vector3f c01 = new Vector3f(p00).fma(s0, eU).fma(t1, eV);

        builder.vertex(world, c00.x, c00.y, c00.z).color(r, g, b, a);
        builder.vertex(world, c10.x, c10.y, c10.z).color(r, g, b, a);

        builder.vertex(world, c10.x, c10.y, c10.z).color(r, g, b, a);
        builder.vertex(world, c11.x, c11.y, c11.z).color(r, g, b, a);

        builder.vertex(world, c11.x, c11.y, c11.z).color(r, g, b, a);
        builder.vertex(world, c01.x, c01.y, c01.z).color(r, g, b, a);

        builder.vertex(world, c01.x, c01.y, c01.z).color(r, g, b, a);
        builder.vertex(world, c00.x, c00.y, c00.z).color(r, g, b, a);

        return true;
    }
}
