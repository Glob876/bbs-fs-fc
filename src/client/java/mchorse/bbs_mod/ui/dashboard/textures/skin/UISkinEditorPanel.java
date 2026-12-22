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
import mchorse.bbs_mod.ui.framework.elements.UISection;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIButton;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIChoiceButton;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIIcon;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIToggle;
import mchorse.bbs_mod.ui.framework.elements.input.UISliderTrackpad;
import mchorse.bbs_mod.ui.framework.elements.input.UITrackpad;
import mchorse.bbs_mod.ui.framework.elements.utils.FontRenderer;
import mchorse.bbs_mod.ui.framework.elements.utils.UILabel;
import mchorse.bbs_mod.ui.framework.elements.utils.UISplitter;
import mchorse.bbs_mod.ui.utils.Area;
import mchorse.bbs_mod.ui.utils.UI;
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
import java.util.HashMap;
import java.util.Map;
import java.util.function.Consumer;

/**
 * 3D Minecraft skin editor styled and laid out after {@code UITexturePainter}:
 * left collapsible 2D UV panel, central 3D viewport, right column with scrollable
 * color/tool options above the body-parts list (mirroring layers), and a 20px tool
 * strip along the far right edge.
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
    private static final int PANEL_HEADER_H = 20;
    private static final int UV_TOOLBAR_H = 18;
    private static final int MIN_UV_W = 140;
    private static final int MAX_UV_W = 420;
    private static final int MIN_OPTIONS_W = 155;
    private static final int MAX_OPTIONS_W = 320;
    private static final float OPTIONS_HEIGHT_FRACTION = 0.62F;

    private static final Map<String, Boolean> SECTION_FOLDS = new HashMap<>();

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

    /* Layout regions (matching UITexturePainter) */
    private final UIElement topBar;
    private final UIElement uvSection;
    private final UILabel uvHeader;
    private final UIStrip uvToolbar;
    private final UISkinUvEditor uvEditor;
    private final UISplitter uvSplitter;

    private final UIElement centerPanel;
    private final UISkinViewport3D viewport3D;

    private final UIElement optionsHost;
    private final UISplitter optionsSplitter;
    private final UIScrollView options;
    private final UISkinColorPanel colorPanel;
    private final UISection toolOptionsSection;

    private final UIElement outlinerPanel;
    private final UILabel outlinerHeader;
    private final UIScrollView outlinerList;
    private final UIElement outlinerControls;

    private final UIScrollView toolRail;

    /* Top bar controls */
    private UIIcon saveBtn;
    private UIIcon undoBtn;
    private UIIcon redoBtn;
    private UIChoiceButton<ViewMode> viewModeChoice;
    private UIChoiceButton<ModelType> modelTypeChoice;
    private UIChoiceButton<Pose> poseChoice;
    private UIIcon vpOverlayBtn;
    private UIIcon vpPixelGridBtn;
    private UIIcon vpFloorGridBtn;
    private UIIcon vpResetCamBtn;

    /* Tool option controls (in right options column) */
    private UIElement sizeRow;
    private UITrackpad sizeTrackpad;
    private UIElement shapeRow;
    private UIChoiceButton<BrushShape> brushShapeChoice;
    private UIElement opacityRow;
    private UISliderTrackpad opacitySlider;
    private UIElement bucketModeRow;
    private UIChoiceButton<BucketMode> bucketModeChoice;
    private UIElement bucketTolRow;
    private UITrackpad bucketTolTrackpad;
    private UIToggle rectFillToggle;
    private UIElement shadeModeRow;
    private UIChoiceButton<ShadeMode> shadeModeChoice;
    private UIElement shadeStrengthRow;
    private UITrackpad shadeStrengthTrackpad;
    private UIToggle mirrorToggle;
    private UIToggle lockFaceToggle;
    private UIToggle overwriteAlphaToggle;

    /* Outliner controls */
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

        this.topBar = new UIElement();
        this.uvSection = new UIElement();
        this.uvHeader = UI.label(UIKeys.SKIN_EDITOR_PANEL_UV).background();
        this.uvHeader.labelAnchor(0.5F, 0.5F);
        this.uvToolbar = new UIStrip(UV_TOOLBAR_H);
        this.uvEditor = new UISkinUvEditor(this);

        this.centerPanel = new UIElement();
        this.viewport3D = new UISkinViewport3D(this);

        this.optionsHost = new UIElement();
        this.options = UI.scrollView(UIConstants.MARGIN, UIConstants.SCROLL_PADDING);
        this.options.scroll.cancelScrolling();
        this.colorPanel = new UISkinColorPanel();
        this.toolOptionsSection = new UISection(UIKeys.TEXTURES_TOOLS_BRUSH).remember(SECTION_FOLDS, "tool_options", true);

        this.outlinerPanel = new UIElement();
        this.outlinerHeader = UI.label(UIKeys.SKIN_EDITOR_PANEL_BODY_PARTS).background();
        this.outlinerHeader.labelAnchor(0.5F, 0.5F);
        this.outlinerList = UI.scrollView(UIConstants.MARGIN, 2);
        this.outlinerControls = new UIElement();

        this.toolRail = new UIScrollView();

        this.uvSplitter = UISplitter.pixels("skin_editor.uv", 220, MIN_UV_W, MAX_UV_W);
        this.optionsSplitter = UISplitter.pixels("skin_editor.options", 200, MIN_OPTIONS_W, MAX_OPTIONS_W);

        this.buildTopBar();
        this.buildUvPanel();
        this.buildCenterPanel();
        this.buildOptionsHost();
        this.buildOutliner();
        this.buildToolRail();

        this.topBar.relative(this).xy(0, 0).w(1F).h(TOP_BAR_H);
        this.toolRail.relative(this).x(1F).y(TOP_BAR_H).w(TOOL_RAIL_W).h(1F, -TOP_BAR_H - STATUS_BAR_H).anchorX(1F);
        this.optionsHost.relative(this).x(1F, -TOOL_RAIL_W).y(TOP_BAR_H).w(this.optionsSplitter.getPixels()).h(1F, -TOP_BAR_H - STATUS_BAR_H).anchorX(1F);
        this.uvSection.relative(this).xy(0, TOP_BAR_H).w(this.uvSplitter.getPixels()).h(1F, -TOP_BAR_H - STATUS_BAR_H);
        this.centerPanel.relative(this.uvSection).x(1F).y(0).wTo(this.optionsHost.area, 0F).h(1F);

        this.uvHeader.relative(this.uvSection).xy(0, 0).w(1F).h(PANEL_HEADER_H);
        this.uvToolbar.relative(this.uvSection).xy(UIConstants.MARGIN, PANEL_HEADER_H).w(1F, -UIConstants.MARGIN * 2).h(UV_TOOLBAR_H);
        this.uvEditor.relative(this.uvSection).xy(0, PANEL_HEADER_H + UV_TOOLBAR_H).w(1F).h(1F, -(PANEL_HEADER_H + UV_TOOLBAR_H));

        this.viewport3D.relative(this.centerPanel).xy(0, 0).w(1F).h(1F);

        this.options.relative(this.optionsHost).xy(0, 0).w(1F).h(OPTIONS_HEIGHT_FRACTION);
        this.outlinerPanel.relative(this.optionsHost).xy(0, OPTIONS_HEIGHT_FRACTION).w(1F).h(1F - OPTIONS_HEIGHT_FRACTION);

        this.uvSplitter.measure(this.uvSection, this).onChange(this::relayout);
        this.optionsSplitter.measure(this.optionsHost, this).fromEnd().onChange(this::relayout);
        this.uvSplitter.relative(this.uvSection).x(1F).y(0.5F).w(6).h(40).anchor(0.5F, 0.5F);
        this.optionsSplitter.relative(this.optionsHost).x(0F).y(0.5F).w(6).h(40).anchor(0.5F, 0.5F);

        /* uvSection and optionsHost must precede centerPanel because centerPanel sizes itself between them. */
        this.add(
            this.topBar,
            this.toolRail,
            this.optionsHost,
            this.uvSection,
            this.centerPanel,
            this.uvSplitter,
            this.optionsSplitter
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
        this.topBar.row(2).height(TOP_BAR_H - 2).padding(1);

        this.saveBtn = new UIIcon(() -> this.canvas.isDirty() ? Icons.SAVE : Icons.SAVED, (b) -> this.saveTexture());
        this.saveBtn.wh(18, 18);
        this.saveBtn.tooltip(UIKeys.TEXTURES_SAVE_TOOLTIP, Direction.BOTTOM);

        this.undoBtn = new UIIcon(Icons.UNDO, (b) -> this.undo());
        this.undoBtn.wh(18, 18);
        this.undoBtn.tooltip(UIKeys.SKIN_EDITOR_UNDO, Direction.BOTTOM);

        this.redoBtn = new UIIcon(Icons.REDO, (b) -> this.redo());
        this.redoBtn.wh(18, 18);
        this.redoBtn.tooltip(UIKeys.SKIN_EDITOR_REDO, Direction.BOTTOM);

        this.viewModeChoice = new UIChoiceButton<>(
            Arrays.asList(ViewMode.values()),
            (mode) -> switch (mode)
            {
                case SPLIT -> Icons.LAYOUT;
                case ONLY_3D -> Icons.SPHERE;
                case ONLY_2D -> Icons.IMAGE;
            },
            (mode) -> switch (mode)
            {
                case SPLIT -> IKey.constant("2D+3D");
                case ONLY_3D -> IKey.constant("3D");
                case ONLY_2D -> IKey.constant("2D");
            }
        );
        this.viewModeChoice.setValue(this.viewMode).callback(this::applyViewMode);
        this.viewModeChoice.w(74).h(18);

        this.modelTypeChoice = new UIChoiceButton<>(
            Arrays.asList(ModelType.values()),
            (type) -> Icons.USER,
            (type) -> IKey.constant(type == ModelType.SLIM ? "Slim" : "Classic")
        );
        this.modelTypeChoice.setValue(this.canvas.getModelType()).callback(this.canvas::setModelType);
        this.modelTypeChoice.w(74).h(18);

        this.poseChoice = new UIChoiceButton<>(
            Arrays.asList(Pose.values()),
            (p) -> Icons.POSE,
            (p) -> switch (p)
            {
                case STAND -> UIKeys.SKIN_EDITOR_POSE_STAND;
                case WALK -> UIKeys.SKIN_EDITOR_POSE_WALK;
                case T_POSE -> UIKeys.SKIN_EDITOR_POSE_TPOSE;
            }
        );
        this.poseChoice.setValue(this.pose).callback((p) -> this.pose = p);
        this.poseChoice.w(82).h(18);

        this.vpOverlayBtn = new UIIcon(Icons.LAYOUT, (b) -> this.toggleAllOverlay());
        this.vpOverlayBtn.wh(18, 18);
        this.vpOverlayBtn.highlight(this::anyOverlayVisible, Direction.BOTTOM);
        this.vpOverlayBtn.tooltip(UIKeys.SKIN_EDITOR_TOGGLE_OVERLAY, Direction.BOTTOM);

        this.vpPixelGridBtn = new UIIcon(Icons.CHECKBOARD, (b) -> this.show3dPixelGrid = !this.show3dPixelGrid);
        this.vpPixelGridBtn.wh(18, 18);
        this.vpPixelGridBtn.highlight(() -> this.show3dPixelGrid, Direction.BOTTOM);
        this.vpPixelGridBtn.tooltip(UIKeys.SKIN_EDITOR_PIXEL_GRID, Direction.BOTTOM);

        this.vpFloorGridBtn = new UIIcon(Icons.MAZE, (b) -> this.showFloorGrid = !this.showFloorGrid);
        this.vpFloorGridBtn.wh(18, 18);
        this.vpFloorGridBtn.highlight(() -> this.showFloorGrid, Direction.BOTTOM);
        this.vpFloorGridBtn.tooltip(UIKeys.SKIN_EDITOR_FLOOR_GRID, Direction.BOTTOM);

        this.vpResetCamBtn = new UIIcon(Icons.REFRESH, (b) -> this.viewport3D.resetCamera());
        this.vpResetCamBtn.wh(18, 18);
        this.vpResetCamBtn.tooltip(UIKeys.SKIN_EDITOR_RESET_CAMERA, Direction.BOTTOM);

        this.topBar.add(
            this.saveBtn,
            this.undoBtn,
            this.redoBtn,
            this.viewModeChoice,
            this.modelTypeChoice,
            this.poseChoice,
            this.vpOverlayBtn,
            this.vpPixelGridBtn,
            this.vpFloorGridBtn,
            this.vpResetCamBtn
        );
    }

    private void buildUvPanel()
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

        this.uvSection.add(this.uvHeader, this.uvToolbar, this.uvEditor);
    }

    private void buildCenterPanel()
    {
        this.centerPanel.add(this.viewport3D);
    }

    private void buildOptionsHost()
    {
        this.sizeTrackpad = new UITrackpad((v) -> this.settings.brushSize = MathUtils.clamp(v.intValue(), 1, 8));
        this.sizeTrackpad.integer().limit(1, 8, true);
        this.sizeTrackpad.setValue(this.settings.brushSize);

        this.brushShapeChoice = new UIChoiceButton<>(
            Arrays.asList(BrushShape.values()),
            (shape) -> shape == BrushShape.CIRCLE ? Icons.CIRCLE : Icons.SQUARE,
            (shape) -> shape == BrushShape.CIRCLE ? UIKeys.SKIN_EDITOR_SHAPE_CIRCLE : UIKeys.SKIN_EDITOR_SHAPE_SQUARE
        );
        this.brushShapeChoice.setValue(this.settings.brushShape).callback((shape) -> this.settings.brushShape = shape);
        this.brushShapeChoice.h(UIConstants.CONTROL_HEIGHT);

        this.opacitySlider = new UISliderTrackpad((v) -> this.settings.opacity = MathUtils.clamp(v.intValue(), 0, 100));
        this.opacitySlider.integer().limit(0, 100, true);
        this.opacitySlider.setValue(this.settings.opacity);

        this.bucketModeChoice = new UIChoiceButton<>(
            Arrays.asList(BucketMode.values()),
            (mode) -> Icons.BUCKET,
            BucketMode::getLabelKey
        );
        this.bucketModeChoice.setValue(this.settings.bucketMode).callback((mode) -> this.settings.bucketMode = mode);
        this.bucketModeChoice.h(UIConstants.CONTROL_HEIGHT);

        this.bucketTolTrackpad = new UITrackpad((v) -> this.settings.bucketTolerance = MathUtils.clamp(v.intValue(), 0, 64));
        this.bucketTolTrackpad.integer().limit(0, 64, true);
        this.bucketTolTrackpad.setValue(this.settings.bucketTolerance);

        this.rectFillToggle = new UIToggle(UIKeys.SKIN_EDITOR_RECT_FILLED, this.settings.rectFilled, (b) -> this.settings.rectFilled = b.getValue());
        this.rectFillToggle.h(UIConstants.CONTROL_HEIGHT);

        this.shadeModeChoice = new UIChoiceButton<>(
            Arrays.asList(ShadeMode.values()),
            (mode) -> Icons.SPRAY,
            ShadeMode::getLabelKey
        );
        this.shadeModeChoice.setValue(this.settings.shadeMode).callback((mode) -> this.settings.shadeMode = mode);
        this.shadeModeChoice.h(UIConstants.CONTROL_HEIGHT);

        this.shadeStrengthTrackpad = new UITrackpad((v) -> this.settings.shadeStrength = MathUtils.clamp(v.intValue(), 1, 64));
        this.shadeStrengthTrackpad.integer().limit(1, 64, true);
        this.shadeStrengthTrackpad.setValue(this.settings.shadeStrength);

        this.mirrorToggle = new UIToggle(UIKeys.SKIN_EDITOR_MIRROR_X, this.settings.mirrorX, (b) -> this.settings.mirrorX = b.getValue());
        this.mirrorToggle.h(UIConstants.CONTROL_HEIGHT);

        this.lockFaceToggle = new UIToggle(UIKeys.SKIN_EDITOR_LOCK_FACE, this.settings.lockFace, (b) -> this.settings.lockFace = b.getValue());
        this.lockFaceToggle.h(UIConstants.CONTROL_HEIGHT);

        this.overwriteAlphaToggle = new UIToggle(UIKeys.SKIN_EDITOR_OVERWRITE_ALPHA, this.settings.overwriteAlpha, (b) -> this.settings.overwriteAlpha = b.getValue());
        this.overwriteAlphaToggle.h(UIConstants.CONTROL_HEIGHT);

        this.sizeRow = UI.labelRow(UIKeys.TEXTURES_BRUSH_SIZE, this.sizeTrackpad);
        this.shapeRow = UI.labelRow(UIKeys.SKIN_EDITOR_SHAPE_SQUARE, this.brushShapeChoice);
        this.opacityRow = UI.labelRow(UIKeys.SKIN_EDITOR_OPACITY, this.opacitySlider);
        this.bucketModeRow = UI.labelRow(UIKeys.SKIN_EDITOR_BUCKET_MODE, this.bucketModeChoice);
        this.bucketTolRow = UI.labelRow(UIKeys.SKIN_EDITOR_BUCKET_TOLERANCE, this.bucketTolTrackpad);
        this.shadeModeRow = UI.labelRow(UIKeys.SKIN_EDITOR_TOOL_SHADE, this.shadeModeChoice);
        this.shadeStrengthRow = UI.labelRow(UIKeys.SKIN_EDITOR_SHADE_STRENGTH, this.shadeStrengthTrackpad);

        this.toolOptionsSection.fields.add(
            this.sizeRow,
            this.shapeRow,
            this.opacityRow,
            this.bucketModeRow,
            this.bucketTolRow,
            this.rectFillToggle,
            this.shadeModeRow,
            this.shadeStrengthRow,
            this.mirrorToggle,
            this.lockFaceToggle,
            this.overwriteAlphaToggle
        );

        this.options.add(this.colorPanel, this.toolOptionsSection);
        this.optionsHost.add(this.options, this.outlinerPanel);
    }

    private void buildOutliner()
    {
        this.outlinerHeader.relative(this.outlinerPanel).xy(0, 0).w(1F).h(PANEL_HEADER_H);

        this.outlinerOverlayBtn = new UIIcon(Icons.LAYOUT, (b) -> this.toggleAllOverlay());
        this.outlinerOverlayBtn.wh(UIConstants.CONTROL_HEIGHT, UIConstants.CONTROL_HEIGHT);
        this.outlinerOverlayBtn.highlight(this::anyOverlayVisible, Direction.BOTTOM);
        this.outlinerOverlayBtn.tooltip(UIKeys.SKIN_EDITOR_TOGGLE_OVERLAY, Direction.TOP);

        this.outlinerAllBtn = new UIButton(UIKeys.SKIN_EDITOR_ALL_PARTS, (b) -> this.showAllParts());
        this.outlinerAllBtn.h(UIConstants.CONTROL_HEIGHT);
        this.outlinerAllBtn.tooltip(UIKeys.SKIN_EDITOR_ALL_PARTS_TOOLTIP, Direction.TOP);

        this.outlinerControls.row(UIConstants.MARGIN).preferred(1).height(UIConstants.CONTROL_HEIGHT);
        this.outlinerControls.add(this.outlinerOverlayBtn, this.outlinerAllBtn);
        this.outlinerControls.relative(this.outlinerPanel)
            .x(UIConstants.MARGIN)
            .y(1F, -UIConstants.CONTROL_HEIGHT - 5)
            .w(1F, -UIConstants.MARGIN * 2)
            .h(UIConstants.CONTROL_HEIGHT);

        this.outlinerList.scroll.cancelScrolling();
        this.outlinerList.column(1).stretch().vertical().scroll().height(16).padding(2);
        this.outlinerList.relative(this.outlinerPanel).y(PANEL_HEADER_H).w(1F).hTo(this.outlinerControls.area, 0F, -4);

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

        this.outlinerPanel.add(this.outlinerHeader, this.outlinerControls, this.outlinerList);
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

    private void buildToolRail()
    {
        this.toolRail.scroll.cancelScrolling().noScrollbar();
        this.toolRail.scroll.scrollSpeed = 5;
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

        button.highlight(() -> this.getEffectiveTool() == tool, Direction.RIGHT);
        button.tooltip(IKey.constant(tool.getLabelKey().get() + " (" + hotkey + ")"), Direction.LEFT);

        return button;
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

        this.toolOptionsSection.title(tool.getLabelKey());

        this.sizeRow.setVisible(strokeTool || shadeTool);
        this.shapeRow.setVisible(strokeTool);
        this.opacityRow.setVisible(opacityTool);
        this.bucketModeRow.setVisible(bucketTool);
        this.bucketTolRow.setVisible(bucketTool);
        this.rectFillToggle.setVisible(rectTool);
        this.shadeModeRow.setVisible(shadeTool);
        this.shadeStrengthRow.setVisible(shadeTool);

        this.options.resize();
    }

    private void applyViewMode(ViewMode mode)
    {
        this.viewMode = mode;

        if (this.viewModeChoice != null)
        {
            this.viewModeChoice.setValue(mode);
        }

        if (mode == ViewMode.ONLY_2D)
        {
            this.uvEditor.removeFromParent();
            this.uvEditor.relative(this.centerPanel).xy(0, 0).w(1F).h(1F);
            this.centerPanel.add(this.uvEditor);

            this.viewport3D.setVisible(false);
            this.uvSection.setVisible(false);
            this.uvSplitter.setVisible(false);
            this.uvEditor.setVisible(true);
        }
        else if (mode == ViewMode.ONLY_3D)
        {
            this.uvEditor.removeFromParent();
            this.uvEditor.relative(this.uvSection).xy(0, PANEL_HEADER_H + UV_TOOLBAR_H).w(1F).h(1F, -(PANEL_HEADER_H + UV_TOOLBAR_H));
            this.uvSection.add(this.uvEditor);

            this.viewport3D.setVisible(true);
            this.uvSection.setVisible(false);
            this.uvSplitter.setVisible(false);
            this.uvEditor.setVisible(false);
        }
        else
        {
            this.uvEditor.removeFromParent();
            this.uvEditor.relative(this.uvSection).xy(0, PANEL_HEADER_H + UV_TOOLBAR_H).w(1F).h(1F, -(PANEL_HEADER_H + UV_TOOLBAR_H));
            this.uvSection.add(this.uvEditor);

            this.viewport3D.setVisible(true);
            this.uvSection.setVisible(true);
            this.uvSplitter.setVisible(true);
            this.uvEditor.setVisible(true);
        }

        this.relayout();
    }

    @Override
    protected void afterResizeApplied()
    {
        this.updateFlexSizes();
        super.afterResizeApplied();
    }

    private void updateFlexSizes()
    {
        int w = this.area.w;
        int h = this.area.h;

        if (w <= 0 || h <= 0)
        {
            return;
        }

        int optionsW = MathUtils.clamp(
            this.optionsSplitter.getPixels(),
            MIN_OPTIONS_W,
            Math.min(MAX_OPTIONS_W, Math.max(MIN_OPTIONS_W, w / 2))
        );
        this.optionsHost.w(optionsW);

        if (this.viewMode == ViewMode.SPLIT)
        {
            int maxUvW = Math.max(MIN_UV_W, w - TOOL_RAIL_W - optionsW - 140);
            int uvW = MathUtils.clamp(this.uvSplitter.getPixels(), MIN_UV_W, Math.min(MAX_UV_W, maxUvW));
            this.uvSection.w(uvW);
        }
        else
        {
            this.uvSection.w(0);
        }

        int colorH = this.colorPanel.getPreferredHeight(Math.max(120, optionsW - UIConstants.MARGIN * 2 - 4));
        this.colorPanel.h(colorH);
    }

    private void relayout()
    {
        this.updateFlexSizes();

        if (this.area.w > 0 && this.area.h > 0)
        {
            this.resize();
        }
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
        int chrome = BBSSettings.chromeSurface();

        /* Surfaces matching UITexturePainter: base backdrop for canvas, chrome for tool strip and columns. */
        this.area.render(context.batcher, BBSSettings.baseSurface());
        this.topBar.area.render(context.batcher, chrome);
        this.toolRail.area.render(context.batcher, chrome);
        this.optionsHost.area.render(context.batcher, chrome);

        if (this.uvSection.isVisible())
        {
            this.uvSection.area.render(context.batcher, chrome);
        }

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
