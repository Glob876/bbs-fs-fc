package mchorse.bbs_mod.utils.video;

import java.util.List;

/**
 * Supported output container formats for FFmpeg video export.
 */
public enum VideoContainer
{
    MP4("mp4", "MP4 (.mp4)", "aac", List.of("aac", "mp3")),
    MKV("mkv", "MKV (.mkv)", "aac", List.of("aac", "flac", "libopus", "pcm_s16le")),
    MOV("mov", "MOV (.mov)", "aac", List.of("aac", "pcm_s16le")),
    WEBM("webm", "WebM (.webm)", "libopus", List.of("libopus", "libvorbis"));

    private final String extension;
    private final String displayName;
    private final String defaultAudioCodec;
    private final List<String> supportedAudioCodecs;

    VideoContainer(String extension, String displayName, String defaultAudioCodec, List<String> supportedAudioCodecs)
    {
        this.extension = extension;
        this.displayName = displayName;
        this.defaultAudioCodec = defaultAudioCodec;
        this.supportedAudioCodecs = supportedAudioCodecs;
    }

    public String getExtension()
    {
        return this.extension;
    }

    public String getDisplayName()
    {
        return this.displayName;
    }

    public String getDefaultAudioCodec()
    {
        return this.defaultAudioCodec;
    }

    public List<String> getSupportedAudioCodecs()
    {
        return this.supportedAudioCodecs;
    }

    /**
     * Resolve an audio codec that is valid for this container.
     */
    public String resolveAudioCodec(String candidate)
    {
        if (candidate != null && this.supportedAudioCodecs.contains(candidate))
        {
            return candidate;
        }

        return this.defaultAudioCodec;
    }

    /**
     * Look up a container by its extension/id, falling back to {@link #MP4}.
     */
    public static VideoContainer fromId(String id)
    {
        if (id != null)
        {
            String normalized = id.trim().toLowerCase();

            for (VideoContainer container : values())
            {
                if (container.extension.equals(normalized) || container.name().equalsIgnoreCase(normalized))
                {
                    return container;
                }
            }
        }

        return MP4;
    }
}
