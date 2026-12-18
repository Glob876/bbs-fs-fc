package mchorse.bbs_mod.ui.dashboard.textures.skin;

import mchorse.bbs_mod.graphics.texture.Texture;
import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.dashboard.textures.skin.SkinModelDefinition.BoxId;
import mchorse.bbs_mod.ui.dashboard.textures.skin.SkinModelDefinition.FaceUvRect;
import mchorse.bbs_mod.ui.dashboard.textures.skin.SkinModelDefinition.ModelType;
import mchorse.bbs_mod.utils.MathUtils;
import mchorse.bbs_mod.utils.resources.Pixels;
import org.lwjgl.opengl.GL11;

import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.Deque;
import java.util.HashSet;
import java.util.Random;
import java.util.Set;

/**
 * Editable 64x64 Minecraft skin pixel buffer with tool operations, mirroring, UV face lock,
 * selection clipboard, Undo/Redo history, and GPU texture synchronization.
 */
public class SkinCanvas
{
    public static final int SIZE = SkinModelDefinition.SKIN_SIZE;
    private static final int MAX_HISTORY = 80;

    public enum PaintTool
    {
        BRUSH,
        ERASER,
        BUCKET,
        LINE,
        RECTANGLE,
        SHADE,
        EYEDROPPER,
        SELECTION;

        public IKey getLabelKey()
        {
            switch (this)
            {
                case ERASER:
                    return UIKeys.SKIN_EDITOR_TOOL_ERASER;
                case BUCKET:
                    return UIKeys.SKIN_EDITOR_TOOL_BUCKET;
                case LINE:
                    return UIKeys.SKIN_EDITOR_TOOL_LINE;
                case RECTANGLE:
                    return UIKeys.SKIN_EDITOR_TOOL_RECTANGLE;
                case SHADE:
                    return UIKeys.SKIN_EDITOR_TOOL_SHADE;
                case EYEDROPPER:
                    return UIKeys.SKIN_EDITOR_TOOL_EYEDROPPER;
                case SELECTION:
                    return UIKeys.SKIN_EDITOR_TOOL_SELECTION;
                case BRUSH:
                default:
                    return UIKeys.SKIN_EDITOR_TOOL_BRUSH;
            }
        }
    }

    public enum BrushShape
    {
        SQUARE,
        CIRCLE
    }

    public enum BucketMode
    {
        CONNECTED,
        FACE,
        ELEMENT,
        GLOBAL_COLOR;

        public IKey getLabelKey()
        {
            switch (this)
            {
                case FACE:
                    return UIKeys.SKIN_EDITOR_BUCKET_FACE;
                case ELEMENT:
                    return UIKeys.SKIN_EDITOR_BUCKET_ELEMENT;
                case GLOBAL_COLOR:
                    return UIKeys.SKIN_EDITOR_BUCKET_GLOBAL;
                case CONNECTED:
                default:
                    return UIKeys.SKIN_EDITOR_BUCKET_REGION;
            }
        }
    }

    public enum ShadeMode
    {
        LIGHTEN,
        DARKEN,
        NOISE;

        public IKey getLabelKey()
        {
            switch (this)
            {
                case DARKEN:
                    return UIKeys.SKIN_EDITOR_SHADE_DARKEN;
                case NOISE:
                    return UIKeys.SKIN_EDITOR_SHADE_NOISE;
                case LIGHTEN:
                default:
                    return UIKeys.SKIN_EDITOR_SHADE_LIGHTEN;
            }
        }
    }

    public static final class SelectionRect
    {
        public final int x;
        public final int y;
        public final int w;
        public final int h;

        public SelectionRect(int x, int y, int w, int h)
        {
            this.x = x;
            this.y = y;
            this.w = w;
            this.h = h;
        }

        public static SelectionRect fromPoints(int x0, int y0, int x1, int y1)
        {
            int minX = MathUtils.clamp(Math.min(x0, x1), 0, SIZE - 1);
            int minY = MathUtils.clamp(Math.min(y0, y1), 0, SIZE - 1);
            int maxX = MathUtils.clamp(Math.max(x0, x1), 0, SIZE - 1);
            int maxY = MathUtils.clamp(Math.max(y0, y1), 0, SIZE - 1);

            return new SelectionRect(minX, minY, maxX - minX + 1, maxY - minY + 1);
        }

        public boolean contains(int px, int py)
        {
            return px >= this.x && px < this.x + this.w && py >= this.y && py < this.y + this.h;
        }
    }

    public static final class ToolSettings
    {
        public PaintTool tool = PaintTool.BRUSH;
        public int brushSize = 1;
        public BrushShape brushShape = BrushShape.SQUARE;
        public int opacity = 100;
        public boolean mirrorX = false;
        public boolean lockFace = false;
        public boolean overwriteAlpha = false;
        public BucketMode bucketMode = BucketMode.CONNECTED;
        public int bucketTolerance = 0;
        public boolean rectFilled = true;
        public ShadeMode shadeMode = ShadeMode.LIGHTEN;
        public int shadeStrength = 18;
    }

    private int[] pixels = new int[SIZE * SIZE];
    private int[] previewPixels = null;
    private int[] clipboard = null;
    private int clipboardW = 0;
    private int clipboardH = 0;

    private final Deque<int[]> undoStack = new ArrayDeque<>();
    private final Deque<int[]> redoStack = new ArrayDeque<>();
    private int[] strokeSnapshot = null;
    private final Set<Integer> shadedThisStroke = new HashSet<>();

    private ModelType modelType = ModelType.CLASSIC;
    private SelectionRect selection = null;
    private boolean dirty = false;
    private boolean convertedFromLegacy = false;
    private boolean scaledFromOtherSize = false;
    private int originalWidth = SIZE;
    private int originalHeight = SIZE;
    private int version = 1;
    private int uploadedVersion = -1;

    private Texture texture;
    private final Random random = new Random();

    public void loadFromPixels(Pixels source)
    {
        this.originalWidth = source.width;
        this.originalHeight = source.height;
        this.convertedFromLegacy = false;
        this.scaledFromOtherSize = false;

        if (source.width == SIZE && source.height == SIZE)
        {
            this.pixels = new int[SIZE * SIZE];

            for (int y = 0; y < SIZE; y++)
            {
                for (int x = 0; x < SIZE; x++)
                {
                    this.pixels[y * SIZE + x] = source.getColor(x, y).getARGBColor();
                }
            }
        }
        else if (source.width == 64 && source.height == 32)
        {
            this.pixels = SkinModelDefinition.convert64x32To64x64(source);
            this.convertedFromLegacy = true;
        }
        else
        {
            this.pixels = new int[SIZE * SIZE];
            this.scaledFromOtherSize = true;

            for (int y = 0; y < SIZE; y++)
            {
                int sy = MathUtils.clamp((int) Math.floor((y + 0.5) * source.height / SIZE), 0, source.height - 1);

                for (int x = 0; x < SIZE; x++)
                {
                    int sx = MathUtils.clamp((int) Math.floor((x + 0.5) * source.width / SIZE), 0, source.width - 1);

                    this.pixels[y * SIZE + x] = source.getColor(sx, sy).getARGBColor();
                }
            }
        }

        this.modelType = this.detectSlimModel() ? ModelType.SLIM : ModelType.CLASSIC;
        this.previewPixels = null;
        this.selection = null;
        this.undoStack.clear();
        this.redoStack.clear();
        this.strokeSnapshot = null;
        this.dirty = this.convertedFromLegacy;
        this.bumpVersion();
    }

    /**
     * Heuristic matching Minecraft skin launchers: if the rightmost column of both arm regions
     * on the base layer is completely transparent, assume Slim (3px arms).
     */
    private boolean detectSlimModel()
    {
        for (int y = 20; y < 32; y++)
        {
            if (((this.getPixel(54, y) >>> 24) & 0xFF) != 0 || ((this.getPixel(55, y) >>> 24) & 0xFF) != 0)
            {
                return false;
            }
        }

        for (int y = 52; y < 64; y++)
        {
            if (((this.getPixel(46, y) >>> 24) & 0xFF) != 0 || ((this.getPixel(47, y) >>> 24) & 0xFF) != 0)
            {
                return false;
            }
        }

        return true;
    }

    public Pixels toPixels()
    {
        Pixels out = Pixels.fromSize(SIZE, SIZE);
        int[] active = this.pixels;

        for (int y = 0; y < SIZE; y++)
        {
            for (int x = 0; x < SIZE; x++)
            {
                out.color.set(active[y * SIZE + x], true);
                out.setColor(x, y, out.color);
            }
        }

        out.rewindBuffer();

        return out;
    }

    public Texture getTexture()
    {
        if (this.texture == null || !this.texture.isValid())
        {
            this.texture = new Texture();
            this.texture.setFilter(GL11.GL_NEAREST);
            this.uploadedVersion = -1;
        }

        if (this.uploadedVersion != this.version)
        {
            this.uploadToGpu();
        }

        return this.texture;
    }

    private void uploadToGpu()
    {
        int[] source = this.previewPixels != null ? this.previewPixels : this.pixels;
        Pixels temp = Pixels.fromIntArray(SIZE, SIZE, source);
        temp.rewindBuffer();

        this.texture.bind();
        this.texture.setFilter(GL11.GL_NEAREST);
        /* uploadTexture(Pixels) sets GL_UNPACK_ALIGNMENT = 1, RGBA_U8 format, width/height, and deletes temp. */
        this.texture.uploadTexture(temp);

        this.uploadedVersion = this.version;
    }

    public void delete()
    {
        if (this.texture != null)
        {
            this.texture.delete();
            this.texture = null;
        }
    }

    public ModelType getModelType()
    {
        return this.modelType;
    }

    public void setModelType(ModelType modelType)
    {
        this.modelType = modelType;
    }

    public SelectionRect getSelection()
    {
        return this.selection;
    }

    public void setSelection(SelectionRect selection)
    {
        this.selection = selection;
    }

    public boolean isDirty()
    {
        return this.dirty;
    }

    public void setDirty(boolean dirty)
    {
        this.dirty = dirty;
    }

    public boolean wasConvertedFromLegacy()
    {
        return this.convertedFromLegacy;
    }

    public boolean wasScaledFromOtherSize()
    {
        return this.scaledFromOtherSize;
    }

    public int getOriginalWidth()
    {
        return this.originalWidth;
    }

    public int getOriginalHeight()
    {
        return this.originalHeight;
    }

    public boolean canUndo()
    {
        return !this.undoStack.isEmpty();
    }

    public boolean canRedo()
    {
        return !this.redoStack.isEmpty();
    }

    public boolean hasClipboard()
    {
        return this.clipboard != null && this.clipboardW > 0 && this.clipboardH > 0;
    }

    public int getPixel(int x, int y)
    {
        if (x < 0 || y < 0 || x >= SIZE || y >= SIZE)
        {
            return 0;
        }

        return this.pixels[y * SIZE + x];
    }

    public int getDisplayPixel(int x, int y)
    {
        if (x < 0 || y < 0 || x >= SIZE || y >= SIZE)
        {
            return 0;
        }

        int[] source = this.previewPixels != null ? this.previewPixels : this.pixels;

        return source[y * SIZE + x];
    }

    public void beginStroke()
    {
        if (this.strokeSnapshot == null)
        {
            this.strokeSnapshot = Arrays.copyOf(this.pixels, this.pixels.length);
            this.shadedThisStroke.clear();
        }
    }

    public void endStroke()
    {
        this.previewPixels = null;
        this.shadedThisStroke.clear();

        if (this.strokeSnapshot != null)
        {
            if (!Arrays.equals(this.strokeSnapshot, this.pixels))
            {
                this.pushUndoSnapshot(this.strokeSnapshot);
                this.dirty = true;
            }

            this.strokeSnapshot = null;
            this.bumpVersion();
        }
    }

    public void clearPreview()
    {
        if (this.previewPixels != null)
        {
            this.previewPixels = null;
            this.bumpVersion();
        }
    }

    private void pushUndoSnapshot(int[] snapshot)
    {
        this.undoStack.addLast(snapshot);

        while (this.undoStack.size() > MAX_HISTORY)
        {
            this.undoStack.removeFirst();
        }

        this.redoStack.clear();
    }

    public boolean undo()
    {
        if (this.undoStack.isEmpty())
        {
            return false;
        }

        this.previewPixels = null;
        this.redoStack.addLast(Arrays.copyOf(this.pixels, this.pixels.length));
        this.pixels = this.undoStack.removeLast();
        this.dirty = true;
        this.bumpVersion();

        return true;
    }

    public boolean redo()
    {
        if (this.redoStack.isEmpty())
        {
            return false;
        }

        this.previewPixels = null;
        this.undoStack.addLast(Arrays.copyOf(this.pixels, this.pixels.length));
        this.pixels = this.redoStack.removeLast();
        this.dirty = true;
        this.bumpVersion();

        return true;
    }

    public void applyBrushDab(int cx, int cy, int colorArgb, ToolSettings settings, FaceUvRect lockedFace, boolean erase)
    {
        this.beginStroke();
        this.applyDabToBuffer(this.pixels, cx, cy, colorArgb, settings, lockedFace, erase, true);
        this.bumpVersion();
    }

    public void applyBrushLine(int x0, int y0, int x1, int y1, int colorArgb, ToolSettings settings, FaceUvRect lockedFace, boolean erase)
    {
        this.beginStroke();
        this.drawLineDabs(this.pixels, x0, y0, x1, y1, colorArgb, settings, lockedFace, erase, true);
        this.bumpVersion();
    }

    public void previewLine(int x0, int y0, int x1, int y1, int colorArgb, ToolSettings settings, FaceUvRect lockedFace)
    {
        int[] buffer = Arrays.copyOf(this.pixels, this.pixels.length);

        this.drawLineDabs(buffer, x0, y0, x1, y1, colorArgb, settings, lockedFace, false, false);
        this.previewPixels = buffer;
        this.bumpVersion();
    }

    public void commitLine(int x0, int y0, int x1, int y1, int colorArgb, ToolSettings settings, FaceUvRect lockedFace)
    {
        this.beginStroke();
        this.drawLineDabs(this.pixels, x0, y0, x1, y1, colorArgb, settings, lockedFace, false, false);
        this.endStroke();
    }

    public void previewRectangle(int x0, int y0, int x1, int y1, int colorArgb, ToolSettings settings, FaceUvRect lockedFace)
    {
        int[] buffer = Arrays.copyOf(this.pixels, this.pixels.length);

        this.drawRectangle(buffer, x0, y0, x1, y1, colorArgb, settings, lockedFace);
        this.previewPixels = buffer;
        this.bumpVersion();
    }

    public void commitRectangle(int x0, int y0, int x1, int y1, int colorArgb, ToolSettings settings, FaceUvRect lockedFace)
    {
        this.beginStroke();
        this.drawRectangle(this.pixels, x0, y0, x1, y1, colorArgb, settings, lockedFace);
        this.endStroke();
    }

    public void applyBucket(int startX, int startY, int colorArgb, ToolSettings settings, FaceUvRect faceHint)
    {
        if (!this.inBounds(startX, startY))
        {
            return;
        }

        this.beginStroke();

        FaceUvRect face = faceHint != null ? faceHint : SkinModelDefinition.findFaceAtUv(startX, startY, this.modelType);
        int targetColor = this.pixels[startY * SIZE + startX];
        int effectiveColor = applyOpacity(colorArgb, settings.opacity);

        if (settings.bucketMode == BucketMode.FACE)
        {
            if (face != null)
            {
                this.fillFaceRect(this.pixels, face, effectiveColor, settings, null);
            }
        }
        else if (settings.bucketMode == BucketMode.ELEMENT)
        {
            if (face != null)
            {
                FaceUvRect[] rects = SkinModelDefinition.boxUvBounds(face.boxId, this.modelType);

                for (FaceUvRect rect : rects)
                {
                    this.fillFaceRect(this.pixels, rect, effectiveColor, settings, null);
                }
            }
        }
        else if (settings.bucketMode == BucketMode.GLOBAL_COLOR)
        {
            for (int y = 0; y < SIZE; y++)
            {
                for (int x = 0; x < SIZE; x++)
                {
                    if (!this.isInsideSelection(x, y))
                    {
                        continue;
                    }

                    if (colorsMatch(this.pixels[y * SIZE + x], targetColor, settings.bucketTolerance))
                    {
                        this.writeSinglePixel(this.pixels, x, y, effectiveColor, settings, null, false);
                    }
                }
            }
        }
        else
        {
            this.floodFill(this.pixels, startX, startY, targetColor, effectiveColor, settings, settings.lockFace ? face : null);
        }

        this.endStroke();
    }

    private void fillFaceRect(int[] buffer, FaceUvRect rect, int colorArgb, ToolSettings settings, FaceUvRect lockedFace)
    {
        for (int y = rect.v; y < rect.v + rect.h; y++)
        {
            for (int x = rect.u; x < rect.u + rect.w; x++)
            {
                this.writeSinglePixel(buffer, x, y, colorArgb, settings, lockedFace, false);
            }
        }
    }

    private void floodFill(int[] buffer, int startX, int startY, int targetColor, int fillColor,
                           ToolSettings settings, FaceUvRect lockedFace)
    {
        boolean[] visited = new boolean[SIZE * SIZE];
        Deque<int[]> queue = new ArrayDeque<>();

        queue.add(new int[] {startX, startY});
        visited[startY * SIZE + startX] = true;

        int[] originalCopy = Arrays.copyOf(buffer, buffer.length);

        while (!queue.isEmpty())
        {
            int[] point = queue.removeFirst();
            int px = point[0];
            int py = point[1];

            if (!this.isAllowedByFaceAndSelection(px, py, lockedFace))
            {
                continue;
            }

            if (!colorsMatch(originalCopy[py * SIZE + px], targetColor, settings.bucketTolerance))
            {
                continue;
            }

            this.writeSinglePixel(buffer, px, py, fillColor, settings, lockedFace, false);

            int[][] neighbors = new int[][] {
                {px + 1, py}, {px - 1, py}, {px, py + 1}, {px, py - 1}
            };

            for (int[] neighbor : neighbors)
            {
                int nx = neighbor[0];
                int ny = neighbor[1];

                if (!this.inBounds(nx, ny))
                {
                    continue;
                }

                int idx = ny * SIZE + nx;

                if (!visited[idx])
                {
                    visited[idx] = true;
                    queue.add(new int[] {nx, ny});
                }
            }
        }
    }

    private void drawLineDabs(int[] buffer, int x0, int y0, int x1, int y1, int colorArgb,
                              ToolSettings settings, FaceUvRect lockedFace, boolean erase, boolean isShadeStroke)
    {
        int dx = Math.abs(x1 - x0);
        int dy = Math.abs(y1 - y0);
        int sx = x0 < x1 ? 1 : -1;
        int sy = y0 < y1 ? 1 : -1;
        int err = dx - dy;

        int x = x0;
        int y = y0;

        while (true)
        {
            this.applyDabToBuffer(buffer, x, y, colorArgb, settings, lockedFace, erase, isShadeStroke);

            if (x == x1 && y == y1)
            {
                break;
            }

            int e2 = err * 2;

            if (e2 > -dy)
            {
                err -= dy;
                x += sx;
            }

            if (e2 < dx)
            {
                err += dx;
                y += sy;
            }
        }
    }

    private void drawRectangle(int[] buffer, int x0, int y0, int x1, int y1, int colorArgb,
                               ToolSettings settings, FaceUvRect lockedFace)
    {
        int minX = Math.max(0, Math.min(x0, x1));
        int minY = Math.max(0, Math.min(y0, y1));
        int maxX = Math.min(SIZE - 1, Math.max(x0, x1));
        int maxY = Math.min(SIZE - 1, Math.max(y0, y1));
        int effective = applyOpacity(colorArgb, settings.opacity);

        for (int y = minY; y <= maxY; y++)
        {
            for (int x = minX; x <= maxX; x++)
            {
                boolean border = x == minX || x == maxX || y == minY || y == maxY;

                if (settings.rectFilled || border)
                {
                    this.writeSinglePixel(buffer, x, y, effective, settings, lockedFace, false);
                }
            }
        }
    }

    private void applyDabToBuffer(int[] buffer, int cx, int cy, int colorArgb, ToolSettings settings,
                                  FaceUvRect lockedFace, boolean erase, boolean isShadeStroke)
    {
        int size = MathUtils.clamp(settings.brushSize, 1, 8);
        int startOffset = -(size - 1) / 2;
        int endOffset = startOffset + size - 1;
        float radius = size * 0.5F;
        float center = (startOffset + endOffset) * 0.5F;
        int effective = applyOpacity(colorArgb, settings.opacity);

        for (int oy = startOffset; oy <= endOffset; oy++)
        {
            for (int ox = startOffset; ox <= endOffset; ox++)
            {
                if (settings.brushShape == BrushShape.CIRCLE && size >= 3)
                {
                    float distX = ox - center;
                    float distY = oy - center;

                    if (distX * distX + distY * distY > radius * radius)
                    {
                        continue;
                    }
                }

                int px = cx + ox;
                int py = cy + oy;

                if (!this.inBounds(px, py))
                {
                    continue;
                }

                if (isShadeStroke && settings.tool == PaintTool.SHADE)
                {
                    this.applyShadePixel(buffer, px, py, settings, lockedFace);
                }
                else
                {
                    this.writeSinglePixel(buffer, px, py, effective, settings, lockedFace, erase);
                }
            }
        }
    }

    private void applyShadePixel(int[] buffer, int x, int y, ToolSettings settings, FaceUvRect lockedFace)
    {
        if (!this.isAllowedByFaceAndSelection(x, y, lockedFace))
        {
            return;
        }

        int key = y * SIZE + x;

        if (!this.shadedThisStroke.add(key))
        {
            return;
        }

        this.shadeBufferPixel(buffer, x, y, settings.shadeMode, settings.shadeStrength);

        if (settings.mirrorX)
        {
            int[] mirror = SkinModelDefinition.mirrorPixelX(x, y, this.modelType);

            if (mirror != null)
            {
                int mKey = mirror[1] * SIZE + mirror[0];

                if (this.shadedThisStroke.add(mKey))
                {
                    this.shadeBufferPixel(buffer, mirror[0], mirror[1], settings.shadeMode, settings.shadeStrength);
                }
            }
        }
    }

    private void shadeBufferPixel(int[] buffer, int x, int y, ShadeMode mode, int strength)
    {
        int idx = y * SIZE + x;
        int current = buffer[idx];
        int a = (current >>> 24) & 0xFF;

        if (a == 0)
        {
            return;
        }

        int r = (current >>> 16) & 0xFF;
        int g = (current >>> 8) & 0xFF;
        int b = current & 0xFF;
        int delta = MathUtils.clamp(strength, 1, 64);

        if (mode == ShadeMode.LIGHTEN)
        {
            r = Math.min(255, r + delta);
            g = Math.min(255, g + delta);
            b = Math.min(255, b + delta);
        }
        else if (mode == ShadeMode.DARKEN)
        {
            r = Math.max(0, r - delta);
            g = Math.max(0, g - delta);
            b = Math.max(0, b - delta);
        }
        else
        {
            int offset = this.random.nextInt(delta * 2 + 1) - delta;

            r = MathUtils.clamp(r + offset, 0, 255);
            g = MathUtils.clamp(g + offset, 0, 255);
            b = MathUtils.clamp(b + offset, 0, 255);
        }

        buffer[idx] = (a << 24) | (r << 16) | (g << 8) | b;
    }

    private void writeSinglePixel(int[] buffer, int x, int y, int colorArgb, ToolSettings settings,
                                  FaceUvRect lockedFace, boolean erase)
    {
        if (!this.isAllowedByFaceAndSelection(x, y, lockedFace))
        {
            return;
        }

        this.writeRawPixel(buffer, x, y, colorArgb, settings, erase);

        if (settings.mirrorX)
        {
            int[] mirror = SkinModelDefinition.mirrorPixelX(x, y, this.modelType);

            if (mirror != null && !(mirror[0] == x && mirror[1] == y))
            {
                this.writeRawPixel(buffer, mirror[0], mirror[1], colorArgb, settings, erase);
            }
        }
    }

    private void writeRawPixel(int[] buffer, int x, int y, int colorArgb, ToolSettings settings, boolean erase)
    {
        if (!this.inBounds(x, y))
        {
            return;
        }

        int idx = y * SIZE + x;

        if (erase)
        {
            int strength = MathUtils.clamp(settings.opacity, 0, 100);

            if (strength >= 100 || settings.overwriteAlpha)
            {
                buffer[idx] = 0;
            }
            else
            {
                int current = buffer[idx];
                int curA = (current >>> 24) & 0xFF;
                int newA = Math.max(0, curA - Math.round(curA * (strength / 100.0F)));

                buffer[idx] = newA == 0 ? 0 : (newA << 24) | (current & 0x00FFFFFF);
            }

            return;
        }

        if (settings.overwriteAlpha)
        {
            buffer[idx] = colorArgb;
        }
        else
        {
            buffer[idx] = blendOver(buffer[idx], colorArgb);
        }
    }

    public boolean copySelection()
    {
        if (this.selection == null)
        {
            return false;
        }

        SelectionRect sel = this.selection;
        this.clipboardW = sel.w;
        this.clipboardH = sel.h;
        this.clipboard = new int[sel.w * sel.h];

        for (int y = 0; y < sel.h; y++)
        {
            for (int x = 0; x < sel.w; x++)
            {
                this.clipboard[y * sel.w + x] = this.getPixel(sel.x + x, sel.y + y);
            }
        }

        return true;
    }

    public boolean pasteSelection()
    {
        if (!this.hasClipboard())
        {
            return false;
        }

        int destX = this.selection != null ? this.selection.x : 0;
        int destY = this.selection != null ? this.selection.y : 0;

        this.beginStroke();

        for (int y = 0; y < this.clipboardH; y++)
        {
            int py = destY + y;

            if (py >= SIZE)
            {
                break;
            }

            for (int x = 0; x < this.clipboardW; x++)
            {
                int px = destX + x;

                if (px >= SIZE)
                {
                    break;
                }

                this.pixels[py * SIZE + px] = this.clipboard[y * this.clipboardW + x];
            }
        }

        this.endStroke();

        return true;
    }

    public void clearSelectionPixels()
    {
        if (this.selection == null)
        {
            return;
        }

        SelectionRect sel = this.selection;

        this.beginStroke();

        for (int y = sel.y; y < sel.y + sel.h; y++)
        {
            for (int x = sel.x; x < sel.x + sel.w; x++)
            {
                this.pixels[y * SIZE + x] = 0;
            }
        }

        this.endStroke();
    }

    public void flipSelectionHorizontal()
    {
        SelectionRect sel = this.selection != null ? this.selection : new SelectionRect(0, 0, SIZE, SIZE);

        this.beginStroke();

        for (int y = sel.y; y < sel.y + sel.h; y++)
        {
            for (int x = 0; x < sel.w / 2; x++)
            {
                int lx = sel.x + x;
                int rx = sel.x + sel.w - 1 - x;
                int li = y * SIZE + lx;
                int ri = y * SIZE + rx;
                int temp = this.pixels[li];

                this.pixels[li] = this.pixels[ri];
                this.pixels[ri] = temp;
            }
        }

        this.endStroke();
    }

    public void flipSelectionVertical()
    {
        SelectionRect sel = this.selection != null ? this.selection : new SelectionRect(0, 0, SIZE, SIZE);

        this.beginStroke();

        for (int y = 0; y < sel.h / 2; y++)
        {
            int ty = sel.y + y;
            int by = sel.y + sel.h - 1 - y;

            for (int x = sel.x; x < sel.x + sel.w; x++)
            {
                int ti = ty * SIZE + x;
                int bi = by * SIZE + x;
                int temp = this.pixels[ti];

                this.pixels[ti] = this.pixels[bi];
                this.pixels[bi] = temp;
            }
        }

        this.endStroke();
    }

    private boolean isAllowedByFaceAndSelection(int x, int y, FaceUvRect lockedFace)
    {
        if (!this.inBounds(x, y))
        {
            return false;
        }

        if (lockedFace != null && !lockedFace.contains(x, y))
        {
            return false;
        }

        return this.isInsideSelection(x, y);
    }

    private boolean isInsideSelection(int x, int y)
    {
        return this.selection == null || this.selection.contains(x, y);
    }

    private boolean inBounds(int x, int y)
    {
        return x >= 0 && y >= 0 && x < SIZE && y < SIZE;
    }

    private void bumpVersion()
    {
        this.version += 1;
    }

    public static int applyOpacity(int colorArgb, int opacityPercent)
    {
        int a = (colorArgb >>> 24) & 0xFF;
        int scaledA = MathUtils.clamp(Math.round(a * (opacityPercent / 100.0F)), 0, 255);

        return (scaledA << 24) | (colorArgb & 0x00FFFFFF);
    }

    private static int blendOver(int dstArgb, int srcArgb)
    {
        float srcA = ((srcArgb >>> 24) & 0xFF) / 255.0F;

        if (srcA <= 0.0F)
        {
            return dstArgb;
        }

        if (srcA >= 1.0F)
        {
            return srcArgb;
        }

        float dstA = ((dstArgb >>> 24) & 0xFF) / 255.0F;
        float outA = srcA + dstA * (1.0F - srcA);

        if (outA <= 0.0F)
        {
            return 0;
        }

        float srcR = ((srcArgb >>> 16) & 0xFF) / 255.0F;
        float srcG = ((srcArgb >>> 8) & 0xFF) / 255.0F;
        float srcB = (srcArgb & 0xFF) / 255.0F;

        float dstR = ((dstArgb >>> 16) & 0xFF) / 255.0F;
        float dstG = ((dstArgb >>> 8) & 0xFF) / 255.0F;
        float dstB = (dstArgb & 0xFF) / 255.0F;

        int outR = MathUtils.clamp(Math.round(((srcR * srcA + dstR * dstA * (1.0F - srcA)) / outA) * 255.0F), 0, 255);
        int outG = MathUtils.clamp(Math.round(((srcG * srcA + dstG * dstA * (1.0F - srcA)) / outA) * 255.0F), 0, 255);
        int outB = MathUtils.clamp(Math.round(((srcB * srcA + dstB * dstA * (1.0F - srcA)) / outA) * 255.0F), 0, 255);
        int outAi = MathUtils.clamp(Math.round(outA * 255.0F), 0, 255);

        return (outAi << 24) | (outR << 16) | (outG << 8) | outB;
    }

    private static boolean colorsMatch(int a, int b, int tolerance)
    {
        if (tolerance <= 0)
        {
            return a == b;
        }

        int aa = (a >>> 24) & 0xFF;
        int ab = (b >>> 24) & 0xFF;
        int ar = (a >>> 16) & 0xFF;
        int br = (b >>> 16) & 0xFF;
        int ag = (a >>> 8) & 0xFF;
        int bg = (b >>> 8) & 0xFF;
        int abl = a & 0xFF;
        int bbl = b & 0xFF;

        return Math.abs(aa - ab) <= tolerance
            && Math.abs(ar - br) <= tolerance
            && Math.abs(ag - bg) <= tolerance
            && Math.abs(abl - bbl) <= tolerance;
    }

    public static BoxId boxIdForPixel(int u, int v, ModelType modelType)
    {
        FaceUvRect rect = SkinModelDefinition.findFaceAtUv(u, v, modelType);

        return rect == null ? null : rect.boxId;
    }
}
