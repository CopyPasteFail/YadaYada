# Yada Yada v0.1.0 (unreleased)

Initial fork of [HushPod v1.2.8](https://github.com/emkay5771/HushPod/tree/cc38785d8c179a0d422c989196d9cb5e7c7717c8). Android 14 or newer, ARM64. Application ID `io.github.copypastefail.yadayada`, version code 1.

- Import OPML once. Choose Auto-skip, Manual skip or Off independently of word filters. You can override ad handling per show. Skipping keeps the original download intact.
- **Ads & promos** skips sponsors, podcast promotions and subscription pitches at 65% confidence or higher by default. The new slider offers 25%, 50%, 65%, 80% and 90%. Existing 65% and 80% settings carry over. The former unrestricted option moves to 25%, so detections below that score will play.
- Expand the active profile to switch filters. Tone it down lowers selected words to 10% volume and Family-friendly silences them. The episode preview shows which breaks qualify before you release the slider.
- Use the phone alone or pair a Windows CPU worker. Auto can fall back to the phone when the PC is unavailable.
- HTTPS is required. Old HTTP-only feeds need an HTTPS address.
- Android backup keeps selected library and playback state. Private feeds and worker credentials must be re-entered.
- Distribution is via GitHub. Google Play billing and hosted processing have been removed.

The [worker guide](desktop-worker/README.md) covers installation and pairing. The [release checklist](MAINTAINING.md) covers the phone and upgrade tests. Model revisions and hashes are pinned in the engine and worker sources. Detection can miss an ad or skip part of a conversation. Use Undo or Manual skip while evaluating a show.
