# Yandex Music 5730 — Java ME 0.3.0

A Java ME music player shell for Nokia 5730 XpressMusic (S60 3rd Edition FP2, 240×320).

## Implemented in source

- Classic Java ME lists, forms, commands and dialogs.
- Persistent local library and favourites (RMS).
- File browser using optional JSR-75 FileConnection.
- Playback of local audio files through MMAPI (JSR-135).
- Direct HTTP/HTTPS audio stream playback.
- Queue, next/previous, repeat and shuffle.
- Player screen with volume and seek controls.
- Named playlist creation and storing the currently playing track.
- Yandex Music search handoff to the phone browser.

## Yandex Music integration status

This is not an official Yandex Music client and does not yet browse or play the Yandex catalogue inside the application. Yandex does not provide a confirmed public third-party music-catalog API for this use. Community-maintained documentation describes undocumented endpoints; relying on those would be fragile and may not be authorized. This project therefore does not scrape the service, collect account passwords, or bypass authentication, subscription checks, or DRM. The search item opens Yandex Music in the browser.

## Device requirements and limitations

- MIDP 2.0 / CLDC 1.1
- MMAPI / JSR-135 for playback
- Optional JSR-75 FileConnection for browsing local files
- File access may require a trusted signature and user permission.
- Supported audio codecs and seek support depend on the phone firmware.
- Some files or HTTPS streams may not be playable on the device.

## Build status

Source files are provided, but no installable JAR has been compiled or verified on a Nokia 5730 yet. The build environment must include the Java ME SDK APIs for MIDP 2.0, CLDC 1.1, MMAPI and JSR-75. Update JAR size and URL in the JAD after building.
