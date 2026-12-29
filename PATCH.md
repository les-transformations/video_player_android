# video_player_android 2.9.4 with decoder fallback

This is [`video_player_android`](https://pub.dev/packages/video_player_android) 2.9.4 with one behavior change: ExoPlayer may try the next decoder when the preferred one fails to start.

## Why

Some MediaTek phones on Android 10 say they support H.264, but their hardware decoder can't be initialized. The upstream plugin leaves decoder fallback off, so every video fails there with `MediaCodecVideoRenderer error ... format_supported=YES`.

Upstream fix, still open: https://github.com/flutter/packages/pull/12837

## Use it

```yaml
dependency_overrides:
  video_player_android:
    git:
      url: https://github.com/les-transformations/video_player_android.git
      ref: <commit sha>
```

## What changed

- Added `DecoderFallbackRenderersFactory.java` and its test.
- `TextureVideoPlayer` and `PlatformViewVideoPlayer` pass that factory to `ExoPlayer.Builder`.
- `android/build.gradle` turns on `buildConfig`.
- Left out `example/`, `pigeons/` and the Dart `test/` folder.

The first commit is the unmodified release, so `git diff` against it shows the whole patch.

## Test it on a healthy phone

Debug builds read two adb properties when a player is created. Release builds ignore them. Reopen the video after changing one.

Break every hardware video decoder, with fallback on. Videos should still play:

    adb shell setprop debug.suraasa.fail_hw_video 1
    adb shell setprop debug.suraasa.no_fallback 0

Also turn fallback off, to see the original bug. Videos should fail to load:

    adb shell setprop debug.suraasa.no_fallback 1

See which decoder was used:

    adb logcat -s DecoderFallback

Set both back to 0 when done. A reboot also clears them.

## Tests

From an app that depends on this package, in its `android/` folder:

    ./gradlew :video_player_android:testDebugUnitTest

## License

BSD, same as upstream. See `LICENSE`.
