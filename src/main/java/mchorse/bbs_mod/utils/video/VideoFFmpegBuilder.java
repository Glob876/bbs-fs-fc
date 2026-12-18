package mchorse.bbs_mod.utils.video;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

/**
 * Builds structured FFmpeg command-line argument lists for video recording and audio muxing
 * from {@link VideoCodec}, {@link VideoContainer} and quality parameters.
 */
public class VideoFFmpegBuilder
{
    public static final String RATE_MODE_QUALITY = "quality";
    public static final String RATE_MODE_BITRATE = "bitrate";

    /**
     * Immutable snapshot of export encoder settings used to build FFmpeg commands.
     */
    public static class ExportConfig
    {
        public final VideoCodec codec;
        public final VideoContainer container;
        public final String rateControlMode;
        public final int quality;
        public final int bitrateKbps;
        public final String preset;
        public final String pixelFormat;
        public final String audioCodec;
        public final int audioBitrateKbps;

        public ExportConfig(
            VideoCodec codec,
            VideoContainer container,
            String rateControlMode,
            int quality,
            int bitrateKbps,
            String preset,
            String pixelFormat,
            String audioCodec,
            int audioBitrateKbps
        )
        {
            VideoCodec resolvedCodec = codec != null ? codec : VideoCodec.H264;
            VideoContainer resolvedContainer = resolvedCodec.resolveContainer(container);
            String resolvedRateMode = RATE_MODE_BITRATE.equalsIgnoreCase(rateControlMode) && resolvedCodec.supportsBitrate()
                ? RATE_MODE_BITRATE
                : RATE_MODE_QUALITY;

            this.codec = resolvedCodec;
            this.container = resolvedContainer;
            this.rateControlMode = resolvedRateMode;
            this.quality = resolvedCodec.clampQuality(quality);
            this.bitrateKbps = Math.max(500, bitrateKbps);
            this.preset = resolvedCodec.resolvePreset(preset);
            this.pixelFormat = resolvedCodec.resolvePixelFormat(pixelFormat);
            this.audioCodec = resolvedContainer.resolveAudioCodec(audioCodec);
            this.audioBitrateKbps = Math.max(64, audioBitrateKbps);
        }
    }

    /**
     * Build the FFmpeg argument list (excluding the ffmpeg executable path) for rawvideo pipe recording.
     */
    public static List<String> buildRecordArgs(
        ExportConfig config,
        String movieName,
        File audioFile,
        int width,
        int height,
        float fps,
        String filters
    )
    {
        List<String> args = new ArrayList<>();

        args.add("-f");
        args.add("rawvideo");
        args.add("-pix_fmt");
        args.add("bgr24");
        args.add("-s");
        args.add(width + "x" + height);
        args.add("-r");
        args.add(String.valueOf(fps));
        args.add("-i");
        args.add("-");

        if (audioFile != null)
        {
            args.add("-i");
            args.add(audioFile.getAbsolutePath());
        }

        if (filters != null && !filters.isEmpty())
        {
            args.add("-vf");
            args.add(filters);
        }

        appendVideoCodecArgs(args, config);

        if (audioFile != null)
        {
            appendAudioCodecArgs(args, config);
            args.add("-shortest");
        }

        if (config.container == VideoContainer.MP4)
        {
            args.add("-movflags");
            args.add("+faststart");
        }

        args.add(movieName + "." + config.container.getExtension());

        return args;
    }

    /**
     * Build the FFmpeg argument list (excluding the ffmpeg executable path) for muxing an audio
     * track into an already recorded video file.
     */
    public static List<String> buildMuxArgs(
        ExportConfig config,
        String videoFilename,
        String audioFilename,
        String outputBaseName
    )
    {
        List<String> args = new ArrayList<>();

        args.add("-y");
        args.add("-i");
        args.add(videoFilename);
        args.add("-i");
        args.add(audioFilename);
        args.add("-map");
        args.add("0:v:0");
        args.add("-map");
        args.add("1:a:0");
        args.add("-c:v");
        args.add("copy");

        appendAudioCodecArgs(args, config);
        args.add("-shortest");

        if (config.container == VideoContainer.MP4)
        {
            args.add("-movflags");
            args.add("+faststart");
        }

        args.add(outputBaseName + "." + config.container.getExtension());

        return args;
    }

    private static void appendVideoCodecArgs(List<String> args, ExportConfig config)
    {
        VideoCodec codec = config.codec;

        args.add("-c:v");
        args.add(codec.getId());

        if (codec == VideoCodec.PRORES)
        {
            int profileIndex = Math.max(0, codec.getPresets().indexOf(config.preset));

            args.add("-profile:v");
            args.add(String.valueOf(profileIndex));
            args.add("-pix_fmt");
            args.add(config.pixelFormat);

            return;
        }

        if (codec == VideoCodec.VP9)
        {
            args.add("-deadline");
            args.add(config.preset);
        }
        else
        {
            args.add("-preset");
            args.add(config.preset);
        }

        boolean useBitrate = RATE_MODE_BITRATE.equals(config.rateControlMode) && codec.supportsBitrate();

        if (useBitrate)
        {
            args.add("-b:v");
            args.add(config.bitrateKbps + "k");
        }
        else if (codec == VideoCodec.H264_NVENC || codec == VideoCodec.HEVC_NVENC)
        {
            args.add("-rc");
            args.add("vbr");
            args.add("-cq");
            args.add(String.valueOf(config.quality));
            args.add("-b:v");
            args.add("0");
        }
        else if (codec == VideoCodec.VP9)
        {
            args.add("-crf");
            args.add(String.valueOf(config.quality));
            args.add("-b:v");
            args.add("0");
        }
        else
        {
            args.add("-crf");
            args.add(String.valueOf(config.quality));
        }

        args.add("-pix_fmt");
        args.add(config.pixelFormat);
    }

    private static void appendAudioCodecArgs(List<String> args, ExportConfig config)
    {
        String audioCodec = config.audioCodec;

        args.add("-c:a");
        args.add(audioCodec);

        if (!"pcm_s16le".equals(audioCodec) && !"flac".equals(audioCodec))
        {
            args.add("-b:a");
            args.add(config.audioBitrateKbps + "k");
        }
    }
}
