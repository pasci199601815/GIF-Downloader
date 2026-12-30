[![CI](https://github.com/pasci199601815/GIF-Downloader/actions/workflows/ci.yml/badge.svg)](https://github.com/pasci199601815/GIF-Downloader/actions/workflows/ci.yml)

<img src="docs/icon.svg" width="96" alt="App icon">

# GIF Downloader

X (Twitter) stores GIFs as MP4 videos. This Android app turns them back into real GIF files.

1. In X, tap **Share** on a post with a GIF and choose **Save as GIF**. You can also paste a link in the app.
2. The app downloads the video, converts it with FFmpeg and saves the GIF to `Pictures/GIFs`.

A sheet on top of X shows the link and lets you change the quality, frame rate and folder before you save. Tick **Don't ask again** to save shared posts right away; **Settings → Ask before saving** turns the sheet back on.

The conversion runs in the background and a notification shows the GIF once it is saved: playing on Android 14 and newer, as a still image before. **Share** and **Open** are right below it. For a post with several GIFs, it shows the first one, **Share** sends all of them, and a tap opens the app. If notifications are off, the app opens instead.

Links from x.com, twitter.com, t.co and mirrors such as fxtwitter.com, vxtwitter.com work. Any other site works too if its links contain `/status/<id>`.

**History:** keeps every GIF that the app saved until you remove it. A tap on a GIF opens it, and a tap on the author and date below it opens the post on X. Hold an entry or tap **Select** to share or remove several at once. Removing keeps the GIF files unless you tick **Also delete the GIFs from this phone**, and **Undo** brings everything back for a few seconds. A tap on the top bar leads back to the top.

**Settings:** GIF quality, maximum frame rate, destination folder, asking before a shared post is saved, checking for updates, and a light, dark or system theme.

**Privacy:** X offers no open lookup, so the app asks fxtwitter.com for the video address and vxtwitter.com as a backup. These services see which post you convert. Updates come from GitHub, which sees your IP address when the app checks for them.

**Help:** the **?** button at the top explains the steps, and the **i** button shows the version, updates, privacy and libraries.

**Updates:** when you open the app, it looks for a newer version at most once a day and shows a dot on the **i** button if there is one. Nothing is downloaded by itself, and **Settings → Check for updates automatically** turns this off. **i (About) → Check for updates** looks for a newer release here on GitHub, shows what changed and installs it. The first time, Android asks you to allow installs from this app. The download continues when you leave the app and stays saved until it is installed. Android 12 and newer usually install it without another question. The app confirms the new version the next time you open it. **i (About) → What's new** lists the changes of every version, also without internet.

## Install

Download the APK from [Releases](../../releases) and open it on your phone. It needs Android 10 or newer and a 64-bit ARM phone (`arm64-v8a`, which includes ARMv9).

## Development

You need JDK 17 and the Android SDK.

| Task | Command |
| --- | --- |
| Debug build | `./gradlew :app:assembleDebug` |
| Lint and unit tests | `./gradlew :app:lintDebug :app:testDebugUnitTest` |
| FFmpeg and storage tests (emulator) | `./gradlew :app:connectedDebugAndroidTest` |
| UI tests (x86_64 emulator) | `./gradlew :app:assembleE2e`, then in `e2e/`: `npm ci && npx playwright install android && npm test` |

The UI tests use Playwright's Android support and a local stand-in for the lookup service.

CI runs all of these on every pull request and on `main`, except when only `README.md` changed. On `main` they still run then if the current version is not released yet.

## Releases

Every commit on `main` produces a signed APK as a workflow artifact. To publish a release, set `appVersion=<major>.<minor>.<bugfix>` in `gradle.properties`, describe the changes in `CHANGELOG.md` and merge both.

If `main` has a version without a tag, CI runs all tests, tags the commit as `v<appVersion>` and attaches the APK to a GitHub release, together with the `update.json` that installed apps read to find updates and to check the download (`sha256`). Signing uses the repository secrets `SIGNING_KEYSTORE_BASE64` (a PKCS12 file with the key alias `release`) and `SIGNING_PASSWORD`. Updates only install over an older version if the key stays the same.

## License

The code is under the [MIT License](LICENSE). The app lists all libraries and their licenses under **i (About)**; add new dependencies to `Libraries.kt`.

FFmpeg is included through [ffmpeg-kit](https://github.com/sk3llo/ffmpeg_kit_flutter_android/tree/min) as shared libraries under the LGPL 3.0.

This project is not affiliated with X Corp. X and Twitter are trademarks of X Corp.
