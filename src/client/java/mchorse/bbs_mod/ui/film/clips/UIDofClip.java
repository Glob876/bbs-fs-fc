package mchorse.bbs_mod.ui.film.clips;

import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.camera.clips.misc.DofClip;
import mchorse.bbs_mod.data.types.MapType;
import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.ui.Keys;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.film.IUIClipsDelegate;
import mchorse.bbs_mod.ui.film.UIClipsPanel;
import mchorse.bbs_mod.ui.film.UIFilmPanel;
import mchorse.bbs_mod.ui.film.clips.modules.UIPointModule;
import mchorse.bbs_mod.ui.film.replays.UIReplaysEditor;
import mchorse.bbs_mod.ui.film.utils.keyframes.UIFilmKeyframes;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIButton;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIToggle;
import mchorse.bbs_mod.ui.framework.elements.input.keyframes.UIKeyframeEditor;
import mchorse.bbs_mod.ui.framework.elements.input.keyframes.UIKeyframeSheet;
import mchorse.bbs_mod.ui.framework.elements.input.keyframes.factories.UIAnchorKeyframeFactory;
import mchorse.bbs_mod.utils.clips.Clips;
import mchorse.bbs_mod.utils.keyframes.KeyframeChannel;

/**
 * Editor panel for {@link DofClip}. Provides direct access to the shared
 * {@link UIKeyframeEditor} for focus distance, sharp range, fade size, and
 * blur strength, plus a toggle to enable or disable DoF preview outside of
 * video export and optional actor auto-focus.
 */
public class UIDofClip extends UIClip<DofClip>
{
    private static final int COLOR_FOCUS_DISTANCE = 0x3ec6ff;
    private static final int COLOR_RANGE = 0x5fe38d;
    private static final int COLOR_FADE_SIZE = 0xffc84d;
    private static final int COLOR_BLUR_SIZE = 0xc77dff;

    public UIButton edit;
    public UIKeyframeEditor keyframes;
    public UIToggle preview;
    public UIToggle blurForeground;
    public UIButton selector;
    public UIPointModule offset;

    public UIDofClip(DofClip clip, IUIClipsDelegate editor)
    {
        super(clip, editor);
    }

    @Override
    protected void registerUI()
    {
        super.registerUI();

        this.keyframes = new UIKeyframeEditor((consumer) -> new UIFilmKeyframes(this.editor, consumer));
        this.keyframes.view.rulerRenderer((context) ->
        {
            UIClipsPanel clipsPanel = (UIClipsPanel) this.editor;
            Clips parentClips = (Clips) this.clip.getParent();

            UIReplaysEditor.renderRuler(context, this.keyframes.view, clipsPanel, parentClips, this.clip.tick.get());
        });
        this.keyframes.view.duration(() -> this.clip.duration.get());
        this.keyframes.setUndoId("dof_keyframes");

        this.edit = new UIButton(UIKeys.CAMERA_PANELS_EDIT_KEYFRAMES, (button) ->
        {
            this.editor.embedView(this.keyframes);
            this.keyframes.view.resetView();
            this.keyframes.view.getGraph().clearSelection();
        });
        this.edit.keys().register(Keys.FORMS_EDIT, () -> this.edit.clickItself());

        this.preview = new UIToggle(UIKeys.CAMERA_PANELS_DOF_PREVIEW, BBSSettings.depthOfFieldPreview.get(), (button) ->
        {
            BBSSettings.depthOfFieldPreview.set(button.getValue());
        });
        this.preview.tooltip(UIKeys.CAMERA_PANELS_DOF_PREVIEW_TOOLTIP);

        this.blurForeground = this.toggle(UIKeys.CAMERA_PANELS_DOF_BLUR_FOREGROUND, this.clip.blurForeground);

        this.selector = new UIButton(UIKeys.CAMERA_PANELS_TARGET_TITLE, (button) ->
        {
            UIFilmPanel panel = this.getParent(UIFilmPanel.class);

            if (panel != null)
            {
                UIAnchorKeyframeFactory.displayActors(
                    this.getContext(),
                    panel.getController().getEntities(),
                    this.clip.selector.get(),
                    (id) -> this.clip.selector.set(id)
                );
            }
        });
        this.selector.tooltip(UIKeys.CAMERA_PANELS_DOF_TARGET_TOOLTIP);

        this.offset = this.bind(
            new UIPointModule(this.editor, UIKeys.CAMERA_PANELS_OFFSET).contextMenu(),
            () -> this.offset.fill(this.clip.offset)
        );
    }

    @Override
    protected void registerPanels()
    {
        super.registerPanels();

        this.panels.add(this.section(UIKeys.C_CLIP.get("bbs:dof"), this.edit, this.preview, this.blurForeground));
        this.panels.add(this.section(UIKeys.CAMERA_PANELS_TARGET, this.selector));
        this.panels.add(this.offset);
    }

    private void addKeyframeSheet(IKey label, int color, KeyframeChannel<Double> channel)
    {
        UIKeyframeSheet sheet = new UIKeyframeSheet(channel.getId(), label, color, channel, null);

        this.keyframes.view.addSheet(sheet);
    }

    @Override
    public void fillData()
    {
        super.fillData();

        this.preview.setValue(BBSSettings.depthOfFieldPreview.get());

        this.keyframes.view.removeAllSheets();
        this.addKeyframeSheet(UIKeys.CAMERA_PANELS_DOF_FOCUS_DISTANCE, COLOR_FOCUS_DISTANCE, this.clip.focusDistance);
        this.addKeyframeSheet(UIKeys.CAMERA_PANELS_DOF_RANGE, COLOR_RANGE, this.clip.range);
        this.addKeyframeSheet(UIKeys.CAMERA_PANELS_DOF_FADE_SIZE, COLOR_FADE_SIZE, this.clip.fadeSize);
        this.addKeyframeSheet(UIKeys.CAMERA_PANELS_DOF_BLUR_SIZE, COLOR_BLUR_SIZE, this.clip.blurSize);
    }

    @Override
    public void applyUndoData(MapType data)
    {
        if (data.getString("embed").equals("dof"))
        {
            this.editor.embedView(this.keyframes);
            this.keyframes.view.resetView();
        }

        super.applyUndoData(data);
    }

    @Override
    public void collectUndoData(MapType data)
    {
        if (this.keyframes.hasParent())
        {
            data.putString("embed", "dof");
        }

        super.collectUndoData(data);
    }
}
