# Yada Yada

An Android podcast player that finds ads in downloaded episodes and skips them during playback. The original audio stays intact. Yada Yada is a fork of [HushPod](https://github.com/emkay5771/HushPod) and retains its GPL-3.0 license and upstream credits.

**0.1.0 is in development.** No production APK has been released. The first target is Android 14 or newer on ARM64. Distribution is through GitHub Releases.

## Try it

1. Choose on-device processing and download the models over Wi-Fi.
2. Import an OPML subscription list or add an HTTPS feed. OPML does not transfer playback history.
3. Enable sponsor skipping for a show, download an episode and wait for analysis. You can listen before it finishes. Check an unexpected skip with Undo.

## Privacy

The app contacts publishers for feeds, transcripts, artwork and audio, and model hosts for model downloads. Search and optional sync contact their respective providers. Only pair your own computer on a trusted network. Offloading sends episode URLs and metadata to it, and those URLs may grant access to private content. Keep sensitive feeds on the phone. Inspect OPML before sharing it.

## Build from source

Use JDK 17, Android platform 37.0, Build Tools 37.0.0, NDK 27.2.12479018 and CMake 3.22.1. Set ANDROID_HOME to the SDK location.

```sh
./gradlew :core:automute-engine:testDebugUnitTest :app:testFossDebugUnitTest
./gradlew :app:assembleFossDebug
```

Debug installs use a separate package suffix. Keep the release signing key outside the checkout.

## Upstream

The initial source is [HushPod v1.2.8](https://github.com/emkay5771/HushPod/tree/cc38785d8c179a0d422c989196d9cb5e7c7717c8). Keep the Kotlin namespace and native bindings stable. Merge upstream release tags through a review branch, inspect workflows and permissions, and preserve the upstream merge commit when landing changes. Fork versions are independent.

## Optional Windows worker

Follow the [native Windows setup](desktop-worker/README.md) to pair a PC. It uses CPU inference and HTTPS. There is no separate feed list. Keep the models on the phone for Auto fallback.

## Backups and updates

Android backup uses a versioned snapshot of public HTTPS subscriptions, selected global and per-show settings, lists, stations, progress, history and queue order. URLs with credentials, query strings, fragments or recognized private patterns are omitted. A feed with a secret hidden in an ordinary-looking path may evade detection. Mark private feeds as private. OPML export follows the same exclusions.

Episode state is matched after a successful feed refresh. Missing or ambiguous episodes cannot be recovered. Audio, models, ad timestamps, transcripts, sync credentials and worker pairing stay local. Re-pair your PC and add private subscriptions again on a new phone.

See [maintenance and release checks](MAINTAINING.md) for the upstream merge procedure, dependencies, signing and device tests.
