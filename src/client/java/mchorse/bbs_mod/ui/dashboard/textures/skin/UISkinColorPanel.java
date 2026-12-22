package mchorse.bbs_mod.ui.dashboard.textures.skin;

import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.UIElement;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIIcon;
import mchorse.bbs_mod.ui.framework.elements.input.UISliderTrackpad;
import mchorse.bbs_mod.ui.framework.elements.input.text.UITextbox;
import mchorse.bbs_mod.ui.utils.Area;
import mchorse.bbs_mod.ui.utils.UIConstants;
import mchorse.bbs_mod.ui.utils.icons.Icons;
import mchorse.bbs_mod.utils.Direction;
import mchorse.bbs_mod.utils.MathUtils;
import mchorse.bbs_mod.utils.colors.Color;
import mchorse.bbs_mod.utils.colors.Colors;

import java.util.ArrayList;
import java.util.List;

/**
 * Inline color picker panel styled directly after BBS's {@code UIColorPicker} (HSV square,
 * hue slider, primary/secondary swatches, swap button, hex input, alpha slider, skin palette,
 * and recent colors).
 */
public class UISkinColorPanel extends UIElement
{
    private static final int HUE_WIDTH = 12;
    private static final int GAP = 4;
    private static final int SWATCH_SIZE = 16;
    private static final int PALETTE_CELL = 11;
    private static final int PALETTE_GAP = 2;
    private static final int MAX_RECENT = 10;

    private static final int[] DEFAULT_PALETTE = new int[] {
        0xFF1F232A, 0xFF3E4452, 0xFF7D8596, 0xFFF2F4F8, 0xFFF1C9A5, 0xFFD6A37A, 0xFFA66E4E, 0xFF5A3B2B,
        0xFFE5484D, 0xFFF59E0B, 0xFFFACC15, 0xFF22C55E, 0xFF06B6D4, 0xFF3B82F6, 0xFF8B5CF6, 0xFFEC4899
    };

    private static final int DRAG_NONE = 0;
    private static final int DRAG_HSV = 1;
    private static final int DRAG_HUE = 2;

    private int primaryColor = 0xFF3B82F6;
    private int secondaryColor = 0xFFFFFFFF;
    private final Color hsv = new Color();
    private final Color tempColor = new Color();
    private final Color tempColor2 = new Color();
    private final List<Integer> recentColors = new ArrayList<>();

    private final Area hsvArea = new Area();
    private final Area hueArea = new Area();
    private final Area primaryArea = new Area();
    private final Area secondaryArea = new Area();
    private final Area paletteArea = new Area();
    private final Area recentArea = new Area();

    private final UIIcon swapButton;
    private final UITextbox hexInput;
    private final UISliderTrackpad alphaSlider;

    private int dragging = DRAG_NONE;
    private boolean updatingControls = false;

    public UISkinColorPanel()
    {
        this.swapButton = new UIIcon(Icons.EXCHANGE, (b) -> this.swapColors());
        this.swapButton.wh(SWATCH_SIZE, SWATCH_SIZE);
        this.swapButton.tooltip(UIKeys.SKIN_EDITOR_SWAP_COLORS, Direction.BOTTOM);

        this.hexInput = new UITextbox(9, this::onHexChanged);
        this.hexInput.h(SWATCH_SIZE);

        this.alphaSlider = new UISliderTrackpad(this::onAlphaChanged);
        this.alphaSlider.integer().limit(0, 100, true).setValue(100);
        this.alphaSlider.h(UIConstants.CONTROL_HEIGHT);

        this.add(this.swapButton, this.hexInput, this.alphaSlider);

        this.setPrimaryColor(this.primaryColor, false);
        this.pushRecent(0xFFF1C9A5);
        this.pushRecent(0xFF5A3B2B);
        this.pushRecent(0xFF3B82F6);
        this.pushRecent(0xFF3E4452);
        this.pushRecent(0xFFFFFFFF);
    }

    public int getPrimaryColor()
    {
        return this.primaryColor;
    }

    public int getSecondaryColor()
    {
        return this.secondaryColor;
    }

    public void setPrimaryColor(int argb, boolean remember)
    {
        this.primaryColor = argb;

        float r = ((argb >>> 16) & 0xFF) / 255.0F;
        float g = ((argb >>> 8) & 0xFF) / 255.0F;
        float b = (argb & 0xFF) / 255.0F;
        int alphaPercent = Math.round((((argb >>> 24) & 0xFF) / 255.0F) * 100.0F);

        Colors.RGBtoHSV(this.hsv, r, g, b);

        this.updatingControls = true;
        this.hexInput.setText(String.format("#%06X", argb & 0x00FFFFFF));
        this.alphaSlider.setValue(alphaPercent);
        this.updatingControls = false;

        if (remember)
        {
            this.pushRecent(argb | 0xFF000000);
        }
    }

    public void swapColors()
    {
        int temp = this.primaryColor;

        this.setPrimaryColor(this.secondaryColor, false);
        this.secondaryColor = temp;
    }

    private void pushRecent(int argbOpaque)
    {
        this.recentColors.removeIf((c) -> c == argbOpaque);
        this.recentColors.add(0, argbOpaque);

        while (this.recentColors.size() > MAX_RECENT)
        {
            this.recentColors.remove(this.recentColors.size() - 1);
        }
    }

    private void applyFromHsv()
    {
        Colors.HSVtoRGB(this.tempColor, this.hsv.r, this.hsv.g, this.hsv.b);
        int alphaByte = (this.primaryColor >>> 24) & 0xFF;
        int rgb = this.tempColor.getRGBColor() & 0x00FFFFFF;

        this.primaryColor = (alphaByte << 24) | rgb;

        this.updatingControls = true;
        this.hexInput.setText(String.format("#%06X", rgb));
        this.updatingControls = false;
    }

    private void onHexChanged(String text)
    {
        if (this.updatingControls || text == null)
        {
            return;
        }

        String cleaned = text.trim();

        if (cleaned.startsWith("#"))
        {
            cleaned = cleaned.substring(1);
        }

        if (cleaned.length() != 6)
        {
            return;
        }

        try
        {
            int rgb = Integer.parseInt(cleaned, 16) & 0x00FFFFFF;
            int alphaByte = (this.primaryColor >>> 24) & 0xFF;

            this.primaryColor = (alphaByte << 24) | rgb;
            Colors.RGBtoHSV(
                this.hsv,
                ((rgb >>> 16) & 0xFF) / 255.0F,
                ((rgb >>> 8) & 0xFF) / 255.0F,
                (rgb & 0xFF) / 255.0F
            );
            this.pushRecent(0xFF000000 | rgb);
        }
        catch (NumberFormatException ignored)
        {}
    }

    private void onAlphaChanged(double value)
    {
        if (this.updatingControls)
        {
            return;
        }

        int alphaByte = MathUtils.clamp((int) Math.round((value / 100.0) * 255.0), 0, 255);

        this.primaryColor = (alphaByte << 24) | (this.primaryColor & 0x00FFFFFF);
    }

    private void layoutAreas()
    {
        int x = this.area.x + 6;
        int y = this.area.y + 16;
        int innerW = Math.max(80, this.area.w - 12);

        int hsvW = Math.max(40, innerW - HUE_WIDTH - GAP);
        int hsvH = MathUtils.clamp(hsvW / 2, 52, 82);

        this.hsvArea.set(x, y, hsvW, hsvH);
        this.hueArea.set(this.hsvArea.ex() + GAP, y, HUE_WIDTH, hsvH);

        int rowY = this.hsvArea.ey() + 6;
        int localRowY = rowY - this.area.y;

        this.primaryArea.set(x, rowY, SWATCH_SIZE, SWATCH_SIZE);
        this.swapButton.relative(this).xy((this.primaryArea.ex() + 3) - this.area.x, localRowY).wh(SWATCH_SIZE, SWATCH_SIZE);
        this.swapButton.area.set(this.primaryArea.ex() + 3, rowY, SWATCH_SIZE, SWATCH_SIZE);
        this.secondaryArea.set(this.swapButton.area.ex() + 3, rowY, SWATCH_SIZE, SWATCH_SIZE);

        int hexX = this.secondaryArea.ex() + 5;
        int hexW = Math.max(44, x + innerW - hexX);

        int prevHexX = this.hexInput.area.x;
        int prevHexY = this.hexInput.area.y;
        int prevHexW = this.hexInput.area.w;
        int prevHexH = this.hexInput.area.h;

        this.hexInput.relative(this).xy(hexX - this.area.x, localRowY).wh(hexW, SWATCH_SIZE);
        this.hexInput.area.set(hexX, rowY, hexW, SWATCH_SIZE);

        if (prevHexX != hexX || prevHexY != rowY || prevHexW != hexW || prevHexH != SWATCH_SIZE)
        {
            this.hexInput.resize();
        }

        int alphaY = rowY + SWATCH_SIZE + 5;
        int alphaLabelW = 40;
        int alphaW = Math.max(40, innerW - alphaLabelW);

        this.alphaSlider.relative(this).xy((x + alphaLabelW) - this.area.x, alphaY - this.area.y).wh(alphaW, UIConstants.CONTROL_HEIGHT);
        this.alphaSlider.area.set(x + alphaLabelW, alphaY, alphaW, UIConstants.CONTROL_HEIGHT);

        int paletteY = alphaY + UIConstants.CONTROL_HEIGHT + 14;
        int perRow = Math.max(1, (innerW + PALETTE_GAP) / (PALETTE_CELL + PALETTE_GAP));
        int paletteRows = (DEFAULT_PALETTE.length + perRow - 1) / perRow;
        int paletteH = paletteRows * PALETTE_CELL + Math.max(0, paletteRows - 1) * PALETTE_GAP;

        this.paletteArea.set(x, paletteY, innerW, paletteH);

        int recentY = paletteY + paletteH + 14;
        int recentRows = Math.max(1, (this.recentColors.size() + perRow - 1) / perRow);
        int recentH = recentRows * PALETTE_CELL + Math.max(0, recentRows - 1) * PALETTE_GAP;

        this.recentArea.set(x, recentY, innerW, recentH);
    }

    public int getPreferredHeight(int width)
    {
        int innerW = Math.max(80, width - 12);
        int hsvW = Math.max(40, innerW - HUE_WIDTH - GAP);
        int hsvH = MathUtils.clamp(hsvW / 2, 52, 82);
        int perRow = Math.max(1, (innerW + PALETTE_GAP) / (PALETTE_CELL + PALETTE_GAP));
        int paletteRows = (DEFAULT_PALETTE.length + perRow - 1) / perRow;
        int paletteH = paletteRows * PALETTE_CELL + Math.max(0, paletteRows - 1) * PALETTE_GAP;
        int recentRows = Math.max(1, (Math.max(1, this.recentColors.size()) + perRow - 1) / perRow);
        int recentH = recentRows * PALETTE_CELL + Math.max(0, recentRows - 1) * PALETTE_GAP;

        return 16 + hsvH + 6 + SWATCH_SIZE + 5 + UIConstants.CONTROL_HEIGHT + 14 + paletteH + 14 + recentH + 8;
    }

    private int hitPaletteGrid(Area area, int count, int mouseX, int mouseY)
    {
        if (!area.isInside(mouseX, mouseY))
        {
            return -1;
        }

        int perRow = Math.max(1, (area.w + PALETTE_GAP) / (PALETTE_CELL + PALETTE_GAP));
        int col = (mouseX - area.x) / (PALETTE_CELL + PALETTE_GAP);
        int row = (mouseY - area.y) / (PALETTE_CELL + PALETTE_GAP);

        if (col < 0 || col >= perRow || row < 0)
        {
            return -1;
        }

        int localX = (mouseX - area.x) % (PALETTE_CELL + PALETTE_GAP);
        int localY = (mouseY - area.y) % (PALETTE_CELL + PALETTE_GAP);

        if (localX >= PALETTE_CELL || localY >= PALETTE_CELL)
        {
            return -1;
        }

        int index = row * perRow + col;

        return index >= 0 && index < count ? index : -1;
    }

    @Override
    public boolean subMouseClicked(UIContext context)
    {
        this.layoutAreas();

        if (super.subMouseClicked(context))
        {
            return true;
        }

        if (context.mouseButton != 0)
        {
            return false;
        }

        if (this.hsvArea.isInside(context))
        {
            this.dragging = DRAG_HSV;
            this.updateHsvFromPointer(context.mouseX, context.mouseY);

            return true;
        }

        if (this.hueArea.isInside(context))
        {
            this.dragging = DRAG_HUE;
            this.updateHueFromPointer(context.mouseY);

            return true;
        }

        if (this.secondaryArea.isInside(context))
        {
            this.swapColors();

            return true;
        }

        int paletteIndex = this.hitPaletteGrid(this.paletteArea, DEFAULT_PALETTE.length, context.mouseX, context.mouseY);

        if (paletteIndex >= 0)
        {
            int alphaByte = (this.primaryColor >>> 24) & 0xFF;
            int rgb = DEFAULT_PALETTE[paletteIndex] & 0x00FFFFFF;

            this.setPrimaryColor((alphaByte << 24) | rgb, true);

            return true;
        }

        int recentIndex = this.hitPaletteGrid(this.recentArea, this.recentColors.size(), context.mouseX, context.mouseY);

        if (recentIndex >= 0)
        {
            int alphaByte = (this.primaryColor >>> 24) & 0xFF;
            int rgb = this.recentColors.get(recentIndex) & 0x00FFFFFF;

            this.setPrimaryColor((alphaByte << 24) | rgb, false);

            return true;
        }

        return false;
    }

    @Override
    public boolean subMouseReleased(UIContext context)
    {
        if (this.dragging != DRAG_NONE)
        {
            this.dragging = DRAG_NONE;
            this.pushRecent(this.primaryColor | 0xFF000000);

            return true;
        }

        return super.subMouseReleased(context);
    }

    private void updateHsvFromPointer(int mouseX, int mouseY)
    {
        float s = MathUtils.clamp((mouseX - this.hsvArea.x) / (float) Math.max(1, this.hsvArea.w), 0.0F, 1.0F);
        float v = MathUtils.clamp(1.0F - (mouseY - this.hsvArea.y) / (float) Math.max(1, this.hsvArea.h), 0.0F, 1.0F);

        this.hsv.g = s;
        this.hsv.b = v;
        this.applyFromHsv();
    }

    private void updateHueFromPointer(int mouseY)
    {
        float h = MathUtils.clamp((mouseY - this.hueArea.y) / (float) Math.max(1, this.hueArea.h), 0.0F, 1.0F);

        this.hsv.r = h;
        this.applyFromHsv();
    }

    @Override
    public void render(UIContext context)
    {
        this.layoutAreas();

        if (this.dragging == DRAG_HSV)
        {
            this.updateHsvFromPointer(context.mouseX, context.mouseY);
        }
        else if (this.dragging == DRAG_HUE)
        {
            this.updateHueFromPointer(context.mouseY);
        }

        int x = this.area.x + 6;
        int sectionTitleColor = Colors.LIGHTER_GRAY;

        context.batcher.textShadow(UIKeys.SKIN_EDITOR_PANEL_COLOR.get(), x, this.area.y + 4, sectionTitleColor);

        /* HSV well matching UIColorPicker */
        context.batcher.box(this.hsvArea.x - 1, this.hsvArea.y - 1, this.hueArea.ex() + 1, this.hsvArea.ey() + 1, BBSSettings.deepSurface());

        int hueColor = Colors.HSVtoRGB(this.tempColor, this.hsv.r, 1.0F, 1.0F).getARGBColor();

        context.batcher.gradientHBox(this.hsvArea.x, this.hsvArea.y, this.hsvArea.ex(), this.hsvArea.ey(), Colors.WHITE, hueColor);
        context.batcher.gradientVBox(this.hsvArea.x, this.hsvArea.y, this.hsvArea.ex(), this.hsvArea.ey(), 0x00000000, Colors.A100);

        float markerX = this.hsvArea.x + this.hsv.g * this.hsvArea.w;
        float markerY = this.hsvArea.y + (1.0F - this.hsv.b) * this.hsvArea.h;

        context.batcher.outline(markerX - 3, markerY - 3, markerX + 3, markerY + 3, Colors.A100, 1);
        context.batcher.outline(markerX - 2, markerY - 2, markerX + 2, markerY + 2, Colors.WHITE, 1);

        /* Hue bar */
        for (int i = 0; i < 6; i++)
        {
            float a = i / 6.0F;
            float b = (i + 1) / 6.0F;
            int top = Colors.HSVtoRGB(this.tempColor, a, 1.0F, 1.0F).getARGBColor();
            int bottom = Colors.HSVtoRGB(this.tempColor2, b, 1.0F, 1.0F).getARGBColor();

            context.batcher.gradientVBox(
                this.hueArea.x,
                this.hueArea.y + this.hueArea.h * a,
                this.hueArea.ex(),
                this.hueArea.y + this.hueArea.h * b,
                top,
                bottom
            );
        }

        float hueY = this.hueArea.y + this.hsv.r * this.hueArea.h;

        context.batcher.box(this.hueArea.x - 1, hueY - 1, this.hueArea.ex() + 1, hueY + 2, Colors.A100);
        context.batcher.box(this.hueArea.x, hueY, this.hueArea.ex(), hueY + 1, Colors.WHITE);

        /* Primary and secondary swatches */
        this.renderSwatch(context, this.primaryArea, this.primaryColor, true);
        this.renderSwatch(context, this.secondaryArea, this.secondaryColor, false);

        /* Alpha label */
        context.batcher.textShadow(UIKeys.SKIN_EDITOR_ALPHA.get(), x, this.alphaSlider.area.y + 4, Colors.GRAY);

        /* Palette & recent grids */
        context.batcher.textShadow(UIKeys.SKIN_EDITOR_PALETTE.get(), x, this.paletteArea.y - 10, Colors.GRAY);
        this.renderColorGrid(context, this.paletteArea, DEFAULT_PALETTE, DEFAULT_PALETTE.length);

        context.batcher.textShadow(UIKeys.COLOR_RECENT.get(), x, this.recentArea.y - 10, Colors.GRAY);
        int[] recentArray = new int[this.recentColors.size()];

        for (int i = 0; i < recentArray.length; i++)
        {
            recentArray[i] = this.recentColors.get(i);
        }

        this.renderColorGrid(context, this.recentArea, recentArray, recentArray.length);

        super.render(context);
    }

    private void renderSwatch(UIContext context, Area area, int colorArgb, boolean primary)
    {
        context.batcher.iconArea(Icons.CHECKBOARD, area.x, area.y, area.w, area.h);
        context.batcher.box(area.x, area.y, area.ex(), area.ey(), colorArgb);
        context.batcher.outline(area.x, area.y, area.ex(), area.ey(), primary ? BBSSettings.primaryColor(0xFF) : 0x80FFFFFF, 1);
    }

    private void renderColorGrid(UIContext context, Area area, int[] colors, int count)
    {
        int perRow = Math.max(1, (area.w + PALETTE_GAP) / (PALETTE_CELL + PALETTE_GAP));

        for (int i = 0; i < count; i++)
        {
            int col = i % perRow;
            int row = i / perRow;
            int cx = area.x + col * (PALETTE_CELL + PALETTE_GAP);
            int cy = area.y + row * (PALETTE_CELL + PALETTE_GAP);
            int c = colors[i];
            boolean selected = (c & 0x00FFFFFF) == (this.primaryColor & 0x00FFFFFF);

            context.batcher.box(cx, cy, cx + PALETTE_CELL, cy + PALETTE_CELL, c | 0xFF000000);
            context.batcher.outline(
                cx,
                cy,
                cx + PALETTE_CELL,
                cy + PALETTE_CELL,
                selected ? BBSSettings.primaryColor(0xFF) : 0x40000000,
                1
            );
        }
    }
}
