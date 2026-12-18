package mchorse.bbs_mod.ui.framework.elements.buttons;

import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.context.UISimpleContextMenu;
import mchorse.bbs_mod.ui.framework.elements.utils.UIAnimation;
import mchorse.bbs_mod.ui.utils.UIConstants;
import mchorse.bbs_mod.ui.utils.UIUtils;
import mchorse.bbs_mod.ui.utils.context.ContextMenuManager;
import mchorse.bbs_mod.ui.utils.icons.Icons;
import mchorse.bbs_mod.utils.colors.Colors;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;

public class UICirculate extends UIClickable<UICirculate>
{
    public IKey label;

    public boolean custom;
    public int customColor;

    protected List<IKey> labels = new ArrayList<>();
    protected Set<Integer> disabled = new HashSet<>();
    protected int value = 0;

    private boolean opened;
    private final UIAnimation.SmoothFloat hoverAnimation = new UIAnimation.SmoothFloat();
    private final UIAnimation.SmoothFloat openTintAnimation = new UIAnimation.SmoothFloat();
    private final UIAnimation.OvershootFloat chevronAnimation = new UIAnimation.OvershootFloat(UIAnimation.DROPDOWN_OPEN_DURATION_NANOS, UIAnimation.DROPDOWN_BACK_OUT_ARGS);

    public UICirculate(Consumer<UICirculate> callback)
    {
        super(callback);

        this.h(UIConstants.CONTROL_HEIGHT);
    }

    public UICirculate color(int color)
    {
        this.custom = true;
        this.customColor = color & Colors.RGB;

        return this;
    }

    public List<IKey> getLabels()
    {
        return this.labels;
    }

    public void addLabel(IKey label)
    {
        if (this.labels.isEmpty())
        {
            this.label = label;
        }

        this.labels.add(label);
    }

    public void disable(int value)
    {
        if (this.disabled.size() < this.labels.size())
        {
            this.disabled.add(value);
        }
    }

    public int getValue()
    {
        return this.value;
    }

    public String getLabel()
    {
        return this.labels.get(this.value).get();
    }

    public void setValue(int value)
    {
        this.setValue(value, 1);
    }

    public void setValue(int value, int direction)
    {
        this.value = value;

        if (this.disabled.contains(value))
        {
            this.setValue(value + direction, direction);

            return;
        }

        if (this.value > this.labels.size() - 1)
        {
            this.value = 0;
        }

        if (this.value < 0)
        {
            this.value = this.labels.size() - 1;
        }

        this.label = this.labels.get(this.value);
    }

    @Override
    protected boolean isAllowed(int mouseButton)
    {
        return mouseButton == 0;
    }

    @Override
    public boolean subMouseClicked(UIContext context)
    {
        if (this.isAllowed(context.mouseButton) && this.area.isInside(context))
        {
            this.pressed = true;
            UIUtils.playClick();
            this.open(context);

            return true;
        }

        return super.subMouseClicked(context);
    }

    public void open(UIContext context)
    {
        if (context == null || this.labels.isEmpty())
        {
            return;
        }

        this.opened = true;
        this.chevronAnimation.setTarget(1F);

        ContextMenuManager manager = new ContextMenuManager();
        manager.autoKeys();
        manager.onClose((event) ->
        {
            this.opened = false;
            this.chevronAnimation.setTarget(0F);
        });

        for (int i = 0; i < this.labels.size(); i++)
        {
            int index = i;
            IKey optionLabel = this.labels.get(i);

            if (this.disabled.contains(i))
            {
                manager.action(Icons.NONE, optionLabel, Colors.GRAY & Colors.RGB, () -> {});
            }
            else if (i == this.value)
            {
                manager.action(Icons.NONE, optionLabel, true, () -> this.pick(index));
            }
            else
            {
                manager.action(Icons.NONE, optionLabel, () -> this.pick(index));
            }
        }

        UISimpleContextMenu menu = manager.create();

        if (menu != null)
        {
            menu.anchorTo(this);
            context.replaceContextMenu(menu);
        }
        else
        {
            this.opened = false;
            this.chevronAnimation.setTarget(0F);
        }
    }

    private void pick(int index)
    {
        this.setValue(index);

        if (this.callback != null)
        {
            this.callback.accept(this);
        }
    }

    @Override
    protected void click(int mouseButton)
    {
        UIContext context = this.getContext();

        if (context != null)
        {
            this.open(context);
        }
    }

    @Override
    protected UICirculate get()
    {
        return this;
    }

    @Override
    protected void renderSkin(UIContext context)
    {
        float hoverAmount = this.hoverAnimation.update(this.hover && this.isEnabled());
        float openAmount = this.openTintAnimation.update(this.opened);
        float chevronProgress = this.chevronAnimation.sample();

        UIChoiceButton.renderDropdownTrigger(context, this.area, this.label, null, hoverAmount, openAmount, chevronProgress, Colors.WHITE, true);

        if (this.custom)
        {
            context.batcher.box(this.area.x, this.area.y, this.area.x + 2, this.area.ey(), Colors.A100 | this.customColor);
        }

        this.renderLockedArea(context);
    }
}
