package mchorse.bbs_mod.ui.dashboard.textures.skin;

import mchorse.bbs_mod.BBSMod;
import mchorse.bbs_mod.BBSModClient;
import mchorse.bbs_mod.BBSResources;
import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.graphics.texture.Texture;
import mchorse.bbs_mod.graphics.window.Window;
import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.resources.Link;
import mchorse.bbs_mod.ui.Keys;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.dashboard.textures.skin.SkinCanvas.BrushShape;
import mchorse.bbs_mod.ui.dashboard.textures.skin.SkinCanvas.BucketMode;
import mchorse.bbs_mod.ui.dashboard.textures.skin.SkinCanvas.PaintTool;
import mchorse.bbs_mod.ui.dashboard.textures.skin.SkinCanvas.ShadeMode;
import mchorse.bbs_mod.ui.dashboard.textures.skin.SkinCanvas.ToolSettings;
import mchorse.bbs_mod.ui.dashboard.textures.skin.SkinModelDefinition.BoxId;
import mchorse.bbs_mod.ui.dashboard.textures.skin.SkinModelDefinition.FaceDir;
import mchorse.bbs_mod.ui.dashboard.textures.skin.SkinModelDefinition.ModelType;
import mchorse.bbs_mod.ui.dashboard.textures.skin.SkinModelDefinition.Pose;
import mchorse.bbs_mod.ui.dashboard.textures.skin.SkinModelDefinition.SkinLayerType;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.UIElement;
import mchorse.bbs_mod.ui.framework.elements.UIScrollView;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIButton;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIIcon;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIToggle;
import mchorse.bbs_mod.ui.framework.elements.input.UITrackpad;
import mchorse.bbs_mod.ui.framework.elements.utils.FontRenderer;
import mchorse.bbs_mod.ui.framework.elements.utils.UISplitter;
import mchorse.bbs_mod.ui.utils.Area;
import mchorse.bbs_mod.ui.utils.UIConstants;
import mchorse.bbs_mod.ui.utils.UIStrip;
import mchorse.bbs_mod.ui.utils.icons.Icon;
import mchorse.bbs_mod.ui.utils.icons.Icons;
import mchorse.bbs_mod.utils.Direction;
import mchorse.bbs_mod.utils.MathUtils;
import mchorse.bbs_mod.utils.PNGEncoder;
import mchorse.bbs_mod.utils.StringUtils;
import mchorse.bbs_mod.utils.colors.Colors;
import mchorse.bbs_mod.utils.resources.Pixels;
import org.lwjgl.glfw.GLFW;

import java.io.File;
import java.util.Arrays;
import java.util.function.Consumer;

/**
 * Full 3D Minecraft skin editor modeled after SkinBench's layout, implemented with BBS's
 * native widgets, surface ladder, accent highlights, and icon atlas.
 */
public class UISkinEditorPanel extends UIElement implements UISkinViewport3D.Host, UISkinUvEditor.Host
{
    public enum ViewMode
    {
        SPLIT,
        ONLY_3D,
        ONLY_2D
    }

    private static final int TOP_BAR_H = 20;
    private static final int STATUS_BAR_H = 16;
    private static final int TOOL_RAIL_W = 20;
    private static final int VIEWPORT_BAR_H = 20;
    private static final int MIN_OUTLINER_W = 115;
    private static final int MAX_OUTLINER_W = 220;
    private static final int MIN_RIGHT_W = 165;
    private static final int MAX_RIGHT_W = 360;

    private final Link link;
    private final SkinCanvas canvas;
    private final ToolSettings settings = new ToolSettings();
    private final Consumer<Link> saveCallback;

    private Pose pose = Pose.STAND;
    private ViewMode viewMode = ViewMode.SPLIT;
    private final boolean[] visibility = new boolean[BoxId.ALL.length];
    private boolean[] savedVisibilityBeforeIsolate = null;
    private BoxId isolatedBox = null;

    private boolean showFloorGrid = true;
    private boolean show3dPixelGrid = false;

    private Integer hoverU = null;
    private Integer hoverV = null;
    private BoxId hoverBoxId = null;
    private FaceDir hoverFace = null;

    private String statusMessage = "";
    private long statusExpireMs = 0L;

    /* Layout regions */
    private final UIStrip topBar;
    private final UIScrollView toolRail;
    private final UIElement outlinerPanel;
    private final UIScrollView outlinerList;
    private final UISplitter outlinerSplitter;

    private final UIElement centerPanel;
    private final UIStrip viewportBar;
    private final UISkinViewport3D viewport3D;

    private final UIElement rightPanel;
    private final UISplitter rightSplitter;
    private final UISkinColorPanel colorPanel;
    private final UIElement uvSection;
    private final UIStrip uvToolbar;
    private final UISkinUvEditor uvEditor;

    /* Top bar controls */
    private UIIcon saveBtn;
    private UIIcon undoBtn;
    private UIIcon redoBtn;
    private UITrackpad sizeTrackpad;
    private UITrackpad opacityTrackpad;
    private UIIcon shapeSquareBtn;
    private UIIcon shapeCircleBtn;
    private UIButton bucketModeBtn;
    private UITrackpad bucketTolTrackpad;
    private UIButton rectFillBtn;
    private UIButton shadeModeBtn;
    private UITrackpad shadeStrengthTrackpad;
    private UIIcon mirrorBtn;
    private UIIcon lockFaceBtn;
    private UIToggle overwriteAlphaToggle;
    private UIButton viewSplitBtn;
    private UIButton view3dBtn;
    private UIButton view2dBtn;

    /* Viewport toolbar controls */
    private UIButton modelClassicBtn;
    private UIButton modelSlimBtn;
    private UIButton poseStandBtn;
    private UIButton poseWalkBtn;
    private UIButton poseTPoseBtn;
    private UIIcon vpOverlayBtn;
    private UIIcon vpPixelGridBtn;
    private UIIcon vpFloorGridBtn;
    private UIIcon vpResetCamBtn;

    /* Outliner header controls */
    private UIIcon outlinerOverlayBtn;
    private UIButton outlinerAllBtn;

    /* UV toolbar controls */
    private UIIcon uvGridBtn;
    private UIIcon uvLabelsBtn;
    private UIIcon uvResetBtn;
    private UIIcon uvCopyBtn;
    private UIIcon uvPasteBtn;
    private UIIcon uvFlipHBtn;
    private UIIcon uvFlipVBtn;
    private UIIcon uvClearBtn;

    public static UISkinEditorPanel open(Link link, Consumer<Link> saveCallback)
    {
        Pixels pixels = loadSourcePixels(link);

        if (pixels == null)
        {
            return null;
        }

        SkinCanvas canvas = new SkinCanvas();
        canvas.loadFromPixels(pixels);
        pixels.delete();

        return new UISkinEditorPanel(link, canvas, saveCallback);
    }

    private static Pixels loadSourcePixels(Link link)
    {
        try
        {
            Pixels pixels = BBSModClient.getTextures().getPixels(link);

            if (pixels != null)
            {
                return toRgba(pixels);
            }
        }
        catch (Exception ignored)
        {}

        Texture tex = BBSModClient.getTextures().getTexture(link);

        return tex == null ? null : Texture.pixelsFromTexture(tex);
    }

    private static Pixels toRgba(Pixels pixels)
    {
        if (pixels.bits == 4)
        {
            return pixels;
        }

        Pixels rgba = Pixels.fromSize(pixels.width, pixels.height);

        for (int y = 0; y < pixels.height; y++)
        {
            for (int x = 0; x < pixels.width; x++)
            {
                rgba.setColor(x, y, pixels.getColor(x, y));
            }
        }

        pixels.delete();
        rgba.rewindBuffer();

        return rgba;
    }

    public UISkinEditorPanel(Link link, SkinCanvas canvas, Consumer<Link> saveCallback)
    {
        this.link = link;
        this.canvas = canvas;
        this.saveCallback = saveCallback;

        Arrays.fill(this.visibility, true);

        this.topBar = new UIStrip(TOP_BAR_H);
        this.toolRail = new UIScrollView();
        this.outlinerPanel = new UIElement();
        this.outlinerList = new UIScrollView();
        this.centerPanel = new UIElement();
        this.viewportBar = new UIStrip(VIEWPORT_BAR_H);
        this.viewport3D = new UISkinViewport3D(this);
        this.rightPanel = new UIElement();
        this.colorPanel = new UISkinColorPanel();
        this.uvSection = new UIElement();
        this.uvToolbar = new UIStrip(18);
        this.uvEditor = new UISkinUvEditor(this);

        this.outlinerSplitter = UISplitter.pixels("skin_editor.outliner", 146, MIN_OUTLINER_W, MAX_OUTLINER_W);
        this.rightSplitter = UISplitter.pixels("skin_editor.right", 215, MIN_RIGHT_W, MAX_RIGHT_W);

        this.buildTopBar();
        this.buildToolRail();
        this.buildOutliner();
        this.buildCenterPanel();
        this.buildRightPanel();

        this.outlinerSplitter.measure(this).onChange(this::relayout);
        this.rightSplitter.measure(this).fromEnd().onChange(this::relayout);

        this.add(
            this.topBar,
            this.toolRail,
            this.outlinerPanel,
            this.centerPanel,
            this.rightPanel,
            this.outlinerSplitter,
            this.rightSplitter
        );

        this.registerShortcuts();
        this.refreshToolOptions();
        this.applyViewMode(ViewMode.SPLIT);

        if (canvas.wasConvertedFromLegacy())
        {
            this.setStatus(UIKeys.SKIN_EDITOR_STATUS_CONVERTED.get());
        }
        else if (canvas.wasScaledFromOtherSize())
        {
            this.setStatus(UIKeys.SKIN_EDITOR_STATUS_SCALED.format(
                String.valueOf(canvas.getOriginalWidth()),
                String.valueOf(canvas.getOriginalHeight())
            ).get());
        }
    }

    public Link getLink()
    {
        return this.link;
    }

    public boolean isDirty()
    {
        return this.canvas.isDirty();
    }

    public void cleanUp()
    {
        this.canvas.delete();
    }

    private void buildTopBar()
    {
        this.saveBtn = new UIIcon(() -> this.canvas.isDirty() ? Icons.SAVE : Icons.SAVED, (b) -> this.saveTexture());
        this.saveBtn.tooltip(UIKeys.TEXTURES_SAVE_TOOLTIP, Direction.BOTTOM);

        this.undoBtn = new UIIcon(Icons.UNDO, (b) -> this.undo());
        this.undoBtn.tooltip(UIKeys.SKIN_EDITOR_UNDO, Direction.BOTTOM);

        this.redoBtn = new UIIcon(Icons.REDO, (b) -> this.redo());
        this.redoBtn.tooltip(UIKeys.SKIN_EDITOR_REDO, Direction.BOTTOM);

        this.sizeTrackpad = new UITrackpad((v) -> this.settings.brushSize = MathUtils.clamp(v.intValue(), 1, 8));
        this.sizeTrackpad.integer().limit(1, 8, true);
        this.sizeTrackpad.setValue(this.settings.brushSize);
        this.sizeTrackpad.w(40);
        this.sizeTrackpad.tooltip(UIKeys.TEXTURES_BRUSH_SIZE, Direction.BOTTOM);

        this.shapeSquareBtn = new UIIcon(Icons.SQUARE, (b) -> this.settings.brushShape = BrushShape.SQUARE);
        this.shapeSquareBtn.highlight(() -> this.settings.brushShape == BrushShape.SQUARE, Direction.BOTTOM);
        this.shapeSquareBtn.tooltip(UIKeys.SKIN_EDITOR_SHAPE_SQUARE, Direction.BOTTOM);

        this.shapeCircleBtn = new UIIcon(Icons.CIRCLE, (b) -> this.settings.brushShape = BrushShape.CIRCLE);
        this.shapeCircleBtn.highlight(() -> this.settings.brushShape == BrushShape.CIRCLE, Direction.BOTTOM);
        this.shapeCircleBtn.tooltip(UIKeys.SKIN_EDITOR_SHAPE_CIRCLE, Direction.BOTTOM);

        this.opacityTrackpad = new UITrackpad((v) -> this.settings.opacity = MathUtils.clamp(v.intValue(), 0, 100));
        this.opacityTrackpad.integer().limit(0, 100, true);
        this.opacityTrackpad.setValue(this.settings.opacity);
        this.opacityTrackpad.w(44);
        this.opacityTrackpad.tooltip(UIKeys.SKIN_EDITOR_OPACITY, Direction.BOTTOM);

        this.bucketModeBtn = new UIButton(this.settings.bucketMode.getLabelKey(), (b) ->
        {
            BucketMode[] modes = BucketMode.values();
            int next = (this.settings.bucketMode.ordinal() + 1) % modes.length;

            this.settings.bucketMode = modes[next];
            b.label = this.settings.bucketMode.getLabelKey();
        });
        this.bucketModeBtn.w(68);
        this.bucketModeBtn.tooltip(UIKeys.SKIN_EDITOR_BUCKET_MODE, Direction.BOTTOM);

        this.bucketTolTrackpad = new UITrackpad((v) -> this.settings.bucketTolerance = MathUtils.clamp(v.intValue(), 0, 64));
        this.bucketTolTrackpad.integer().limit(0, 64, true);
        this.bucketTolTrackpad.setValue(this.settings.bucketTolerance);
        this.bucketTolTrackpad.w(42);
        this.bucketTolTrackpad.tooltip(UIKeys.SKIN_EDITOR_BUCKET_TOLERANCE, Direction.BOTTOM);

        this.rectFillBtn = new UIButton(UIKeys.SKIN_EDITOR_RECT_FILLED, (b) ->
        {
            this.settings.rectFilled = !this.settings.rectFilled;
            b.label = this.settings.rectFilled ? UIKeys.SKIN_EDITOR_RECT_FILLED : UIKeys.SKIN_EDITOR_RECT_OUTLINE;
        });
        this.rectFillBtn.w(64);

        this.shadeModeBtn = new UIButton(this.settings.shadeMode.getLabelKey(), (b) ->
        {
            ShadeMode[] modes = ShadeMode.values();
            int next = (this.settings.shadeMode.ordinal() + 1) % modes.length;

            this.settings.shadeMode = modes[next];
            b.label = this.settings.shadeMode.getLabelKey();
        });
        this.shadeModeBtn.w(68);

        this.shadeStrengthTrackpad = new UITrackpad((v) -> this.settings.shadeStrength = MathUtils.clamp(v.intValue(), 1, 64));
        this.shadeStrengthTrackpad.integer().limit(1, 64, true);
        this.shadeStrengthTrackpad.setValue(this.settings.shadeStrength);
        this.shadeStrengthTrackpad.w(42);
        this.shadeStrengthTrackpad.tooltip(UIKeys.SKIN_EDITOR_SHADE_STRENGTH, Direction.BOTTOM);

        this.mirrorBtn = new UIIcon(Icons.FLIP_HORIZONTAL, (b) -> this.settings.mirrorX = !this.settings.mirrorX);
        this.mirrorBtn.highlight(() -> this.settings.mirrorX, Direction.BOTTOM);
        this.mirrorBtn.tooltip(UIKeys.SKIN_EDITOR_MIRROR_X, Direction.BOTTOM);

        this.lockFaceBtn = new UIIcon(() -> this.settings.lockFace ? Icons.LOCKED : Icons.UNLOCKED, (b) -> this.settings.lockFace = !this.settings.lockFace);
        this.lockFaceBtn.highlight(() -> this.settings.lockFace, Direction.BOTTOM);
        this.lockFaceBtn.tooltip(UIKeys.SKIN_EDITOR_LOCK_FACE, Direction.BOTTOM);

        this.overwriteAlphaToggle = new UIToggle(UIKeys.SKIN_EDITOR_OVERWRITE_ALPHA, this.settings.overwriteAlpha, (b) -> this.settings.overwriteAlpha = b.getValue());
        this.overwriteAlphaToggle.h(TOP_BAR_H);

        this.viewSplitBtn = this.createSegmentButton(IKey.constant("2D+3D"), 42, () -> this.viewMode == ViewMode.SPLIT, () -> this.applyViewMode(ViewMode.SPLIT));
        this.view3dBtn = this.createSegmentButton(IKey.constant("3D"), 26, () -> this.viewMode == ViewMode.ONLY_3D, () -> this.applyViewMode(ViewMode.ONLY_3D));
        this.view2dBtn = this.createSegmentButton(IKey.constant("2D"), 26, () -> this.viewMode == ViewMode.ONLY_2D, () -> this.applyViewMode(ViewMode.ONLY_2D));

        this.topBar.add(
            this.saveBtn,
            this.undoBtn,
            this.redoBtn,
            this.sizeTrackpad,
            this.shapeSquareBtn,
            this.shapeCircleBtn,
            this.opacityTrackpad,
            this.bucketModeBtn,
            this.bucketTolTrackpad,
            this.rectFillBtn,
            this.shadeModeBtn,
            this.shadeStrengthTrackpad,
            this.mirrorBtn,
            this.lockFaceBtn,
            this.overwriteAlphaToggle,
            this.viewSplitBtn,
            this.view3dBtn,
            this.view2dBtn
        );
    }

    private UIButton createSegmentButton(IKey label, int width, java.util.function.BooleanSupplier active, Runnable onClick)
    {
        UIButton button = new UIButton(label, (b) -> onClick.run())
        {
            @Override
            public void render(UIContext context)
            {
                super.render(context);

                if (active.getAsBoolean())
                {
                    context.batcher.highlight(this.area, Direction.BOTTOM);
                }
            }
        };

        button.w(width);

        return button;
    }

    private void buildToolRail()
    {
        this.toolRail.scroll.cancelScrolling().noScrollbar();
        this.toolRail.column(0).scroll().vertical();

        this.toolRail.add(
            this.createToolIcon(Icons.BRUSH, PaintTool.BRUSH, "B"),
            this.createToolIcon(Icons.ERASER, PaintTool.ERASER, "E"),
            this.createToolIcon(Icons.BUCKET, PaintTool.BUCKET, "F"),
            this.createToolIcon(Icons.LINE, PaintTool.LINE, "L"),
            this.createToolIcon(Icons.SQUARE, PaintTool.RECTANGLE, "U"),
            this.createToolIcon(Icons.SPRAY, PaintTool.SHADE, "D"),
            this.createToolIcon(Icons.EYEDROPPER, PaintTool.EYEDROPPER, "I"),
            this.createToolIcon(Icons.OUTLINE, PaintTool.SELECTION, "M")
        );
    }

    private UIIcon createToolIcon(Icon icon, PaintTool tool, String hotkey)
    {
        UIIcon button = new UIIcon(icon, (b) -> this.selectTool(tool));

        button.highlight(() -> this.getEffectiveTool() == tool, Direction.LEFT);
        button.tooltip(IKey.constant(tool.getLabelKey().get() + " (" + hotkey + ")"), Direction.RIGHT);

        return button;
    }

    private void buildOutliner()
    {
        this.outlinerOverlayBtn = new UIIcon(Icons.LAYOUT, (b) -> this.toggleAllOverlay());
        this.outlinerOverlayBtn.wh(16, 16);
        this.outlinerOverlayBtn.highlight(this::anyOverlayVisible, Direction.BOTTOM);
        this.outlinerOverlayBtn.tooltip(UIKeys.SKIN_EDITOR_TOGGLE_OVERLAY, Direction.BOTTOM);

        this.outlinerAllBtn = new UIButton(UIKeys.SKIN_EDITOR_ALL_PARTS, (b) -> this.showAllParts());
        this.outlinerAllBtn.wh(34, 16);
        this.outlinerAllBtn.tooltip(UIKeys.SKIN_EDITOR_ALL_PARTS_TOOLTIP, Direction.BOTTOM);

        this.outlinerList.scroll.cancelScrolling();
        this.outlinerList.column(1).stretch().vertical().height(16).padding(2);

        BoxId[][] pairs = new BoxId[][] {
            {BoxId.HEAD, BoxId.HAT},
            {BoxId.TORSO, BoxId.JACKET},
            {BoxId.RIGHT_ARM, BoxId.RIGHT_SLEEVE},
            {BoxId.LEFT_ARM, BoxId.LEFT_SLEEVE},
            {BoxId.RIGHT_LEG, BoxId.RIGHT_PANT},
            {BoxId.LEFT_LEG, BoxId.LEFT_PANT}
        };

        for (BoxId[] pair : pairs)
        {
            this.outlinerList.add(this.createOutlinerRow(pair[0], false));
            this.outlinerList.add(this.createOutlinerRow(pair[1], true));
        }

        this.outlinerPanel.add(this.outlinerOverlayBtn, this.outlinerAllBtn, this.outlinerList);
    }

    private UIElement createOutlinerRow(BoxId boxId, boolean isOverlay)
    {
        UIElement row = new UIElement()
        {
            @Override
            public void render(UIContext context)
            {
                boolean hovered = this.area.isInside(context);
                boolean isolated = UISkinEditorPanel.this.isolatedBox == boxId;

                if (isolated)
                {
                    this.area.render(context.batcher, BBSSettings.accentOverlay(0x36));
                }
                else if (hovered)
                {
                    this.area.render(context.batcher, 0x1AFFFFFF);
                }

                boolean visible = UISkinEditorPanel.this.visibility[boxId.index];
                int textColor = !visible ? Colors.GRAY : (isOverlay ? BBSSettings.primaryColor(0xFF) : Colors.WHITE);
                int textX = this.area.x + (isOverlay ? 12 : 4);
                String prefix = isOverlay ? "\u2022 " : "";

                context.batcher.textShadow(prefix + boxId.getLabelKey().get(), textX, this.area.y + 4, textColor);

                super.render(context);
            }
        };

        row.h(16);

        UIIcon isolateBtn = new UIIcon(Icons.LOOKING, (b) -> this.toggleIsolate(boxId));
        isolateBtn.wh(16, 16);
        isolateBtn.highlight(() -> this.isolatedBox == boxId, Direction.RIGHT);
        isolateBtn.tooltip(UIKeys.SKIN_EDITOR_ISOLATE, Direction.TOP);
        isolateBtn.relative(row).x(1F, -32).y(0);

        UIIcon eyeBtn = new UIIcon(() -> this.visibility[boxId.index] ? Icons.VISIBLE : Icons.INVISIBLE, (b) ->
        {
            this.isolatedBox = null;
            this.savedVisibilityBeforeIsolate = null;
            this.visibility[boxId.index] = !this.visibility[boxId.index];
        });
        eyeBtn.wh(16, 16);
        eyeBtn.tooltip(UIKeys.SKIN_EDITOR_TOGGLE_VISIBILITY, Direction.TOP);
        eyeBtn.relative(row).x(1F, -16).y(0);

        row.add(isolateBtn, eyeBtn);

        return row;
    }

    private void buildCenterPanel()
    {
        this.modelClassicBtn = this.createSegmentButton(IKey.constant("Classic"), 48,
            () -> this.canvas.getModelType() == ModelType.CLASSIC,
            () -> this.canvas.setModelType(ModelType.CLASSIC));
        this.modelSlimBtn = this.createSegmentButton(IKey.constant("Slim"), 36,
            () -> this.canvas.getModelType() == ModelType.SLIM,
            () -> this.canvas.setModelType(ModelType.SLIM));

        this.poseStandBtn = this.createSegmentButton(UIKeys.SKIN_EDITOR_POSE_STAND, 46,
            () -> this.pose == Pose.STAND,
            () -> this.pose = Pose.STAND);
        this.poseWalkBtn = this.createSegmentButton(UIKeys.SKIN_EDITOR_POSE_WALK, 48,
            () -> this.pose == Pose.WALK,
            () -> this.pose = Pose.WALK);
        this.poseTPoseBtn = this.createSegmentButton(UIKeys.SKIN_EDITOR_POSE_TPOSE, 48,
            () -> this.pose == Pose.T_POSE,
            () -> this.pose = Pose.T_POSE);

        this.vpOverlayBtn = new UIIcon(Icons.LAYOUT, (b) -> this.toggleAllOverlay());
        this.vpOverlayBtn.highlight(this::anyOverlayVisible, Direction.BOTTOM);
        this.vpOverlayBtn.tooltip(UIKeys.SKIN_EDITOR_TOGGLE_OVERLAY, Direction.BOTTOM);

        this.vpPixelGridBtn = new UIIcon(Icons.CHECKBOARD, (b) -> this.show3dPixelGrid = !this.show3dPixelGrid);
        this.vpPixelGridBtn.highlight(() -> this.show3dPixelGrid, Direction.BOTTOM);
        this.vpPixelGridBtn.tooltip(UIKeys.SKIN_EDITOR_PIXEL_GRID, Direction.BOTTOM);

        this.vpFloorGridBtn = new UIIcon(Icons.MAZE, (b) -> this.showFloorGrid = !this.showFloorGrid);
        this.vpFloorGridBtn.highlight(() -> this.showFloorGrid, Direction.BOTTOM);
        this.vpFloorGridBtn.tooltip(UIKeys.SKIN_EDITOR_FLOOR_GRID, Direction.BOTTOM);

        this.vpResetCamBtn = new UIIcon(Icons.REFRESH, (b) -> this.viewport3D.resetCamera());
        this.vpResetCamBtn.tooltip(UIKeys.SKIN_EDITOR_RESET_CAMERA, Direction.BOTTOM);

        this.viewportBar.add(
            this.modelClassicBtn,
            this.modelSlimBtn,
            this.poseStandBtn,
            this.poseWalkBtn,
            this.poseTPoseBtn,
            this.vpOverlayBtn,
            this.vpPixelGridBtn,
            this.vpFloorGridBtn,
            this.vpResetCamBtn
        );

        this.centerPanel.add(this.viewportBar, this.viewport3D);
    }

    private void buildRightPanel()
    {
        this.uvGridBtn = new UIIcon(Icons.CHECKBOARD, (b) -> this.uvEditor.toggleGrid());
        this.uvGridBtn.wh(18, 18);
        this.uvGridBtn.highlight(this.uvEditor::isShowGrid, Direction.BOTTOM);
        this.uvGridBtn.tooltip(UIKeys.SKIN_EDITOR_PIXEL_GRID, Direction.BOTTOM);

        this.uvLabelsBtn = new UIIcon(Icons.LAYOUT, (b) -> this.uvEditor.toggleOverlayLabels());
        this.uvLabelsBtn.wh(18, 18);
        this.uvLabelsBtn.highlight(this.uvEditor::isShowOverlayLabels, Direction.BOTTOM);
        this.uvLabelsBtn.tooltip(UIKeys.SKIN_EDITOR_UV_LABELS, Direction.BOTTOM);

        this.uvResetBtn = new UIIcon(Icons.REFRESH, (b) -> this.uvEditor.resetView());
        this.uvResetBtn.wh(18, 18);
        this.uvResetBtn.tooltip(UIKeys.SKIN_EDITOR_RESET_VIEW, Direction.BOTTOM);

        this.uvCopyBtn = new UIIcon(Icons.COPY, (b) ->
        {
            if (this.canvas.copySelection())
            {
                this.setStatus(UIKeys.SKIN_EDITOR_STATUS_COPIED.get());
            }
        });
        this.uvCopyBtn.wh(18, 18);
        this.uvCopyBtn.tooltip(UIKeys.GENERAL_COPY, Direction.BOTTOM);

        this.uvPasteBtn = new UIIcon(Icons.PASTE, (b) ->
        {
            if (this.canvas.pasteSelection())
            {
                this.setStatus(UIKeys.SKIN_EDITOR_STATUS_PASTED.get());
            }
        });
        this.uvPasteBtn.wh(18, 18);
        this.uvPasteBtn.tooltip(UIKeys.GENERAL_PASTE, Direction.BOTTOM);

        this.uvFlipHBtn = new UIIcon(Icons.FLIP_HORIZONTAL, (b) -> this.canvas.flipSelectionHorizontal());
        this.uvFlipHBtn.wh(18, 18);
        this.uvFlipHBtn.tooltip(UIKeys.TEXTURES_MACROS_FLIP_H, Direction.BOTTOM);

        this.uvFlipVBtn = new UIIcon(Icons.FLIP_VERTICAL, (b) -> this.canvas.flipSelectionVertical());
        this.uvFlipVBtn.wh(18, 18);
        this.uvFlipVBtn.tooltip(UIKeys.TEXTURES_MACROS_FLIP_V, Direction.BOTTOM);

        this.uvClearBtn = new UIIcon(Icons.TRASH, (b) -> this.canvas.clearSelectionPixels());
        this.uvClearBtn.wh(18, 18);
        this.uvClearBtn.tooltip(UIKeys.TEXTURES_MACROS_CLEAR, Direction.BOTTOM);

        this.uvToolbar.add(
            this.uvGridBtn,
            this.uvLabelsBtn,
            this.uvResetBtn,
            this.uvCopyBtn,
            this.uvPasteBtn,
            this.uvFlipHBtn,
            this.uvFlipVBtn,
            this.uvClearBtn
        );

        this.uvSection.add(this.uvToolbar, this.uvEditor);
        this.rightPanel.add(this.colorPanel, this.uvSection);
    }

    private void registerShortcuts()
    {
        IKey cat = UIKeys.TEXTURES_KEYS_CATEGORY;

        this.keys().register(Keys.SAVE, this::saveTexture).inside().category(cat);
        this.keys().register(Keys.UNDO, this::undo).inside().category(cat);
        this.keys().register(Keys.REDO, this::redo).inside().category(cat);
        this.keys().register(Keys.COPY, () ->
        {
            if (this.canvas.copySelection())
            {
                this.setStatus(UIKeys.SKIN_EDITOR_STATUS_COPIED.get());
            }
        }).inside().category(cat);
        this.keys().register(Keys.PASTE, () ->
        {
            if (this.canvas.pasteSelection())
            {
                this.setStatus(UIKeys.SKIN_EDITOR_STATUS_PASTED.get());
            }
        }).inside().category(cat);
        this.keys().register(Keys.DELETE, this.canvas::clearSelectionPixels).inside().category(cat);
    }

    @Override
    public boolean subKeyPressed(UIContext context)
    {
        if (this.area.isInside(context) && !context.isFocused())
        {
            if (context.isPressed(GLFW.GLFW_KEY_B))
            {
                this.selectTool(PaintTool.BRUSH);
                return true;
            }
            if (context.isPressed(GLFW.GLFW_KEY_E))
            {
                this.selectTool(PaintTool.ERASER);
                return true;
            }
            if (context.isPressed(GLFW.GLFW_KEY_F))
            {
                this.selectTool(PaintTool.BUCKET);
                return true;
            }
            if (context.isPressed(GLFW.GLFW_KEY_L))
            {
                this.selectTool(PaintTool.LINE);
                return true;
            }
            if (context.isPressed(GLFW.GLFW_KEY_U))
            {
                this.selectTool(PaintTool.RECTANGLE);
                return true;
            }
            if (context.isPressed(GLFW.GLFW_KEY_D))
            {
                this.selectTool(PaintTool.SHADE);
                return true;
            }
            if (context.isPressed(GLFW.GLFW_KEY_I))
            {
                this.selectTool(PaintTool.EYEDROPPER);
                return true;
            }
            if (context.isPressed(GLFW.GLFW_KEY_M))
            {
                this.selectTool(PaintTool.SELECTION);
                return true;
            }
            if (context.isPressed(GLFW.GLFW_KEY_X))
            {
                this.colorPanel.swapColors();
                return true;
            }
            if (context.isPressed(GLFW.GLFW_KEY_LEFT_BRACKET))
            {
                this.settings.brushSize = Math.max(1, this.settings.brushSize - 1);
                this.sizeTrackpad.setValue(this.settings.brushSize);
                return true;
            }
            if (context.isPressed(GLFW.GLFW_KEY_RIGHT_BRACKET))
            {
                this.settings.brushSize = Math.min(8, this.settings.brushSize + 1);
                this.sizeTrackpad.setValue(this.settings.brushSize);
                return true;
            }
            if (context.isPressed(GLFW.GLFW_KEY_ESCAPE) && this.canvas.getSelection() != null)
            {
                this.canvas.setSelection(null);
                return true;
            }
        }

        return super.subKeyPressed(context);
    }

    private void selectTool(PaintTool tool)
    {
        this.settings.tool = tool;
        this.refreshToolOptions();
    }

    private void refreshToolOptions()
    {
        PaintTool tool = this.settings.tool;
        boolean strokeTool = tool == PaintTool.BRUSH || tool == PaintTool.ERASER || tool == PaintTool.LINE;
        boolean opacityTool = tool == PaintTool.BRUSH || tool == PaintTool.ERASER || tool == PaintTool.BUCKET
            || tool == PaintTool.LINE || tool == PaintTool.RECTANGLE;
        boolean bucketTool = tool == PaintTool.BUCKET;
        boolean rectTool = tool == PaintTool.RECTANGLE;
        boolean shadeTool = tool == PaintTool.SHADE;

        this.sizeTrackpad.setVisible(strokeTool || shadeTool);
        this.shapeSquareBtn.setVisible(strokeTool);
        this.shapeCircleBtn.setVisible(strokeTool);
        this.opacityTrackpad.setVisible(opacityTool);
        this.bucketModeBtn.setVisible(bucketTool);
        this.bucketTolTrackpad.setVisible(bucketTool);
        this.rectFillBtn.setVisible(rectTool);
        this.shadeModeBtn.setVisible(shadeTool);
        this.shadeStrengthTrackpad.setVisible(shadeTool);

        this.topBar.resize();
    }

    private void applyViewMode(ViewMode mode)
    {
        this.viewMode = mode;

        if (mode == ViewMode.ONLY_2D)
        {
            this.uvEditor.removeFromParent();
            this.centerPanel.add(this.uvEditor);
            this.viewport3D.setVisible(false);
            this.viewportBar.setVisible(false);
            this.uvSection.setVisible(false);
            this.uvEditor.setVisible(true);
        }
        else
        {
            this.uvEditor.removeFromParent();
            this.uvSection.add(this.uvEditor);
            this.viewport3D.setVisible(true);
            this.viewportBar.setVisible(true);
            this.uvSection.setVisible(mode == ViewMode.SPLIT);
            this.uvEditor.setVisible(mode == ViewMode.SPLIT);
        }

        this.relayout();
    }

    @Override
    protected void afterResizeApplied()
    {
        super.afterResizeApplied();
        this.relayout();
    }

    private void relayout()
    {
        int x = this.area.x;
        int y = this.area.y;
        int w = this.area.w;
        int h = this.area.h;

        if (w <= 0 || h <= 0)
        {
            return;
        }

        int bodyY = y + TOP_BAR_H;
        int bodyH = Math.max(0, h - TOP_BAR_H - STATUS_BAR_H);

        this.topBar.area.set(x, y, w, TOP_BAR_H);

        /* Right panel width */
        int rightW = MathUtils.clamp(this.rightSplitter.getPixels(), MIN_RIGHT_W, Math.min(MAX_RIGHT_W, w / 2));
        int outlinerW = MathUtils.clamp(this.outlinerSplitter.getPixels(), MIN_OUTLINER_W, Math.min(MAX_OUTLINER_W, Math.max(MIN_OUTLINER_W, w - TOOL_RAIL_W - rightW - 120)));

        this.toolRail.area.set(x, bodyY, TOOL_RAIL_W, bodyH);
        this.outlinerPanel.area.set(x + TOOL_RAIL_W, bodyY, outlinerW, bodyH);
        this.outlinerOverlayBtn.area.set(this.outlinerPanel.area.ex() - 54, bodyY + 2, 16, 16);
        this.outlinerAllBtn.area.set(this.outlinerPanel.area.ex() - 36, bodyY + 2, 34, 16);
        this.outlinerList.area.set(this.outlinerPanel.area.x, bodyY + 20, outlinerW, Math.max(0, bodyH - 20));
        this.outlinerList.resize();

        int centerX = this.outlinerPanel.area.ex() + 1;
        int centerW = Math.max(60, w - (centerX - x) - rightW - 1);

        this.centerPanel.area.set(centerX, bodyY, centerW, bodyH);
        this.viewportBar.area.set(centerX, bodyY, centerW, VIEWPORT_BAR_H);

        if (this.viewMode == ViewMode.ONLY_2D)
        {
            this.uvEditor.area.set(centerX, bodyY, centerW, bodyH);
        }
        else
        {
            this.viewport3D.area.set(centerX, bodyY + VIEWPORT_BAR_H, centerW, Math.max(0, bodyH - VIEWPORT_BAR_H));
        }

        int rightX = x + w - rightW;

        this.rightPanel.area.set(rightX, bodyY, rightW, bodyH);

        int colorH = this.colorPanel.getPreferredHeight(rightW);
        int maxColorH = this.viewMode == ViewMode.SPLIT ? Math.max(120, bodyH - 140) : bodyH;
        colorH = Math.min(colorH, maxColorH);

        this.colorPanel.area.set(rightX, bodyY, rightW, colorH);
        this.colorPanel.resize();

        if (this.viewMode == ViewMode.SPLIT)
        {
            int uvY = bodyY + colorH + 14;
            int uvH = Math.max(40, bodyH - (uvY - bodyY));

            this.uvSection.area.set(rightX, uvY, rightW, uvH);
            this.uvToolbar.area.set(rightX + 4, uvY, rightW - 8, 18);
            this.uvEditor.area.set(rightX, uvY + 20, rightW, Math.max(20, uvH - 20));
        }

        this.outlinerSplitter.area.set(this.outlinerPanel.area.ex() - 3, bodyY + bodyH / 2 - 20, 6, 40);
        this.rightSplitter.area.set(this.rightPanel.area.x - 3, bodyY + bodyH / 2 - 20, 6, 40);

        this.topBar.resize();
        this.toolRail.resize();
        this.viewportBar.resize();
        this.uvToolbar.resize();
    }

    private boolean anyOverlayVisible()
    {
        for (BoxId id : BoxId.ALL)
        {
            if (id.layer == SkinLayerType.OVERLAY && this.visibility[id.index])
            {
                return true;
            }
        }

        return false;
    }

    private void toggleAllOverlay()
    {
        boolean next = !this.anyOverlayVisible();

        this.isolatedBox = null;
        this.savedVisibilityBeforeIsolate = null;

        for (BoxId id : BoxId.ALL)
        {
            if (id.layer == SkinLayerType.OVERLAY)
            {
                this.visibility[id.index] = next;
            }
        }
    }

    private void toggleIsolate(BoxId target)
    {
        if (this.isolatedBox == target)
        {
            if (this.savedVisibilityBeforeIsolate != null)
            {
                System.arraycopy(this.savedVisibilityBeforeIsolate, 0, this.visibility, 0, this.visibility.length);
            }
            else
            {
                Arrays.fill(this.visibility, true);
            }

            this.isolatedBox = null;
            this.savedVisibilityBeforeIsolate = null;
        }
        else
        {
            if (this.savedVisibilityBeforeIsolate == null)
            {
                this.savedVisibilityBeforeIsolate = Arrays.copyOf(this.visibility, this.visibility.length);
            }

            Arrays.fill(this.visibility, false);
            this.visibility[target.index] = true;
            this.isolatedBox = target;
        }
    }

    private void showAllParts()
    {
        Arrays.fill(this.visibility, true);
        this.isolatedBox = null;
        this.savedVisibilityBeforeIsolate = null;
    }

    private void undo()
    {
        if (this.canvas.undo())
        {
            this.setStatus(UIKeys.SKIN_EDITOR_UNDO.get());
        }
    }

    private void redo()
    {
        if (this.canvas.redo())
        {
            this.setStatus(UIKeys.SKIN_EDITOR_REDO.get());
        }
    }

    public void saveTexture()
    {
        if (!Link.isAssets(this.link) || !this.link.path.endsWith(".png"))
        {
            if (this.getContext() != null)
            {
                this.getContext().notifyError(UIKeys.TEXTURES_SAVE_WRONG_PATH);
            }

            return;
        }

        File file = BBSMod.getAssetsPath(this.link.path);

        if (this.link.path.contains("/"))
        {
            file.getParentFile().mkdirs();
        }

        Pixels out = this.canvas.toPixels();

        try
        {
            PNGEncoder.writeToFile(out, file);
            BBSModClient.getTextures().delete(this.link);
            BBSModClient.getTextures().getExtruder().delete(this.link);
            BBSResources.markAssetsChanged();
            this.canvas.setDirty(false);

            if (this.saveCallback != null)
            {
                this.saveCallback.accept(this.link);
            }

            if (this.getContext() != null)
            {
                this.getContext().notifySuccess(UIKeys.TEXTURES_SAVE_NOTIFICATION.format(file.getName()));
            }
        }
        catch (Exception e)
        {
            e.printStackTrace();

            if (this.getContext() != null)
            {
                this.getContext().notifyError(UIKeys.TEXTURES_EXPORT_OVERLAY_ERROR.format(file.getName()));
            }
        }
        finally
        {
            out.delete();
        }
    }

    private void setStatus(String message)
    {
        this.statusMessage = message;
        this.statusExpireMs = System.currentTimeMillis() + 3500L;
    }

    @Override
    public SkinCanvas getCanvas()
    {
        return this.canvas;
    }

    @Override
    public ToolSettings getToolSettings()
    {
        return this.settings;
    }

    @Override
    public PaintTool getEffectiveTool()
    {
        if (Window.isAltPressed())
        {
            return PaintTool.EYEDROPPER;
        }

        return this.settings.tool;
    }

    @Override
    public Pose getPose()
    {
        return this.pose;
    }

    @Override
    public boolean[] getVisibility()
    {
        return this.visibility;
    }

    @Override
    public boolean isShowFloorGrid()
    {
        return this.showFloorGrid;
    }

    @Override
    public boolean isShowPixelGrid()
    {
        return this.show3dPixelGrid;
    }

    @Override
    public int getPrimaryColor()
    {
        return this.colorPanel.getPrimaryColor();
    }

    @Override
    public void pickColor(int colorArgb)
    {
        this.colorPanel.setPrimaryColor(colorArgb, true);
    }

    @Override
    public void onHoverChanged(Integer u, Integer v, BoxId boxId, FaceDir face)
    {
        this.hoverU = u;
        this.hoverV = v;
        this.hoverBoxId = boxId;
        this.hoverFace = face;
    }

    @Override
    public Integer getHoverU()
    {
        return this.hoverU;
    }

    @Override
    public Integer getHoverV()
    {
        return this.hoverV;
    }

    @Override
    public void onCanvasModified()
    {}

    @Override
    public void render(UIContext context)
    {
        if (this.topBar.area.w != this.area.w || this.topBar.area.x != this.area.x || this.topBar.area.y != this.area.y)
        {
            this.relayout();
        }

        int chrome = BBSSettings.chromeSurface();
        int divider = 0x26FFFFFF;

        /* Base backdrop & chrome surfaces matching BBS panels */
        this.area.render(context.batcher, BBSSettings.baseSurface());
        this.topBar.area.render(context.batcher, chrome);
        this.toolRail.area.render(context.batcher, chrome);
        this.outlinerPanel.area.render(context.batcher, chrome);
        this.rightPanel.area.render(context.batcher, chrome);

        if (this.viewportBar.isVisible())
        {
            this.viewportBar.area.render(context.batcher, chrome);
        }

        /* Outliner header text */
        context.batcher.textShadow(
            UIKeys.SKIN_EDITOR_PANEL_BODY_PARTS.get(),
            this.outlinerPanel.area.x + 5,
            this.outlinerPanel.area.y + 6,
            Colors.LIGHTER_GRAY
        );

        /* 2D UV section title in Split mode */
        if (this.viewMode == ViewMode.SPLIT)
        {
            context.batcher.box(
                this.rightPanel.area.x + 4,
                this.uvSection.area.y - 12,
                this.rightPanel.area.ex() - 4,
                this.uvSection.area.y - 11,
                divider
            );
            context.batcher.textShadow(
                UIKeys.SKIN_EDITOR_PANEL_UV.get(),
                this.rightPanel.area.x + 6,
                this.uvSection.area.y - 9,
                Colors.LIGHTER_GRAY
            );
        }

        /* Thin structural dividers */
        context.batcher.box(this.area.x, this.topBar.area.ey() - 1, this.area.ex(), this.topBar.area.ey(), divider);
        context.batcher.box(this.toolRail.area.ex() - 1, this.toolRail.area.y, this.toolRail.area.ex(), this.toolRail.area.ey(), divider);
        context.batcher.box(this.outlinerPanel.area.ex() - 1, this.outlinerPanel.area.y, this.outlinerPanel.area.ex(), this.outlinerPanel.area.ey(), divider);
        context.batcher.box(this.rightPanel.area.x, this.rightPanel.area.y, this.rightPanel.area.x + 1, this.rightPanel.area.ey(), divider);

        this.undoBtn.setEnabled(this.canvas.canUndo());
        this.redoBtn.setEnabled(this.canvas.canRedo());
        this.uvPasteBtn.setEnabled(this.canvas.hasClipboard());

        super.render(context);

        this.renderStatusBar(context);
    }

    private void renderStatusBar(UIContext context)
    {
        Area statusArea = new Area();
        statusArea.set(this.area.x, this.area.ey() - STATUS_BAR_H, this.area.w, STATUS_BAR_H);

        statusArea.render(context.batcher, BBSSettings.chromeSurface());
        context.batcher.box(statusArea.x, statusArea.y, statusArea.ex(), statusArea.y + 1, 0x26FFFFFF);

        FontRenderer font = context.batcher.getFont();
        String fileName = StringUtils.fileName(this.link.path) + (this.canvas.isDirty() ? " *" : "");
        String left = fileName + "   " + this.canvas.getModelType().fullLabel();

        context.batcher.textShadow(left, statusArea.x + 6, statusArea.y + 4, Colors.LIGHTER_GRAY);

        String right = "";

        if (this.statusMessage != null && !this.statusMessage.isEmpty() && System.currentTimeMillis() < this.statusExpireMs)
        {
            right = this.statusMessage;
        }
        else if (this.hoverU != null && this.hoverV != null)
        {
            StringBuilder sb = new StringBuilder();
            sb.append("UV (").append(this.hoverU).append(", ").append(this.hoverV).append(")");

            if (this.hoverBoxId != null)
            {
                sb.append(" — ").append(this.hoverBoxId.getLabelKey().get());
            }

            if (this.hoverFace != null)
            {
                sb.append(" \u00B7 ").append(this.hoverFace.getLabelKey().get());
            }

            right = sb.toString();
        }

        if (!right.isEmpty())
        {
            int rw = font.getWidth(right);

            context.batcher.textShadow(right, statusArea.ex() - rw - 6, statusArea.y + 4, Colors.GRAY);
        }
    }
}
