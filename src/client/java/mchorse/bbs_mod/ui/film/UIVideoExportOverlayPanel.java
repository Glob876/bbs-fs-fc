package mchorse.bbs_mod.ui.film;

import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.settings.ui.UIValueFactory;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.framework.elements.UIElement;
import mchorse.bbs_mod.ui.framework.elements.UIScrollView;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIButton;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIDropdownButton;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIIcon;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIToggle;
import mchorse.bbs_mod.ui.framework.elements.context.UISimpleContextMenu;
import mchorse.bbs_mod.ui.framework.elements.input.UINumericInput;
import mchorse.bbs_mod.ui.framework.elements.input.text.UITextbox;
import mchorse.bbs_mod.ui.framework.elements.overlay.UIOverlayPanel;
import mchorse.bbs_mod.ui.utils.UIConstants;
import mchorse.bbs_mod.ui.utils.UI;
import mchorse.bbs_mod.ui.utils.context.ContextMenuManager;
import mchorse.bbs_mod.ui.utils.context.UIChoiceMenu;
import mchorse.bbs_mod.ui.utils.icons.Icons;
import mchorse.bbs_mod.utils.ScreenshotRecorder;
import mchorse.bbs_mod.utils.colors.Colors;
import mchorse.bbs_mod.utils.video.VideoCodec;
import mchorse.bbs_mod.utils.video.VideoContainer;
import mchorse.bbs_mod.utils.video.VideoFFmpegBuilder;

import java.util.List;
import java.util.function.Consumer;

/**
 * Detailed video export configuration overlay opened when starting a film export.
 * Lets the user pick codec, compatible container (updated dynamically), quality/bitrate,
 * resolution, FPS, render options and audio settings before launching FFmpeg.
 */
public class UIVideoExportOverlayPanel extends UIOverlayPanel
{
    private static final int CONTROL_WIDTH = 165;
    private static final int RESOLUTION_CONTROL_WIDTH = 215;

    private final UIFilmPanel filmPanel;
    private final Runnable onStartExport;
    private final Consumer<ScreenshotRecorder.ImageFormat> onStartImageExport;

    private final UIScrollView scroll;

    private boolean exportImage;
    private ScreenshotRecorder.ImageFormat imageFormat = ScreenshotRecorder.ImageFormat.PNG;
    private UIToggle exportImageToggle;
    private UIDropdownButton imageFormatButton;

    private UIDropdownButton codecButton;
    private UIDropdownButton containerButton;
    private UIDropdownButton presetButton;
    private UIDropdownButton rateModeButton;
    private UIElement rateModeRow;
    private UINumericInput<?> qualityInput;
    private UIElement qualityRow;
    private UINumericInput<?> bitrateInput;
    private UIElement bitrateRow;
    private UIDropdownButton pixelFormatButton;

    private UINumericInput<?> widthInput;
    private UINumericInput<?> heightInput;

    private UIDropdownButton audioCodecButton;
    private UINumericInput<?> audioBitrateInput;
    private UIElement audioBitrateRow;

    private UIElement customArgsGroup;

    public UIVideoExportOverlayPanel(UIFilmPanel filmPanel, Runnable onStartExport)
    {
        this(filmPanel, onStartExport, null);
    }

    public UIVideoExportOverlayPanel(UIFilmPanel filmPanel, Runnable onStartExport, Consumer<ScreenshotRecorder.ImageFormat> onStartImageExport)
    {
        super(UIKeys.FILM_EXPORT_TITLE);

        this.filmPanel = filmPanel;
        this.onStartExport = onStartExport;
        this.onStartImageExport = onStartImageExport;

        this.scroll = UI.scrollView(UIConstants.MARGIN, 10);
        this.scroll.scroll.scrollSpeed = 40;
        this.scroll.relative(this.content).x(0).y(0).w(1F).h(1F, -34);

        this.buildImageSection();
        this.buildCodecSection();
        this.buildVideoSection();
        this.buildAudioSection();
        this.buildFooter();

        this.content.add(this.scroll);
        this.refreshDynamicState();
    }

    private void buildImageSection()
    {
        this.scroll.add(UI.label(UIKeys.FILM_EXPORT_SECTION_IMAGE).color(Colors.LIGHTER_GRAY).marginTop(2));

        this.exportImageToggle = new UIToggle(UIKeys.FILM_EXPORT_IMAGE, this.exportImage, (t) ->
        {
            this.exportImage = t.getValue();
            this.refreshDynamicState();
        });
        this.scroll.add(this.exportImageToggle);

        this.imageFormatButton = new UIDropdownButton(IKey.EMPTY, (b) -> this.openImageFormatMenu());
        this.scroll.add(this.labeledRow(UIKeys.FILM_EXPORT_IMAGE_FORMAT, this.imageFormatButton));
    }

    private void buildCodecSection()
    {
        this.scroll.add(UI.label(UIKeys.FILM_EXPORT_SECTION_CODEC).color(Colors.LIGHTER_GRAY).marginTop(8));

        this.codecButton = new UIDropdownButton(IKey.EMPTY, (b) -> this.openCodecMenu());
        this.scroll.add(this.labeledRow(UIKeys.FILM_EXPORT_CODEC, this.codecButton));

        this.containerButton = new UIDropdownButton(IKey.EMPTY, (b) -> this.openContainerMenu());
        this.scroll.add(this.labeledRow(UIKeys.FILM_EXPORT_CONTAINER, this.containerButton));

        this.presetButton = new UIDropdownButton(IKey.EMPTY, (b) -> this.openPresetMenu());
        this.scroll.add(this.labeledRow(UIKeys.FILM_EXPORT_PRESET, this.presetButton));

        this.rateModeButton = new UIDropdownButton(IKey.EMPTY, (b) -> this.openRateModeMenu());
        this.rateModeRow = this.labeledRow(UIKeys.FILM_EXPORT_RATE_MODE, this.rateModeButton);
        this.scroll.add(this.rateModeRow);

        this.qualityInput = UIValueFactory.intUI(BBSSettings.videoQuality, null);
        this.qualityRow = this.labeledRow(UIKeys.FILM_EXPORT_QUALITY, this.qualityInput);
        this.scroll.add(this.qualityRow);

        this.bitrateInput = UIValueFactory.intUI(BBSSettings.videoBitrate, null);
        this.bitrateRow = this.labeledRow(UIKeys.FILM_EXPORT_BITRATE, this.bitrateInput);
        this.scroll.add(this.bitrateRow);

        this.pixelFormatButton = new UIDropdownButton(IKey.EMPTY, (b) -> this.openPixelFormatMenu());
        this.scroll.add(this.labeledRow(UIKeys.FILM_EXPORT_PIXEL_FORMAT, this.pixelFormatButton));
    }

    private void buildVideoSection()
    {
        this.scroll.add(UI.label(UIKeys.FILM_EXPORT_SECTION_VIDEO).color(Colors.LIGHTER_GRAY).marginTop(8));

        this.widthInput = UIValueFactory.intUI(BBSSettings.videoWidth, null);
        this.heightInput = UIValueFactory.intUI(BBSSettings.videoHeight, null);

        UIIcon swap = new UIIcon(Icons.REFRESH, (b) ->
        {
            int oldWidth = BBSSettings.videoWidth.get();

            BBSSettings.videoWidth.set(BBSSettings.videoHeight.get());
            BBSSettings.videoHeight.set(oldWidth);
            this.widthInput.setValue(BBSSettings.videoWidth.get());
            this.heightInput.setValue(BBSSettings.videoHeight.get());
        });
        swap.tooltip(UIKeys.VIDEO_SETTINGS_SWAP);

        UIDropdownButton resPresets = new UIDropdownButton(UIKeys.FILM_EXPORT_RESOLUTION_PRESETS, null);
        resPresets.callback = (b) -> this.openResolutionPresetsMenu(resPresets);
        resPresets.w(70);

        UIElement resControls = UI.row(4, 0, 20, this.widthInput, swap, this.heightInput, resPresets);

        this.scroll.add(UI.labelRow(UIKeys.FILM_EXPORT_RESOLUTION, RESOLUTION_CONTROL_WIDTH, resControls));

        UINumericInput<?> fpsInput = UIValueFactory.intUI(BBSSettings.videoFrameRate, null);
        UINumericInput<?> motionBlurInput = UIValueFactory.intUI(BBSSettings.videoMotionBlur, null);

        this.scroll.add(this.labeledRow(UIKeys.FILM_EXPORT_FPS, fpsInput));
        this.scroll.add(this.labeledRow(UIKeys.FILM_EXPORT_MOTION_BLUR, motionBlurInput));

        UINumericInput<?> delayInput = UIValueFactory.floatUI(BBSSettings.videoDelay, null);
        UINumericInput<?> heldFramesInput = UIValueFactory.intUI(BBSSettings.videoHeldFrames, null);

        this.scroll.add(this.labeledRow(UIKeys.FILM_EXPORT_DELAY, delayInput));
        this.scroll.add(this.labeledRow(UIKeys.FILM_EXPORT_HELD_FRAMES, heldFramesInput));

        UIToggle resetReplays = new UIToggle(UIKeys.FILM_EXPORT_RESET_REPLAYS, this.filmPanel.recorder.resetReplays, (t) ->
        {
            this.filmPanel.recorder.resetReplays = t.getValue();
        });
        this.scroll.add(resetReplays);
    }

    private void buildAudioSection()
    {
        this.scroll.add(UI.label(UIKeys.FILM_EXPORT_SECTION_AUDIO).color(Colors.LIGHTER_GRAY).marginTop(8));

        UIToggle exportAudio = new UIToggle(UIKeys.FILM_EXPORT_AUDIO, BBSSettings.videoExportAudio.get(), (t) ->
        {
            BBSSettings.videoExportAudio.set(t.getValue());
        });
        UIToggle mcSounds = new UIToggle(UIKeys.FILM_EXPORT_MINECRAFT_SOUNDS, BBSSettings.videoExportMinecraftSounds.get(), (t) ->
        {
            BBSSettings.videoExportMinecraftSounds.set(t.getValue());
        });
        this.scroll.add(UI.row(6, 0, 20, exportAudio, mcSounds));

        this.audioCodecButton = new UIDropdownButton(IKey.EMPTY, (b) -> this.openAudioCodecMenu());
        this.scroll.add(this.labeledRow(UIKeys.FILM_EXPORT_AUDIO_CODEC, this.audioCodecButton));

        this.audioBitrateInput = UIValueFactory.intUI(BBSSettings.videoAudioBitrate, null);
        this.audioBitrateRow = this.labeledRow(UIKeys.FILM_EXPORT_AUDIO_BITRATE, this.audioBitrateInput);
        this.scroll.add(this.audioBitrateRow);

        UITextbox filenameBox = UIValueFactory.stringUI(BBSSettings.videoExportFilenameFormat, null);
        UITextbox pathBox = UIValueFactory.stringUI(BBSSettings.videoExportPath, null);

        this.scroll.add(this.labeledRow(UIKeys.FILM_EXPORT_FILENAME, filenameBox));
        this.scroll.add(this.labeledRow(UIKeys.FILM_EXPORT_PATH, pathBox));

        UIToggle customArgsToggle = new UIToggle(UIKeys.FILM_EXPORT_CUSTOM_ARGS, BBSSettings.videoUseCustomArguments.get(), (t) ->
        {
            BBSSettings.videoUseCustomArguments.set(t.getValue());
            this.refreshDynamicState();
        });
        this.scroll.add(customArgsToggle);

        this.customArgsGroup = UI.column(4, 0,
            UIValueFactory.column(UIValueFactory.stringUI(BBSSettings.videoArguments, null), BBSSettings.videoArguments),
            UIValueFactory.column(UIValueFactory.stringUI(BBSSettings.videoArgumentsAudio, null), BBSSettings.videoArgumentsAudio),
            UIValueFactory.column(UIValueFactory.stringUI(BBSSettings.videoArgumentsMux, null), BBSSettings.videoArgumentsMux)
        );
        this.scroll.add(this.customArgsGroup);
    }

    private void buildFooter()
    {
        UIButton cancel = new UIButton(UIKeys.FILM_EXPORT_CANCEL, (b) -> this.close());
        UIButton start = new UIButton(UIKeys.FILM_EXPORT_START, (b) ->
        {
            this.close();

            if (this.exportImage)
            {
                if (this.onStartImageExport != null)
                {
                    this.onStartImageExport.accept(this.imageFormat);
                }
            }
            else if (this.onStartExport != null)
            {
                this.onStartExport.run();
            }
        });

        UIElement footer = UI.row(6, 0, 20, cancel, start);

        footer.relative(this.content).x(10).y(1F, -28).w(1F, -20).h(20);
        this.content.add(footer);
    }

    private UIElement labeledRow(IKey label, UIElement control)
    {
        return UI.labelRow(label, CONTROL_WIDTH, control);
    }

    private VideoCodec getCurrentCodec()
    {
        return VideoCodec.fromId(BBSSettings.videoCodec.get());
    }

    private VideoContainer getCurrentContainer(VideoCodec codec)
    {
        return codec.resolveContainer(VideoContainer.fromId(BBSSettings.videoContainer.get()));
    }

    private void refreshDynamicState()
    {
        VideoCodec codec = this.getCurrentCodec();
        VideoContainer container = this.getCurrentContainer(codec);

        BBSSettings.videoCodec.set(codec.getId());
        BBSSettings.videoContainer.set(container.getExtension());

        String preset = codec.resolvePreset(BBSSettings.videoPreset.get());
        String pixelFormat = codec.resolvePixelFormat(BBSSettings.videoPixelFormat.get());
        String audioCodec = container.resolveAudioCodec(BBSSettings.videoAudioCodec.get());

        BBSSettings.videoPreset.set(preset);
        BBSSettings.videoPixelFormat.set(pixelFormat);
        BBSSettings.videoAudioCodec.set(audioCodec);

        int clampedQuality = codec.clampQuality(BBSSettings.videoQuality.get());
        BBSSettings.videoQuality.set(clampedQuality);

        this.imageFormatButton.label = IKey.constant(this.imageFormat.getDisplayName());
        this.imageFormatButton.setEnabled(this.exportImage);

        this.codecButton.label = IKey.constant(codec.getDisplayName());
        this.containerButton.label = IKey.constant(container.getDisplayName());
        this.presetButton.label = IKey.constant(preset);
        this.pixelFormatButton.label = IKey.constant(pixelFormat);
        this.audioCodecButton.label = IKey.constant(audioCodec);

        boolean supportsBitrate = codec.supportsBitrate();
        boolean useBitrate = supportsBitrate && VideoFFmpegBuilder.RATE_MODE_BITRATE.equalsIgnoreCase(BBSSettings.videoRateControl.get());

        this.rateModeRow.setVisible(supportsBitrate);
        this.rateModeButton.label = useBitrate ? UIKeys.FILM_EXPORT_RATE_BITRATE : UIKeys.FILM_EXPORT_RATE_QUALITY;

        this.qualityInput.limit(codec.getMinQuality(), codec.getMaxQuality(), true);
        this.qualityInput.setValue(clampedQuality);
        this.qualityRow.setVisible(supportsBitrate && !useBitrate);

        this.bitrateInput.setValue(BBSSettings.videoBitrate.get());
        this.bitrateRow.setVisible(supportsBitrate && useBitrate);

        boolean losslessAudio = "pcm_s16le".equals(audioCodec) || "flac".equals(audioCodec);

        this.audioBitrateRow.setVisible(!losslessAudio);
        this.customArgsGroup.setVisible(BBSSettings.videoUseCustomArguments.get());

        this.scroll.resize();
    }

    private void openImageFormatMenu()
    {
        UIChoiceMenu<ScreenshotRecorder.ImageFormat> menu = UIChoiceMenu.of(ScreenshotRecorder.ImageFormat.values())
            .current(this.imageFormat)
            .label((format) -> IKey.constant(format.getDisplayName()));

        this.imageFormatButton.openChoiceMenu(this.getContext(), menu, (picked) ->
        {
            this.imageFormat = picked;
            this.refreshDynamicState();
        });
    }

    private void openCodecMenu()
    {
        VideoCodec current = this.getCurrentCodec();
        UIChoiceMenu<VideoCodec> menu = UIChoiceMenu.of(VideoCodec.values())
            .current(current)
            .label((codec) -> IKey.constant(codec.getDisplayName()));

        this.codecButton.openChoiceMenu(this.getContext(), menu, (picked) ->
        {
            BBSSettings.applyVideoCodec(picked);
            this.refreshDynamicState();
        });
    }

    private void openContainerMenu()
    {
        VideoCodec codec = this.getCurrentCodec();
        VideoContainer current = this.getCurrentContainer(codec);
        List<VideoContainer> supported = codec.getSupportedContainers();
        UIChoiceMenu<VideoContainer> menu = UIChoiceMenu.of(supported)
            .current(current)
            .label((container) -> IKey.constant(container.getDisplayName()));

        this.containerButton.openChoiceMenu(this.getContext(), menu, (picked) ->
        {
            BBSSettings.applyVideoContainer(picked);
            this.refreshDynamicState();
        });
    }

    private void openPresetMenu()
    {
        VideoCodec codec = this.getCurrentCodec();
        String current = codec.resolvePreset(BBSSettings.videoPreset.get());
        UIChoiceMenu<String> menu = UIChoiceMenu.of(codec.getPresets())
            .current(current)
            .label(IKey::constant);

        this.presetButton.openChoiceMenu(this.getContext(), menu, (picked) ->
        {
            BBSSettings.videoPreset.set(picked);
            this.refreshDynamicState();
        });
    }

    private void openRateModeMenu()
    {
        String current = VideoFFmpegBuilder.RATE_MODE_BITRATE.equalsIgnoreCase(BBSSettings.videoRateControl.get())
            ? VideoFFmpegBuilder.RATE_MODE_BITRATE
            : VideoFFmpegBuilder.RATE_MODE_QUALITY;
        UIChoiceMenu<String> menu = UIChoiceMenu.of(List.of(VideoFFmpegBuilder.RATE_MODE_QUALITY, VideoFFmpegBuilder.RATE_MODE_BITRATE))
            .current(current)
            .label((mode) -> VideoFFmpegBuilder.RATE_MODE_BITRATE.equals(mode) ? UIKeys.FILM_EXPORT_RATE_BITRATE : UIKeys.FILM_EXPORT_RATE_QUALITY);

        this.rateModeButton.openChoiceMenu(this.getContext(), menu, (picked) ->
        {
            BBSSettings.videoRateControl.set(picked);
            this.refreshDynamicState();
        });
    }

    private void openPixelFormatMenu()
    {
        VideoCodec codec = this.getCurrentCodec();
        String current = codec.resolvePixelFormat(BBSSettings.videoPixelFormat.get());
        UIChoiceMenu<String> menu = UIChoiceMenu.of(codec.getPixelFormats())
            .current(current)
            .label(IKey::constant);

        this.pixelFormatButton.openChoiceMenu(this.getContext(), menu, (picked) ->
        {
            BBSSettings.videoPixelFormat.set(picked);
            this.refreshDynamicState();
        });
    }

    private void openAudioCodecMenu()
    {
        VideoContainer container = this.getCurrentContainer(this.getCurrentCodec());
        String current = container.resolveAudioCodec(BBSSettings.videoAudioCodec.get());
        UIChoiceMenu<String> menu = UIChoiceMenu.of(container.getSupportedAudioCodecs())
            .current(current)
            .label(IKey::constant);

        this.audioCodecButton.openChoiceMenu(this.getContext(), menu, (picked) ->
        {
            BBSSettings.videoAudioCodec.set(picked);
            this.refreshDynamicState();
        });
    }

    private void openResolutionPresetsMenu(UIDropdownButton button)
    {
        button.setOpened(true);

        ContextMenuManager manager = new ContextMenuManager();
        manager.onClose((event) -> button.setOpened(false));
        manager.action(Icons.FULLSCREEN, UIKeys.VIDEO_SETTINGS_PRESETS_720p, () -> this.applyResolution(1280, 720));
        manager.action(Icons.FULLSCREEN, UIKeys.VIDEO_SETTINGS_PRESETS_1080P, () -> this.applyResolution(1920, 1080));
        manager.action(Icons.FULLSCREEN, UIKeys.VIDEO_SETTINGS_PRESETS_1440P, () -> this.applyResolution(2560, 1440));
        manager.action(Icons.FULLSCREEN, UIKeys.VIDEO_SETTINGS_PRESETS_4K, () -> this.applyResolution(3840, 2160));
        manager.action(Icons.FULLSCREEN, UIKeys.VIDEO_SETTINGS_PRESETS_SHORTS_1080P, () -> this.applyResolution(1080, 1920));

        UISimpleContextMenu menu = manager.create();

        if (menu != null)
        {
            menu.anchorTo(button);
            this.getContext().replaceContextMenu(menu);
        }
        else
        {
            button.setOpened(false);
        }
    }

    private void applyResolution(int width, int height)
    {
        BBSSettings.videoWidth.set(width);
        BBSSettings.videoHeight.set(height);
        this.widthInput.setValue(width);
        this.heightInput.setValue(height);
    }
}
