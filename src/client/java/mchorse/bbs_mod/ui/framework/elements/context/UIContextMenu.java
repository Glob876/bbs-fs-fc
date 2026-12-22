package mchorse.bbs_mod.ui.framework.elements.context;

import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.UIElement;
import mchorse.bbs_mod.ui.framework.elements.utils.EventPropagation;
import mchorse.bbs_mod.ui.framework.elements.utils.UIAnimation;
import mchorse.bbs_mod.ui.framework.elements.utils.UIViewportStack;
import mchorse.bbs_mod.ui.utils.Area;
import mchorse.bbs_mod.utils.MathUtils;
import mchorse.bbs_mod.utils.colors.Colors;
import org.lwjgl.glfw.GLFW;

public abstract class UIContextMenu extends UIElement
{
    private static final Area ANCHOR_BOUNDS = new Area();

    protected UIElement anchor;
    protected boolean openUpward;
    protected final UIAnimation.OvershootFloat openAnimation = new UIAnimation.OvershootFloat(UIAnimation.DROPDOWN_OPEN_DURATION_NANOS, UIAnimation.DROPDOWN_BACK_OUT_ARGS);
    private boolean openAnimationStarted;

    public UIContextMenu()
    {
        super();

        this.eventPropagataion(EventPropagation.BLOCK_INSIDE);
    }

    public UIContextMenu anchorTo(UIElement anchor)
    {
        this.anchor = anchor;

        return this;
    }

    public UIElement getAnchor()
    {
        return this.anchor;
    }

    protected Area getAnchorScreenBounds()
    {
        if (this.anchor == null)
        {
            return null;
        }

        UIViewportStack stack = new UIViewportStack();
        stack.applyFromElement(this.anchor);

        ANCHOR_BOUNDS.set(
            stack.globalX(this.anchor.area.x),
            stack.globalY(this.anchor.area.y),
            this.anchor.area.w,
            this.anchor.area.h
        );

        return ANCHOR_BOUNDS;
    }

    public abstract boolean isEmpty();

    /**
     * Close this menu now that whatever was picked in it has run — unless that very thing has
     * already opened another menu in its place.
     *
     * <p>Picking a row ends the menu, so every path that runs an action closes it afterwards.
     * But some actions <em>are</em> "open the next menu", and by then this one is no longer the
     * menu on screen, it is the one parked behind the new one. Tearing it down there would
     * leave the step back with nowhere to return to.</p>
     */
    public void dismiss()
    {
        UIContext context = this.getContext();

        if (context == null || context.contextMenu == this)
        {
            this.removeFromParent();
        }
    }

    /**
     * Leaving the screen takes the whole chain along: a menu this one was opened over is parked
     * out of sight and has no way of its own to notice that it is no longer wanted.
     */
    @Override
    public void removeFromParent()
    {
        UIContext context = this.getContext();

        super.removeFromParent();

        if (context != null)
        {
            context.dismissContextMenu(this);
        }
    }

    /**
     * Set mouse coordinate
     *
     * In this method for subclasses, you should setup the resizer
     */
    public abstract void setMouse(UIContext context);

    @Override
    public boolean subMouseClicked(UIContext context)
    {
        if (!this.area.isInside(context))
        {
            Area anchorBounds = this.getAnchorScreenBounds();
            boolean clickedAnchor = anchorBounds != null && anchorBounds.isInside(context);

            this.removeFromParent();

            if (clickedAnchor)
            {
                return true;
            }
        }

        return super.subMouseClicked(context);
    }

    @Override
    public boolean subKeyPressed(UIContext context)
    {
        if (context.isPressed(GLFW.GLFW_KEY_ESCAPE))
        {
            this.removeFromParent();

            return true;
        }

        return super.subKeyPressed(context);
    }

    @Override
    public void render(UIContext context)
    {
        if (!this.openAnimationStarted)
        {
            this.openAnimationStarted = true;
            this.openAnimation.start(0F, 1F);
        }

        float progress = Math.max(0F, this.openAnimation.sample());
        float visibleHeight = Math.max(2F, this.area.h * progress);
        float drawTop = this.openUpward ? (this.area.ey() - visibleHeight) : this.area.y;
        float drawBottom = this.openUpward ? this.area.ey() : (this.area.y + visibleHeight);
        float shadowAlpha = MathUtils.clamp(progress * 1.4F, 0F, 1F);

        this.renderBackground(context, this.area.x, Math.round(drawTop), this.area.ex(), Math.round(drawBottom), shadowAlpha);

        int clipTop = this.openUpward ? Math.max(this.area.y, Math.round(drawTop)) : this.area.y;
        int clipBottom = this.openUpward ? this.area.ey() : Math.min(this.area.ey(), Math.round(drawBottom));
        int clipHeight = Math.max(0, clipBottom - clipTop);

        if (clipHeight > 0)
        {
            context.batcher.clip(this.area.x, clipTop, this.area.w, clipHeight, context);
            this.renderBackgroundContent(context);
            super.render(context);
            context.batcher.unclip(context);
        }
    }

    /**
     * Render extra menu visuals behind child elements and inside the open-animation clip.
     */
    protected void renderBackgroundContent(UIContext context)
    {}

    /**
     * Legacy background hook kept for compatibility.
     * Subclasses drawing extra content inside the animated menu should override
     * {@link #renderBackgroundContent(UIContext)} instead.
     */
    protected void renderBackground(UIContext context)
    {
        this.renderBackground(context, this.area.x, this.area.y, this.area.ex(), this.area.ey(), 1F);
    }

    protected void renderBackground(UIContext context, int x1, int y1, int x2, int y2, float alpha)
    {
        int opaqueShadow = Colors.mulA(BBSSettings.panelShadowOpaqueColor(), alpha);
        int transparentShadow = Colors.mulA(BBSSettings.panelShadowTransparentColor(), alpha);

        context.batcher.dropShadow(x1, y1, x2, y2, 10, opaqueShadow, transparentShadow);
        context.batcher.box(x1, y1, x2, y2, BBSSettings.raisedSurface());

        if (this.anchor != null)
        {
            int borderColor = Colors.setA(BBSSettings.primaryColor.get() & Colors.RGB, 0.35F * alpha);

            context.batcher.outline(x1, y1, x2, y2, borderColor);
        }
    }
}
