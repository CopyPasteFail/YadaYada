# Yada Yada on Windows

The optional worker uses your PC's CPU while it's awake and reachable. The phone chooses which episodes to process. The PC fetches each eligible episode once and returns the audio and skip times together. The phone checks the audio digest. A second download of the same URL can contain different ads.

You can leave the worker off and use the phone alone. No account, payment card, GPU, Docker, WSL or separate subscription list is required.

## Set up Windows 11 x64

Install Git, [uv](https://docs.astral.sh/uv/getting-started/installation/) and [FFmpeg](https://ffmpeg.org/download.html#build-windows). Both ffmpeg and ffprobe must be on your PATH. Run the following in a regular PowerShell terminal. Use a full checkout so setup can find the repository's ONNX classifier.

```powershell
git clone https://github.com/CopyPasteFail/YadaYada.git
Set-Location YadaYada/desktop-worker
Get-Command ffmpeg, ffprobe
uv sync --locked --extra ml
uv run --no-sync hushpod-worker setup --profile fast
uv run --no-sync hushpod-worker pair
uv run --no-sync hushpod-worker
```

The Python version and dependencies are pinned. The fast profile downloads about 700 MB for English Whisper and Qwen embeddings, plus optional speaker identification. The classifier reads the transcript and audio features. You don't need a chat model. Setup synthesizes a short spoken example using the local Windows voice. Resolve any error before installing an automatic startup task.

## Pair once

1. Allow inbound TCP 8765 on the **private** home network for the local subnet only. Keep the port closed on public networks and on the router.
2. On the phone, install the on-device models for fallback. In processing settings, choose Desktop. Enter the HTTPS address, token and SHA-256 printed by the pair command. Alternatively, open the pairing code with a trusted phone camera if it supports custom app links. Compare the fingerprint with the PC before accepting.
3. Choose Auto for downloads. If the PC is asleep, unavailable or fails authentication, Auto falls back to the phone. Explicit desktop-only requests can retry. Shows with a known non-English language use the phone.
4. Download a public episode. Check that the worker handles it. Disconnect the PC and repeat with a different episode to verify the phone fallback.

The token and QR code give access to your worker. Keep them out of screenshots and logs. A new certificate or changed address requires pairing again. Do not install the certificate as a phone-wide trusted CA.

## Start at sign-in

Open Task Scheduler and create one task under your normal account. Set the trigger to **At log on**. Use the full program path and arguments printed by setup. Leave elevated privileges off. Start the task and check the connection on the phone before relying on it. A DHCP reservation prevents the address from changing.

The default data folder is `$HOME\.yadayada-worker`. It holds the private key, pairing token, models and episode cache. Stop the worker before clearing its cache or updating the checkout. The command below keeps its models and identity.

```powershell
uv run --no-sync hushpod-worker --clear-cache
```

## Windows wheel compatibility

The Windows x64 worker uses the official CPU wheel pinned in [pyproject.toml](pyproject.toml). Version 0.3.38 imported successfully but its native backend failed during initialization on the GitHub Windows runner with error 0xc000001d. The [weekly check](../.github/workflows/windows-wheel.yml) skips that build and tests newer stable CPU wheels before proposing an update. Other platforms keep their own locked packages.

## Upgrade or test

Check out the matching Yada Yada release, run the locked sync and setup again, and restart the task. Reuse the same data folder. The executable keeps the upstream name for compatibility.

```powershell
uv sync --locked --extra ml --extra dev
uv run --no-sync ruff check
uv run --no-sync pytest -q
uv run --no-sync hushpod-worker setup --profile fast
```
