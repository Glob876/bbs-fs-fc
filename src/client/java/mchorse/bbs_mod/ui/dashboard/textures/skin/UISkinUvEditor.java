package mchorse.bbs_mod.ui.dashboard.textures.skin;

import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.graphics.texture.Texture;
import mchorse.bbs_mod.graphics.window.Window;
import mchorse.bbs_mod.ui.dashboard.textures.skin.SkinCanvas.PaintTool;
import mchorse.bbs_mod.ui.dashboard.textures.skin.SkinCanvas.SelectionRect;
import mchorse.bbs_mod.ui.dashboard.textures.skin.SkinCanvas.ToolSettings;
import mchorse.bbs_mod.ui.dashboard.textures.skin.SkinModelDefinition.BoxId;
import mchorse.bbs_mod.ui.dashboard.textures.skin.SkinModelDefinition.FaceDir;
import mchorse.bbs_mod.ui.dashboard.textures.skin.SkinModelDefinition.FaceUvRect;
import mchorse.bbs_mod.ui.dashboard.textures.skin.SkinModelDefinition.SkinLayerType;
import mchorse.bbs_mod.ui.dashboard.textures.skin.SkinModelDefinition.UvRegionSummary;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.UIElement;
import mchorse.bbs_mod.ui.framework.elements.utils.FontRenderer;
import mchorse.bbs_mod.utils.MathUtils;
import mchorse.bbs_mod.utils.colors.Colors;

import java.util.List;

/**
 * Interactive 2D 64x64 UV editor synced directly with {@link UISkinViewport3D} and
 * {@link SkinCanvas}, styled in BBS's native surface and accent palette.
 */
public class UISkinUvEditor extends UIElement
{
    public interface Host
    {
        SkinCanvas getCanvas();
        ToolSettings getToolSettings();
        PaintTool getEffectiveTool();
        boolean[] getVisibility();
        int getPrimaryColor();
        void pickColor(int colorArgb);
        void onHoverChanged(Integer u, Integer v, BoxId boxId, FaceDir face);
        Integer getHoverU();
        Integer getHoverV();
        void onCanvasModified();
    }

    private final Host host;

    private boolean showGrid = true;
    private boolean showOverlayLabels = true;
    private float zoom = 1.0F;
    private float panX = 0.0F;
    private float panY = 0.0F;

    private boolean panning = false;
    private int lastMouseX;
    private int lastMouseY;

    private boolean strokeActive = false;
    private int strokeStartU = -1;
    private int strokeStartV = -1;
    private int strokePrevU = -1;
    private int strokePrevV = -1;
    private FaceUvRect strokeLockedFace = null;

    public UISkinUvEditor(Host host)
    {
        this.host = host;
    }

    public boolean isShowGrid()
    {
        return this.showGrid;
    }

    public void toggleGrid()
    {
        this.showGrid = !this.showGrid;
    }

    public boolean isShowOverlayLabels()
    {
        return this.showOverlayLabels;
    }

    public void toggleOverlayLabels()
    {
        this.showOverlayLabels = !this.showOverlayLabels;
    }

    public void resetView()
    {
        this.zoom = 1.0F;
        this.panX = 0.0F;
        this.panY = 0.0F;
    }

    private float getDrawSize()
    {
        float availW = Math.max(16.0F, this.area.w - 8.0F);
        float availH = Math.max(16.0F, this.area.h - 8.0F);

        return Math.min(availW, availH) * this.zoom;
    }

    private float getOriginX(float drawSize)
    {
        return this.area.x + (this.area.w - drawSize) * 0.5F + this.panX;
    }

    private float getOriginY(float drawSize)
    {
        return this.area.y + (this.area.h - drawSize) * 0.5F + this.panY;
    }

    private int[] screenToPixel(int mouseX, int mouseY)
    {
        float drawSize = this.getDrawSize();
        float ox = this.getOriginX(drawSize);
        float oy = this.getOriginY(drawSize);
        float pixelSize = drawSize / SkinModelDefinition.SKIN_SIZE;

        int u = (int) Math.floor((mouseX - ox) / pixelSize);
        int v = (int) Math.floor((mouseY - oy) / pixelSize);

        if (u < 0 || v < 0 || u >= SkinModelDefinition.SKIN_SIZE || v >= SkinModelDefinition.SKIN_SIZE)
        {
            return null;
        }

        return new int[] {u, v};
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

        if (context.mouseButton == 2 || (context.mouseButton == 0 && Window.isShiftPressed()))
        {
            this.panning = true;

            return true;
        }

        if (context.mouseButton == 0)
        {
            int[] px = this.screenToPixel(context.mouseX, context.mouseY);

            if (px == null)
            {
                return false;
            }

            int u = px[0];
            int v = px[1];
            SkinCanvas canvas = this.host.getCanvas();
            ToolSettings settings = this.host.getToolSettings();
            PaintTool tool = this.host.getEffectiveTool();
            FaceUvRect face = SkinModelDefinition.findFaceAtUv(u, v, canvas.getModelType());

            if (tool == PaintTool.EYEDROPPER)
            {
                int sampled = canvas.getPixel(u, v);

                if (((sampled >>> 24) & 0xFF) > 0)
                {
                    this.host.pickColor(sampled);
                }

                return true;
            }

            if (tool == PaintTool.BUCKET)
            {
                canvas.applyBucket(u, v, this.host.getPrimaryColor(), settings, face);
                this.host.onCanvasModified();

                return true;
            }

            this.strokeActive = true;
            this.strokeStartU = u;
            this.strokeStartV = v;
            this.strokePrevU = u;
            this.strokePrevV = v;
            this.strokeLockedFace = settings.lockFace ? face : null;

            if (tool == PaintTool.SELECTION)
            {
                canvas.setSelection(SelectionRect.fromPoints(u, v, u, v));
            }
            else if (tool == PaintTool.BRUSH || tool == PaintTool.ERASER || tool == PaintTool.SHADE)
            {
                boolean erase = tool == PaintTool.ERASER;

                canvas.applyBrushDab(u, v, this.host.getPrimaryColor(), settings, this.strokeLockedFace, erase);
                this.host.onCanvasModified();
            }
            else if (tool == PaintTool.LINE)
            {
                canvas.previewLine(u, v, u, v, this.host.getPrimaryColor(), settings, this.strokeLockedFace);
            }
            else if (tool == PaintTool.RECTANGLE)
            {
                canvas.previewRectangle(u, v, u, v, this.host.getPrimaryColor(), settings, this.strokeLockedFace);
            }

            return true;
        }

        return false;
    }

    @Override
    public boolean subMouseReleased(UIContext context)
    {
        this.panning = false;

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
            else if (tool != PaintTool.SELECTION)
            {
                canvas.endStroke();
            }

            this.strokeActive = false;
            this.strokeLockedFace = null;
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
            float factor = (float) Math.pow(1.12, context.mouseWheel);

            this.zoom = MathUtils.clamp(this.zoom * factor, 0.5F, 12.0F);

            return true;
        }

        return super.subMouseScrolled(context);
    }

    private void processPointer(UIContext context)
    {
        if (this.panning)
        {
            this.panX += context.mouseX - this.lastMouseX;
            this.panY += context.mouseY - this.lastMouseY;
            this.lastMouseX = context.mouseX;
            this.lastMouseY = context.mouseY;

            return;
        }

        if (this.area.isInside(context) || this.strokeActive)
        {
            int[] px = this.screenToPixel(context.mouseX, context.mouseY);

            if (px != null)
            {
                SkinCanvas canvas = this.host.getCanvas();
                FaceUvRect face = SkinModelDefinition.findFaceAtUv(px[0], px[1], canvas.getModelType());

                this.host.onHoverChanged(px[0], px[1], face == null ? null : face.boxId, face == null ? null : face.face);

                if (this.strokeActive && (px[0] != this.strokePrevU || px[1] != this.strokePrevV))
                {
                    ToolSettings settings = this.host.getToolSettings();
                    PaintTool tool = this.host.getEffectiveTool();

                    if (tool == PaintTool.SELECTION)
                    {
                        canvas.setSelection(SelectionRect.fromPoints(this.strokeStartU, this.strokeStartV, px[0], px[1]));
                    }
                    else if (tool == PaintTool.BRUSH || tool == PaintTool.ERASER || tool == PaintTool.SHADE)
                    {
                        boolean erase = tool == PaintTool.ERASER;

                        canvas.applyBrushLine(this.strokePrevU, this.strokePrevV, px[0], px[1],
                            this.host.getPrimaryColor(), settings, this.strokeLockedFace, erase);
                        this.host.onCanvasModified();
                    }
                    else if (tool == PaintTool.LINE)
                    {
                        canvas.previewLine(this.strokeStartU, this.strokeStartV, px[0], px[1],
                            this.host.getPrimaryColor(), settings, this.strokeLockedFace);
                    }
                    else if (tool == PaintTool.RECTANGLE)
                    {
                        canvas.previewRectangle(this.strokeStartU, this.strokeStartV, px[0], px[1],
                            this.host.getPrimaryColor(), settings, this.strokeLockedFace);
                    }

                    this.strokePrevU = px[0];
                    this.strokePrevV = px[1];
                }
            }
            else if (this.area.isInside(context))
            {
                this.host.onHoverChanged(null, null, null, null);
            }
        }
    }

    @Override
    public void render(UIContext context)
    {
        this.processPointer(context);

        this.area.render(context.batcher, BBSSettings.deepSurface());
        context.batcher.clip(this.area, context);

        SkinCanvas canvas = this.host.getCanvas();
        Texture texture = canvas.getTexture();
        float drawSize = this.getDrawSize();
        float ox = this.getOriginX(drawSize);
        float oy = this.getOriginY(drawSize);
        float pixelSize = drawSize / SkinModelDefinition.SKIN_SIZE;

        /* Checkerboard backdrop inside the 64x64 UV square */
        int checkA = BBSSettings.sunkenSurface();
        int checkB = BBSSettings.raisedSurface();
        int checkCells = 16;
        float checkSize = drawSize / checkCells;

        for (int cy = 0; cy < checkCells; cy++)
        {
            for (int cx = 0; cx < checkCells; cx++)
            {
                int color = ((cx + cy) & 1) == 0 ? checkA : checkB;
                float x1 = ox + cx * checkSize;
                float y1 = oy + cy * checkSize;

                context.batcher.box(x1, y1, x1 + checkSize, y1 + checkSize, color);
            }
        }

        if (texture != null && texture.isValid())
        {
            context.batcher.fullTexturedBox(texture, ox, oy, drawSize, drawSize);
        }

        /* Dim hidden boxes so 2D UV stays visually synced with Outliner visibility */
        boolean[] visibility = this.host.getVisibility();
        List<UvRegionSummary> regions = SkinModelDefinition.uvRegionSummaries(canvas.getModelType());

        for (UvRegionSummary region : regions)
        {
            float rx = ox + region.u * pixelSize;
            float ry = oy + region.v * pixelSize;
            float rw = region.w * pixelSize;
            float rh = region.h * pixelSize;

            if (visibility != null && !visibility[region.boxId.index])
            {
                context.batcher.box(rx, ry, rx + rw, ry + rh, 0xA0000000);
            }
        }

        /* UV region borders and optional labels */
        if (this.showOverlayLabels)
        {
            FontRenderer font = context.batcher.getFont();
            int baseBorder = 0x50FFFFFF;
            int overlayBorder = BBSSettings.primaryColor(0x70);

            for (UvRegionSummary region : regions)
            {
                float rx = ox + region.u * pixelSize;
                float ry = oy + region.v * pixelSize;
                float rw = region.w * pixelSize;
                float rh = region.h * pixelSize;
                int border = region.boxId.layer == SkinLayerType.OVERLAY ? overlayBorder : baseBorder;

                context.batcher.outline(rx, ry, rx + rw, ry + rh, border, 1);

                if (rw >= 24 && rh >= 12)
                {
                    String label = region.boxId.getShortLabelKey().get();
                    int textW = font.getWidth(label);

                    if (textW + 4 <= rw)
                    {
                        context.batcher.textShadow(label, (int) (rx + 2), (int) (ry + 1), 0xB8FFFFFF);
                    }
                }
            }
        }

        /* Pixel grid when zoomed enough */
        if (this.showGrid && pixelSize >= 3.0F)
        {
            int gridColor = 0x24FFFFFF;

            for (int i = 0; i <= SkinModelDefinition.SKIN_SIZE; i++)
            {
                float gx = ox + i * pixelSize;
                float gy = oy + i * pixelSize;

                context.batcher.box(gx, oy, gx + 1, oy + drawSize, gridColor);
                context.batcher.box(ox, gy, ox + drawSize, gy + 1, gridColor);
            }
        }

        /* Outer border around the 64x64 UV map */
        context.batcher.outline(ox, oy, ox + drawSize, oy + drawSize, Colors.A50 | Colors.WHITE, 1);

        /* Active selection rectangle */
        SelectionRect sel = canvas.getSelection();

        if (sel != null)
        {
            float sx = ox + sel.x * pixelSize;
            float sy = oy + sel.y * pixelSize;
            float sw = sel.w * pixelSize;
            float sh = sel.h * pixelSize;

            context.batcher.box(sx, sy, sx + sw, sy + sh, BBSSettings.accentOverlay(0x28));
            context.batcher.outline(sx, sy, sx + sw, sy + sh, BBSSettings.primaryColor(0xFF), 1);
        }

        /* Hover pixel highlight (+ mirror partner) */
        Integer hu = this.host.getHoverU();
        Integer hv = this.host.getHoverV();

        if (hu != null && hv != null)
        {
            float hx = ox + hu * pixelSize;
            float hy = oy + hv * pixelSize;

            context.batcher.outline(hx, hy, hx + pixelSize, hy + pixelSize, BBSSettings.primaryColor(0xFF), 1);

            if (this.host.getToolSettings().mirrorX)
            {
                int[] mirror = SkinModelDefinition.mirrorPixelX(hu, hv, canvas.getModelType());

                if (mirror != null && !(mirror[0] == hu && mirror[1] == hv))
                {
                    float mx = ox + mirror[0] * pixelSize;
                    float my = oy + mirror[1] * pixelSize;

                    context.batcher.outline(mx, my, mx + pixelSize, my + pixelSize, 0xCCFFFFFF, 1);
                }
            }
        }

        context.batcher.unclip(context);

        super.render(context);
    }
}
