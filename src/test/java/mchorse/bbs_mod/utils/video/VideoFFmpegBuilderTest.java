package mchorse.bbs_mod.utils.video;

import java.io.File;
import java.util.List;

/**
 * Sanity checks for {@link VideoCodec}, {@link VideoContainer} and {@link VideoFFmpegBuilder}.
 */
public class VideoFFmpegBuilderTest
{
    public static void main(String[] args)
    {
        /* Container compatibility & dynamic fallback */
        assert VideoCodec.H264.resolveContainer(VideoContainer.MP4) == VideoContainer.MP4;
        assert VideoCodec.H264.resolveContainer(VideoContainer.WEBM) == VideoContainer.MP4;
        assert VideoCodec.VP9.resolveContainer(VideoContainer.MP4) == VideoContainer.WEBM;
        assert VideoCodec.VP9.resolveContainer(VideoContainer.MKV) == VideoContainer.MKV;
        assert VideoCodec.PRORES.resolveContainer(VideoContainer.MP4) == VideoContainer.MOV;

        /* H.264 default export args should not contain streaming flags */
        VideoFFmpegBuilder.ExportConfig h264 = new VideoFFmpegBuilder.ExportConfig(
            VideoCodec.H264, VideoContainer.MP4, VideoFFmpegBuilder.RATE_MODE_QUALITY,
            18, 12000, "medium", "yuv420p", "aac", 192
        );
        List<String> h264Args = VideoFFmpegBuilder.buildRecordArgs(h264, "clip", null, 1920, 1080, 60F, "vflip");
        assert !h264Args.contains("zerolatency") : "H.264 export should not use zerolatency";
        assert h264Args.contains("-crf") && h264Args.contains("18");
        assert h264Args.contains("-movflags") && h264Args.contains("+faststart");
        assert "clip.mp4".equals(h264Args.get(h264Args.size() - 1));

        /* VP9 + WebM + Opus */
        VideoFFmpegBuilder.ExportConfig vp9 = new VideoFFmpegBuilder.ExportConfig(
            VideoCodec.VP9, VideoContainer.MP4, VideoFFmpegBuilder.RATE_MODE_QUALITY,
            24, 10000, "good", "yuv420p", "aac", 192
        );
        assert vp9.container == VideoContainer.WEBM;
        assert "libopus".equals(vp9.audioCodec);
        List<String> vp9Args = VideoFFmpegBuilder.buildRecordArgs(vp9, "clip", new File("track.wav"), 1280, 720, 30F, "vflip");
        assert vp9Args.contains("-deadline") && vp9Args.contains("good");
        assert vp9Args.contains("-c:a") && vp9Args.contains("libopus");
        assert "clip.webm".equals(vp9Args.get(vp9Args.size() - 1));

        /* ProRes + MOV + PCM */
        VideoFFmpegBuilder.ExportConfig prores = new VideoFFmpegBuilder.ExportConfig(
            VideoCodec.PRORES, VideoContainer.MOV, VideoFFmpegBuilder.RATE_MODE_QUALITY,
            3, 0, "hq", "yuv422p10le", "pcm_s16le", 192
        );
        List<String> proresMux = VideoFFmpegBuilder.buildMuxArgs(prores, "clip.mov", "audio.wav", "clip.tmp");
        assert proresMux.contains("pcm_s16le");
        assert !proresMux.contains("-b:a");
        assert "clip.tmp.mov".equals(proresMux.get(proresMux.size() - 1));

        System.out.println("VideoFFmpegBuilderTest passed!");
    }
}
