# Barrier

Block distracting apps on Android, and unblock them only by tapping a physical NFC tag or scanning a QR code.

Leave the tag somewhere inconvenient (your desk, the front door, a drawer in another room) so that getting back into Instagram takes a deliberate walk, not a reflexive thumb.

- **Pick the apps to block.** Common distractions (Instagram, TikTok, X, Reddit, YouTube…) are suggested first, and there's fuzzy search for everything else.
- **Three kinds of trigger:**
  - **Lock / Unlock:** one tag that flips the barrier up and down.
  - **Lock** and **Unlock:** a one-way pair, e.g. Lock by your desk, Unlock by the front door.
- **NFC or QR.** Write NFC stickers from inside the app, or share or print QR codes at an exact size. QR codes also work from your normal camera app.
- **No account, no internet, no data collection.** Everything stays on your phone.

Requires Android 8.0 or newer. NFC is optional; QR codes work on any phone with a camera.

## Install

Barrier isn't on the Play Store. Install it straight from GitHub:

1. On your phone, open the [**Releases**](../../releases) page and download the latest `Barrier-x.y.z.apk`.
2. Open the downloaded file. If Android asks, allow your browser to **install unknown apps**.
   Play Protect may warn that the app is from an unknown developer: tap **More details → Install anyway**.
3. **Allow restricted settings (Android 13+).** Android blocks downloaded apps from using accessibility until you allow it:
   1. Open **Settings → Apps → Barrier**.
   2. Tap the **⋮** menu (top right) → **Allow restricted settings**, and confirm.

   If you don't see that option, skip this step; your phone doesn't need it.
4. Open Barrier and follow the three setup steps on the home screen.

### Getting updates

Install [**Obtainium**](https://github.com/ImranR98/Obtainium) and add this repository's URL. It will notify you about new Barrier releases and install them for you.

Or just download and open the newer APK from Releases; it installs over the old one and keeps your settings.

### Verifying the download (optional)

Every official Barrier APK is signed with the same key. Its SHA-256 certificate fingerprint is:

```
d3:8c:bb:0e:92:4f:d1:77:c5:2c:ba:8b:02:08:b0:da:3a:35:c9:de:ef:07:de:a6:e1:c9:f4:53:30:85:06:44
```

To check it on a computer with the Android SDK: `apksigner verify --print-certs Barrier-x.y.z.apk`

## Setup

1. **Enable the blocker service.** Barrier uses Android's Accessibility API *only* to see which app is opening, so it can cover the ones you've chosen while the barrier is up. It never reads screen content.
2. **Choose apps to block.**
3. **Set up your triggers** under **Tags & QR codes**:
   - **NFC:** tap *Write to NFC tag* and hold a sticker to the back of your phone. NTAG213 / NTAG215 stickers are cheap and work well.
   - **QR:** *Share* or *Print* the code, then stick it where you want it.

Scan to raise the barrier. Blocked apps get covered by a "Barrier is up" screen until you scan again (or scan an Unlock tag).

> Barrier is a commitment device, not a lock. Anyone holding the phone can still turn off the service in Settings or uninstall the app. The point is to add friction, not to be unbreakable.

## Building from source

You need JDK 17+ (21 recommended) and the Android SDK (platform 37). Then:

```sh
./gradlew assembleDebug        # debug build: app/build/outputs/apk/debug/
./gradlew testDebugUnitTest    # unit tests (run on your computer, no phone needed)
./gradlew installDebug         # install on a connected phone
```

Debug builds include a "Debug: simulate a scan" button for testing without a tag.

### Making a release (maintainer)

Release builds are signed with a key that isn't in this repo. Its location and passwords come from `~/.gradle/gradle.properties`:

```properties
BARRIER_RELEASE_STORE_FILE=/path/to/barrier-release.jks
BARRIER_RELEASE_STORE_PASSWORD=...
BARRIER_RELEASE_KEY_ALIAS=barrier
BARRIER_RELEASE_KEY_PASSWORD=...
```

Without them, `assembleRelease` produces an unsigned APK.

1. Bump `versionCode` (+1) and `versionName` in `app/build.gradle.kts`.
2. `./gradlew assembleRelease`
3. Copy `app/build/outputs/apk/release/app-release.apk` to `dist/Barrier-<versionName>.apk`.
4. Commit, tag (`git tag v<versionName>`), push, and create a GitHub Release with the APK attached.

## License

[MIT](LICENSE)
