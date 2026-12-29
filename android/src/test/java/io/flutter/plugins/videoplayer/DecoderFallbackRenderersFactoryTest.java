package io.flutter.plugins.videoplayer;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import android.content.Context;
import android.media.MediaFormat;
import android.os.Handler;
import android.os.Looper;
import androidx.media3.common.Format;
import androidx.media3.common.MimeTypes;
import androidx.media3.exoplayer.Renderer;
import androidx.media3.exoplayer.audio.AudioRendererEventListener;
import androidx.media3.exoplayer.mediacodec.MediaCodecAdapter;
import androidx.media3.exoplayer.mediacodec.MediaCodecInfo;
import androidx.media3.exoplayer.mediacodec.MediaCodecRenderer;
import androidx.media3.exoplayer.video.VideoRendererEventListener;
import androidx.test.core.app.ApplicationProvider;
import java.io.IOException;
import java.lang.reflect.Field;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;

@RunWith(RobolectricTestRunner.class)
public final class DecoderFallbackRenderersFactoryTest {
  private static final Format VIDEO =
      new Format.Builder().setSampleMimeType(MimeTypes.VIDEO_H264).build();

  @Test
  public void create_turnsFallbackOnByDefault() throws Exception {
    Context context = ApplicationProvider.getApplicationContext();
    assertEquals(true, videoRendererFallback(DecoderFallbackRenderersFactory.create(context)));
  }

  @Test
  public void fallbackCanBeTurnedOffToShowTheUpstreamBug() throws Exception {
    Context context = ApplicationProvider.getApplicationContext();
    assertEquals(
        false,
        videoRendererFallback(new DecoderFallbackRenderersFactory(context, false, false)));
  }

  @Test
  public void forcedFailure_failsHardwareVideoOnly() throws Exception {
    MediaCodecAdapter adapter = mock(MediaCodecAdapter.class);
    MediaCodecAdapter.Factory delegate = mock(MediaCodecAdapter.Factory.class);
    when(delegate.createAdapter(any())).thenReturn(adapter);
    MediaCodecAdapter.Factory factory =
        DecoderFallbackRenderersFactory.failingHardwareVideo(delegate);

    MediaCodecAdapter.Configuration hardware = video("OMX.MTK.VIDEO.DECODER.AVC", true);
    assertThrows(IOException.class, () -> factory.createAdapter(hardware));
    verify(delegate, never()).createAdapter(hardware);

    assertSame(adapter, factory.createAdapter(video("c2.android.avc.decoder", false)));
    MediaCodecAdapter.Configuration audio =
        MediaCodecAdapter.Configuration.createForAudioDecoding(
            codec("OMX.MTK.AUDIO.DECODER.AAC", MimeTypes.AUDIO_AAC, true),
            new MediaFormat(),
            new Format.Builder().setSampleMimeType(MimeTypes.AUDIO_AAC).build(),
            null,
            null);
    assertSame(adapter, factory.createAdapter(audio));
  }

  /** Reads the flag off the renderer ExoPlayer would really use, not off the factory. */
  private static boolean videoRendererFallback(DecoderFallbackRenderersFactory factory)
      throws Exception {
    Renderer[] renderers =
        factory.createRenderers(
            new Handler(Looper.getMainLooper()),
            mock(VideoRendererEventListener.class),
            mock(AudioRendererEventListener.class),
            cues -> {},
            metadata -> {});
    Field field = MediaCodecRenderer.class.getDeclaredField("enableDecoderFallback");
    field.setAccessible(true);
    return field.getBoolean(renderers[0]);
  }

  private static MediaCodecAdapter.Configuration video(String name, boolean hardware) {
    return MediaCodecAdapter.Configuration.createForVideoDecoding(
        codec(name, MimeTypes.VIDEO_H264, hardware), new MediaFormat(), VIDEO, null, null);
  }

  private static MediaCodecInfo codec(String name, String mimeType, boolean hardware) {
    return MediaCodecInfo.newInstance(
        name, mimeType, mimeType, null, hardware, !hardware, hardware, false, false);
  }
}
