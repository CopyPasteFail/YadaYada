# Yada Yada v0.1.0 (unreleased)

Initial fork of [HushPod v1.2.8](https://github.com/emkay5771/HushPod/tree/cc38785d8c179a0d422c989196d9cb5e7c7717c8). Android 14 or newer, ARM64. Application ID `io.github.copypastefail.yadayada`, version code 1.

- Import OPML once. Choose Auto-skip, Manual skip or Off independently of word filters. You can override ad handling per show. Skipping keeps the original download intact.
- **Ads & promos** skips sponsors, podcast promotions and subscription pitches at 65% confidence or higher by default. Saved settings are preserved.
- Use the phone alone or pair a Windows CPU worker. Auto can fall back to the phone when the PC is unavailable.
- HTTPS is required. Old HTTP-only feeds need an HTTPS address.
- Android backup keeps selected library and playback state. Private feeds and worker credentials must be re-entered.
- Distribution is via GitHub. Google Play billing and hosted processing have been removed.

The [worker guide](desktop-worker/README.md) covers installation and pairing. The [release checklist](MAINTAINING.md) covers the phone and upgrade tests. Model revisions and hashes are pinned in the engine and worker sources. Detection can miss an ad or skip part of a conversation. Use Undo or Manual skip while evaluating a show.
