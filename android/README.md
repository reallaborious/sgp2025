# SPGP for Android

Native offline app for Android 8.0 and later. Use synthetic inputs during testing.
The generator preserves the legacy MD5-based behavior of [dark](../spgp-dark.js)
and [light](../spgp-white.js). The app requests no permissions.

## Build and test

Use a checkout of reallaborious/sgp2025 with the android directory alongside
the two bookmarklets. On Linux x86-64 install Bash, curl, zip, unzip, sha256sum,
JDK 21 with keytool, Node.js 22 or 24 and the Android SDK command-line tools.
Set ANDROID_HOME to the SDK directory and put sdkmanager on PATH. With SDK
licenses accepted, run these commands from the repository root.

```bash
sdkmanager 'platforms;android-26' 'platforms;android-35' 'build-tools;35.0.0'
bash android/test.sh
bash android/startup.sh
bash android/build.sh
```

The first and third commands download missing SDK and test dependencies.
The test runner checks SHA-256 hashes before using each dependency. No
test dependencies are packaged in the APK.

- The compatibility test compares both scripts to Java over 10 synthetic
  fixtures, 21 lengths, both trimming choices and both symbol modes. This
  includes Unicode, whitespace, URLs, prefill and all eight symbols. It also
  checks history filtering, ordering and removal.
- The Robolectric tests cover launching the activity and sharing a URL on
  APIs 26, 28 and 35. They exercise live typing and focus, slider changes,
  trimming, reveal, hide, copy, symbols, theme switching, history and clearing on stop.
- To prevent the Android 9 launch regression, the activity and generator
  compile against API 26. A separate guarded helper uses newer content
  capture APIs. The build script signs android/build/SPGP.apk with a
  one-use debug key, removes that key and prints verification and SHA-256.
  Rebuilds have different signatures and checksums.

## Continuous integration and APK downloads

Open [Android builds](https://github.com/reallaborious/sgp2025/actions/workflows/spgp-android.yml).
Choose **SPGP main** or **SPGP PR** followed by the PR number. Check the
commit and download **SPGP.apk** from the successful run while signed in.
This is a debug build. The run summary contains the APK's SHA-256.

Pushes to main and PR openings, updates and reopens run compatibility,
activity and package checks before uploading the APK. A manual run on main
can refresh its build. The Android workflow keeps one successful APK for main
and one per open PR. Failed tests leave the previous download available.
New builds supersede older ones by run number, even if runs finish out of
order. Closing or merging a PR removes its APK. GitHub retains the run logs.
The remaining artifacts expire after 90 days or the repository's lower limit.

The build runs without write access. Cleanup reads run and PR metadata
and deletes only matching Android artifacts. Fork cleanup and the PR close
handler require the retention workflow on the default branch. Neither
checks out PR code nor downloads artifacts. No release is published.

For a permanently signed APK, open [SPGP Android release](https://github.com/reallaborious/sgp2025/actions/workflows/spgp-android-release.yml)
and run it on **main**. The workflow also builds the first signed APK on a
push changing Android files or the release workflow on `feat/spgp-android`.
Download **SPGP-release.apk** from the successful run. The job verifies the
APK signature on Android 9 (API 28), alignment, package, label and permissions,
and records the signing certificate fingerprint and APK checksum. Signing
uses the repository Actions secrets only in the signing step. PR debug jobs
use disposable keys. `bash android/build.sh release` builds the aligned,
unsigned APK locally at `android/build/SPGP-unsigned.apk`.

Uninstall the disposable-key debug build before installing the first signed
release. Uninstalling deletes its local domain history and theme preference.
For subsequent releases, keep the permanent signing key and increase
`android:versionCode` so Android can install updates in place.

## Device checks

Open the APK on a test device.
Launch SPGP in airplane mode. Try a synthetic master and www.example.test.
The result appears as soon as both fields contain text. It changes with
each edit to the master, domain, optional secret, length or either checkbox.
Reveal keeps the output visible as you type. Clearing either required field
removes the result and restores masking. Only Copy writes to the clipboard
and remembers the domain, so typing does not save partial entries.
Compare with the same manual input in either bookmarklet. The defaults
are length 10, trimming on and symbols off. Check lengths 4 and 24 and a
Unicode secret. Reveal, hide and copy to a disposable local text field.
Clear the system clipboard afterward.

Share a single HTTP(S) URL to prefill from its hostname. Sharing
https://www.example.test/path yields example.test. Manual input keeps
the leading www. until trimming is applied. Trimming keeps only the last
two labels, even for a.example.co.uk, which becomes co.uk.

Search History by substring, select an entry and use Remove. Switch themes
and reopen the app. Sensitive fields clear when the activity stops. The app
stores only theme and domain history. Entries containing @, /, ?, # or a
colon are omitted from history to avoid saving credentials or tokens.
Copy sends the result to the system clipboard with a sensitive flag.
Keyboard and clipboard retention depend on the device.
