package mchorse.bbs_mod.utils.video;

import java.util.List;

/**
 * Supported video codecs for FFmpeg export, along with compatible containers,
 * presets, pixel formats and quality control ranges.
 */
public enum VideoCodec
{
    H264(
        "libx264",
        "H.264 (libx264)",
        VideoContainer.MP4,
        List.of(VideoContainer.MP4, VideoContainer.MKV, VideoContainer.MOV),
        List.of("ultrafast", "superfast", "veryfast", "faster", "fast", "medium", "slow", "slower", "veryslow"),
        "medium",
        List.of("yuv420p", "yuv422p", "yuv444p"),
        "yuv420p",
        RateControlMode.CRF,
        0,
        51,
        18,
        true,
        12000
    ),
    H265(
        "libx265",
        "H.265 / HEVC (libx265)",
        VideoContainer.MP4,
        List.of(VideoContainer.MP4, VideoContainer.MKV, VideoContainer.MOV),
        List.of("ultrafast", "superfast", "veryfast", "faster", "fast", "medium", "slow", "slower", "veryslow"),
        "medium",
        List.of("yuv420p", "yuv420p10le", "yuv444p"),
        "yuv420p",
        RateControlMode.CRF,
        0,
        51,
        20,
        true,
        10000
    ),
    H264_NVENC(
        "h264_nvenc",
        "H.264 (NVIDIA NVENC)",
        VideoContainer.MP4,
        List.of(VideoContainer.MP4, VideoContainer.MKV, VideoContainer.MOV),
        List.of("p1", "p2", "p3", "p4", "p5", "p6", "p7"),
        "p5",
        List.of("yuv420p", "yuv444p"),
        "yuv420p",
        RateControlMode.CQ,
        0,
        51,
        19,
        true,
        15000
    ),
    HEVC_NVENC(
        "hevc_nvenc",
        "H.265 (NVIDIA NVENC)",
        VideoContainer.MP4,
        List.of(VideoContainer.MP4, VideoContainer.MKV, VideoContainer.MOV),
        List.of("p1", "p2", "p3", "p4", "p5", "p6", "p7"),
        "p5",
        List.of("yuv420p", "p010le"),
        "yuv420p",
        RateControlMode.CQ,
        0,
        51,
        21,
        true,
        12000
    ),
    VP9(
        "libvpx-vp9",
        "VP9 (libvpx-vp9)",
        VideoContainer.WEBM,
        List.of(VideoContainer.WEBM, VideoContainer.MKV),
        List.of("realtime", "good", "best"),
        "good",
        List.of("yuv420p", "yuv420p10le"),
        "yuv420p",
        RateControlMode.CRF,
        0,
        63,
        24,
        true,
        10000
    ),
    AV1(
        "libsvtav1",
        "AV1 (SVT-AV1)",
        VideoContainer.MKV,
        List.of(VideoContainer.MKV, VideoContainer.MP4, VideoContainer.WEBM),
        List.of("10", "8", "6", "4"),
        "6",
        List.of("yuv420p", "yuv420p10le"),
        "yuv420p",
        RateControlMode.CRF,
        0,
        63,
        26,
        true,
        9000
    ),
    PRORES(
        "prores_ks",
        "Apple ProRes (prores_ks)",
        VideoContainer.MOV,
        List.of(VideoContainer.MOV, VideoContainer.MKV),
        List.of("proxy", "lt", "standard", "hq", "4444"),
        "hq",
        List.of("yuv422p10le", "yuva444p10le"),
        "yuv422p10le",
        RateControlMode.PROFILE,
        0,
        4,
        3,
        false,
        0
    );

    public enum RateControlMode
    {
        CRF,
        CQ,
        PROFILE
    }

    private final String id;
    private final String displayName;
    private final VideoContainer defaultContainer;
    private final List<VideoContainer> supportedContainers;
    private final List<String> presets;
    private final String defaultPreset;
    private final List<String> pixelFormats;
    private final String defaultPixelFormat;
    private final RateControlMode rateControlMode;
    private final int minQuality;
    private final int maxQuality;
    private final int defaultQuality;
    private final boolean supportsBitrate;
    private final int defaultBitrateKbps;

    VideoCodec(
        String id,
        String displayName,
        VideoContainer defaultContainer,
        List<VideoContainer> supportedContainers,
        List<String> presets,
        String defaultPreset,
        List<String> pixelFormats,
        String defaultPixelFormat,
        RateControlMode rateControlMode,
        int minQuality,
        int maxQuality,
        int defaultQuality,
        boolean supportsBitrate,
        int defaultBitrateKbps
    )
    {
        this.id = id;
        this.displayName = displayName;
        this.defaultContainer = defaultContainer;
        this.supportedContainers = supportedContainers;
        this.presets = presets;
        this.defaultPreset = defaultPreset;
        this.pixelFormats = pixelFormats;
        this.defaultPixelFormat = defaultPixelFormat;
        this.rateControlMode = rateControlMode;
        this.minQuality = minQuality;
        this.maxQuality = maxQuality;
        this.defaultQuality = defaultQuality;
        this.supportsBitrate = supportsBitrate;
        this.defaultBitrateKbps = defaultBitrateKbps;
    }

    public String getId()
    {
        return this.id;
    }

    public String getDisplayName()
    {
        return this.displayName;
    }

    public VideoContainer getDefaultContainer()
    {
        return this.defaultContainer;
    }

    public List<VideoContainer> getSupportedContainers()
    {
        return this.supportedContainers;
    }

    public List<String> getPresets()
    {
        return this.presets;
    }

    public String getDefaultPreset()
    {
        return this.defaultPreset;
    }

    public List<String> getPixelFormats()
    {
        return this.pixelFormats;
    }

    public String getDefaultPixelFormat()
    {
        return this.defaultPixelFormat;
    }

    public RateControlMode getRateControlMode()
    {
        return this.rateControlMode;
    }

    public int getMinQuality()
    {
        return this.minQuality;
    }

    public int getMaxQuality()
    {
        return this.maxQuality;
    }

    public int getDefaultQuality()
    {
        return this.defaultQuality;
    }

    public boolean supportsBitrate()
    {
        return this.supportsBitrate;
    }

    public int getDefaultBitrateKbps()
    {
        return this.defaultBitrateKbps;
    }

    public boolean supportsContainer(VideoContainer container)
    {
        return container != null && this.supportedContainers.contains(container);
    }

    /**
     * Keep the requested container if this codec supports it; otherwise fall back to the codec's default.
     */
    public VideoContainer resolveContainer(VideoContainer candidate)
    {
        if (this.supportsContainer(candidate))
        {
            return candidate;
        }

        return this.defaultContainer;
    }

    public String resolvePreset(String candidate)
    {
        if (candidate != null && this.presets.contains(candidate))
        {
            return candidate;
        }

        return this.defaultPreset;
    }

    public String resolvePixelFormat(String candidate)
    {
        if (candidate != null && this.pixelFormats.contains(candidate))
        {
            return candidate;
        }

        return this.defaultPixelFormat;
    }

    public int clampQuality(int quality)
    {
        return Math.max(this.minQuality, Math.min(this.maxQuality, quality));
    }

    /**
     * Look up a codec by its FFmpeg encoder id or enum name, falling back to {@link #H264}.
     */
    public static VideoCodec fromId(String id)
    {
        if (id != null)
        {
            String normalized = id.trim().toLowerCase();

            for (VideoCodec codec : values())
            {
                if (codec.id.equalsIgnoreCase(normalized) || codec.name().equalsIgnoreCase(normalized))
                {
                    return codec;
                }
            }
        }

        return H264;
    }
}
