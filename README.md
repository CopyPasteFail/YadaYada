# Yada Yada

An Android podcast player that finds ads in downloaded episodes and skips them during playback. The original audio stays intact. Yada Yada is a fork of [HushPod](https://github.com/emkay5771/HushPod) and retains its GPL-3.0 license and upstream credits.

**0.1.0 is in development.** No production APK has been released. The first target is Android 14 or newer on ARM64. Distribution is through GitHub Releases.

## Try it

1. Choose on-device processing and download the models over Wi-Fi.
2. In **Add your shows**, search by name, browse the charts or import OPML. Tap a cover to select it. Tap **Selected** to review your picks before finishing. Change the chart region using the country code. OPML does not transfer playback history.
3. Download an episode. Auto-skip jumps past detected ads. Manual skip shows a skip button instead. Use Undo if the player skips something you want to hear.
4. Tap the shield in the full player and expand the active profile. Choose Original audio, Ads & promos, Tone it down, Family-friendly or Custom. Apply it to this episode, keep it across shows until you change it, or save it for this podcast. Playback speed stays the same.

On a show’s **Episodes** tab, **Search** looks in titles and descriptions. **Filter** matches any selected playback status, then narrows the list by download, favorite and new status. For example, choose **Unplayed** and **In progress** with **Downloaded → Yes** for unfinished episodes you can play offline. **Clear** keeps the search. **Show all episodes** clears both while preserving the sort order. Season grouping is under **Sort**.

**Ads & promos** skips sponsors, show promos and subscription pitches at 65% confidence or higher by default. Intros and outros stay on. All auto-skip profiles share the confidence setting. You can override categories for an individual show. Saved choices take precedence over defaults.

Under **Automatic skips**, move the slider toward **More** to include lower scores or **Fewer** to require higher confidence. Open **Episode preview** to see how much audio would be skipped and which breaks qualify. Release the slider to apply the new minimum across shows. To change only one show’s categories, expand **Categories** and enable **Customize for this show**.

**Tone it down** lowers strong and moderate profanity to 10% volume. **Family-friendly** silences all filtered words, including sexual terms and religious exclamations. Selecting a profile in the player leaves your app-wide mute style alone.

Changing confidence or categories uses the scores saved with the download. It does not rerun the models or uncover breaks the detector missed. For a checked download, switching profiles uses the existing timestamps. If you want playback to wait for analysis, turn on **Wait for filtering before playing**. Choosing Family-friendly alone still allows unchecked audio when that setting is off.

## Privacy

The app contacts publishers for feeds, transcripts, artwork and audio, and model hosts for model downloads. Setup uses Apple Podcasts for regional charts, search terms and feed lookups. Disabling Apple Podcasts in Privacy turns off these directory requests. Optional sync contacts your chosen provider. Only pair your own computer on a trusted network. Offloading sends episode URLs and metadata to it, and those URLs may grant access to private content. Keep sensitive feeds on the phone. Inspect OPML before sharing it.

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

Android backup uses a versioned snapshot of public HTTPS subscriptions, selected global and per-show settings, lists, progress, history and queue order. URLs with credentials, query strings, fragments or recognized private patterns are omitted. A feed with a secret hidden in an ordinary-looking path may evade detection. Mark private feeds as private. OPML export follows the same exclusions.

Episode state is matched after a successful feed refresh. Missing or ambiguous episodes cannot be recovered. Audio, models, ad timestamps, transcripts, sync credentials and worker pairing stay local. Re-pair your PC and add private subscriptions again on a new phone.

See [maintenance and release checks](MAINTAINING.md) for the upstream merge procedure, dependencies, signing and device tests.
