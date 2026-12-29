package io.flutter.plugins.videoplayer;

import android.annotation.SuppressLint;
import android.content.Context;
import android.util.Log;
import androidx.annotation.NonNull;
import androidx.annotation.VisibleForTesting;
import androidx.media3.common.MimeTypes;
import androidx.media3.common.util.UnstableApi;
import androidx.media3.exoplayer.DefaultRenderersFactory;
import androidx.media3.exoplayer.mediacodec.MediaCodecAdapter;
import java.io.IOException;

/**
 * Suraasa patch, not part of the upstream plugin. See PATCH.md.
 *
 * <p>Lets ExoPlayer try the next decoder when the preferred one fails to start. Some MediaTek
 * phones on Android 10 advertise H.264 support but their hardware decoder can't be initialized, and
 * without fallback every video fails there.
 *
 * <p>Debug builds can force that failure on a healthy phone through the adb properties below.
 * Release builds never read them.
 */
@UnstableApi
public final class DecoderFallbackRenderersFactory extends DefaultRenderersFactory {
  /** Set to 1 to make every hardware video decoder fail to start. */
  @VisibleForTesting static final String PROP_FAIL_HARDWARE = "debug.suraasa.fail_hw_video";

  /** Set to 1 to turn decoder fallback off, which is the upstream plugin's behavior. */
  @VisibleForTesting static final String PROP_DISABLE_FALLBACK = "debug.suraasa.no_fallback";

  private static final String TAG = "DecoderFallback";

  private final boolean failHardwareVideo;

  @NonNull
  public static DecoderFallbackRenderersFactory create(@NonNull Context context) {
    boolean failHardwareVideo = BuildConfig.DEBUG && isPropertyOn(PROP_FAIL_HARDWARE);
    boolean disableFallback = BuildConfig.DEBUG && isPropertyOn(PROP_DISABLE_FALLBACK);
    return new DecoderFallbackRenderersFactory(context, !disableFallback, failHardwareVideo);
  }

  @VisibleForTesting
  DecoderFallbackRenderersFactory(
      @NonNull Context context, boolean enableFallback, boolean failHardwareVideo) {
    super(context);
    this.failHardwareVideo = failHardwareVideo;
    setEnableDecoderFallback(enableFallback);
    if (BuildConfig.DEBUG) {
      Log.i(TAG, "fallback=" + enableFallback + " failHardwareVideo=" + failHardwareVideo);
    }
  }

  @NonNull
  @Override
  protected MediaCodecAdapter.Factory getCodecAdapterFactory() {
    MediaCodecAdapter.Factory factory = super.getCodecAdapterFactory();
    return failHardwareVideo ? failingHardwareVideo(factory) : factory;
  }

  /** Wraps {@code delegate} so that hardware video decoders throw, as they do on broken phones. */
  @VisibleForTesting
  @NonNull
  static MediaCodecAdapter.Factory failingHardwareVideo(@NonNull MediaCodecAdapter.Factory delegate) {
    return configuration -> {
      String name = configuration.codecInfo.name;
      if (configuration.codecInfo.hardwareAccelerated
          && MimeTypes.isVideo(configuration.codecInfo.mimeType)) {
        Log.w(TAG, "Forcing decoder failure: " + name);
        throw new IOException("Forced decoder failure: " + name);
      }
      Log.i(TAG, "Starting decoder: " + name);
      return delegate.createAdapter(configuration);
    };
  }

  @SuppressLint("PrivateApi")
  private static boolean isPropertyOn(@NonNull String name) {
    try {
      Object value =
          Class.forName("android.os.SystemProperties")
              .getMethod("get", String.class)
              .invoke(null, name);
      return "1".equals(value);
    } catch (ReflectiveOperationException e) {
      return false;
    }
  }
}
