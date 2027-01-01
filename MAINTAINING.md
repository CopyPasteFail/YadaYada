# Maintaining Yada Yada

The Android app and desktop worker share a release. The fork starts at version 0.1.0, Android version code 1. Its source baseline is [HushPod v1.2.8](https://github.com/emkay5771/HushPod/tree/cc38785d8c179a0d422c989196d9cb5e7c7717c8). Keep the upstream Kotlin and JNI namespaces. The install ID, user-facing name, pairing scheme, release tags and signing key belong to this fork.

## Bring in an upstream release

GitHub's **Sync fork** button can bring back upstream workflows without review. Use a normal merge through a pull request in CopyPasteFail/YadaYada. Set up the clone once.

```sh
git remote add upstream https://github.com/emkay5771/HushPod.git
git remote set-url --push upstream DISABLED
```

With a clean tree, set `tag` to a reviewed upstream tag. Set `previous` to the last upstream commit accepted here. Run these commands in Bash.

```sh
set -e
test -z "$(git status --porcelain)"
test "$(git remote get-url --push origin)" = https://github.com/CopyPasteFail/YadaYada.git
test "$(gh api user --jq .login)" = CopyPasteFail
previous=cc38785d8c179a0d422c989196d9cb5e7c7717c8
git fetch --no-tags origin refs/heads/main:refs/remotes/origin/main
git fetch --no-tags upstream "refs/tags/${tag:?set tag}:refs/tags/upstream/$tag"
candidate=$(git rev-parse "refs/tags/upstream/$tag^{commit}")
git merge-base --is-ancestor "$previous" "$candidate"
git log --oneline "$previous..$candidate"
git diff --stat "$previous" "$candidate"
git diff "$previous" "$candidate" -- .github gradle app/build.gradle.kts core/automute-engine/build.gradle.kts desktop-worker/pyproject.toml
```

Compare the resolved SHA with the published commit. If the candidate is already in main, stop. Review a diverging history separately. For a normal update, start the merge without committing.

```sh
git switch -c "sync/$tag" origin/main
git merge --no-ff --no-commit "$candidate"
git restore --source=HEAD --staged --worktree -- .github
```

Review all changes before pushing, even when Git merges cleanly. Manually incorporate any useful CI changes. Keep this fork's HTTPS policy, app identity, version, backup allowlist, pairing and phone fallback. Check for paid services, new permissions, release keys, unverified model downloads and changed native libraries. Record the accepted upstream tag and SHA in the release notes and update the previous commit above. Resolve conflicts, run the checks and review the staged diff.

```sh
git diff --cached --check
git commit -m "Merge HushPod $tag"
git push -u origin "sync/$tag"
gh pr create --repo CopyPasteFail/YadaYada --base main --head "sync/$tag"
```

Use a merge commit when landing the PR. This preserves ancestry for the next update. No automation merges upstream into main.

## Dependency and test policy

Prefer the latest compatible stable version for changes. Keep full commit pins on Actions, hashes on external archives and a reviewed lockfile diff for each update. Dependabot checks Gradle, uv and Actions weekly. Keep the nightly OSV scan on main. OSV checks Maven and Python packages. Review native advisories separately, including the bundled sherpa-onnx 2.0.4 AAR, llama.cpp b11671 and the Windows CPU wheel. Verify any change in the archive hashes against the publisher and update the native input checklist only after review.

The [Windows wheel check](.github/workflows/windows-wheel.yml) runs on Mondays at 06:33 UTC and on demand from main. It checks the upstream SHA-256, then tests the candidate on a read-only Windows runner. Only a separate job can propose the two dependency files. GitHub may ask you to approve the PR checks. Review the diff before starting them. The workflow never approves or merges a PR and respects closed proposals for the same version.

Run the commands in [checks.yml](.github/workflows/checks.yml). Kotlin formatting covers Gradle scripts and Kotlin files introduced by this fork, leaving inherited formatting intact. Android Lint covers the app release and engine. clang-tidy uses the pinned NDK and the ARM64 compilation database. The worker uses Ruff and pytest. Its Windows smoke test uses speech synthesized by Windows to verify that the CPU path reaches the classifier. Accuracy needs separate tests on actual podcasts.

For a reviewed dependency update only, regenerate locks with the same variants used by the build.

```sh
./gradlew --no-parallel --write-locks \
  :app:testFossDebugUnitTest :core:automute-engine:testDebugUnitTest \
  :app:assembleFossDebug :app:assembleFossDebugAndroidTest :core:automute-engine:assembleDebugAndroidTest \
  :core:automute-engine:lintDebug :app:lintFossRelease :app:assembleFossRelease
(cd desktop-worker && uv lock --upgrade && uv sync --locked --extra dev)
```

Run the checks again without lock-writing flags.

## Before publishing

1. Bump versionName and versionCode in the app, update the worker's pyproject and module version, refresh the uv lock and record the changes in the release notes. The first release uses the initial values.
2. Keep one permanent release key outside Git and CI. Back it up encrypted offline. Use the main-only GitHub environment named **release**. Configure its secrets `KEYSTORE_BASE64`, `STORE_PASSWORD`, `KEY_PASSWORD` and `KEY_ALIAS`. Set `CERT_SHA256` to the public signing certificate's SHA-256 in hexadecimal without colons. Keep the certificate fingerprint separately so future releases can be checked.
3. Run **Yada Yada checks** manually on protected main with the draft option. The signing job receives only the checked APK. It checks alignment, signs, verifies the certificate and creates an unpublished GitHub draft with checksums and the commit SHA. Never substitute the debug key.
4. Compare the draft's SHA-256 and signing certificate with local records. Run the device checks below on the actual release APK. Publish the exact tested draft only after they pass. From the second release on, test an in-place upgrade with the previous release installed.

## Device checks without Android Studio

Use an authorized ARM64 Android 14 or newer device or emulator and SDK Platform Tools. Select the intended device explicitly if several are connected.

```sh
adb devices
./gradlew :core:automute-engine:connectedDebugAndroidTest :app:connectedFossDebugAndroidTest
adb install -r YadaYada-0.1.0.apk
```

- Import OPML, add another show normally, download in the background, then play offline. Check Off, Manual skip, Auto-skip and Undo. Test a host-read promotion, several fast ads, a cross-promotion and clean speech about a product. Record missed ads and seconds of editorial speech lost.
- Confirm that a stream and a replacement file with a different digest never reuse old skips. Try cancellation, model download interruption, playback before analysis completes and low storage.
- Pair a PC, verify its fingerprint, then try the wrong certificate and wrong token. Shut down the PC, change Wi-Fi and interrupt an active job. Check Auto fallback and verify that private shows stay local.
- Test backup on a disposable device using synthetic credentials. Restore to a new install. Verify public subscriptions, preferences, matching episode progress, history and queue after refresh. Verify there is no bulk download, credential, saved token, transcript, audio or model in the snapshot. Check the OPML omission count.
- Test screen-off downloads, reboot and battery restrictions on Xiaomi hardware. A force-stopped app needs a user launch before Android resumes work.
