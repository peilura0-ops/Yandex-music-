# Open Music Player 5730 — Java ME 0.5.0

A Java ME music player for Nokia 5730 XpressMusic (S60 3rd Edition FP2, 240×320).

## Features in the current source

- Classic keypad-friendly Java ME interface.
- Local library, favourites and playlists stored in RMS.
- Optional phone-folder browsing through JSR-75 FileConnection.
- Local audio playback and direct HTTP/HTTPS audio stream playback through MMAPI.
- Queue controls, next/previous, repeat and shuffle.
- Player screen with volume and seek controls where supported by the device.
- Jamendo public catalogue: popular and new tracks, genre browsing and title search.
- Jamendo Client ID entered in the application and saved locally in RMS; it is not embedded in this repository.
- Jamendo track metadata and licence information are shown when supplied by the API.

## Jamendo API

The catalogue uses Jamendo's public read-only API. Create an application in the Jamendo Developer Portal (https://devportal.jamendo.com/) and use its Client ID in the Настроить Jamendo API menu inside the MIDlet. A Client Secret and user password are not needed for public catalogue requests.

Use the catalogue and audio only in accordance with Jamendo's API terms and the licence shown for each track. Availability of direct audio URLs, permitted playback contexts and redistribution rights can vary by track and licence. The application does not bypass DRM, subscription checks or private-account authentication.

## Device requirements and limitations

- MIDP 2.0 / CLDC 1.1.
- MMAPI / JSR-135 for audio playback.
- Optional JSR-75 FileConnection for browsing local files.
- File access may require a trusted signature and user permission.
- Supported codecs, HTTPS compatibility, buffering and seeking depend on phone firmware and network.
- A successful CI build does not prove that every stream will play on the physical phone.

## Build

GitHub Actions builds the MIDlet for CLDC and publishes OpenMusicPlayer.jar and OpenMusicPlayer.jad as the workflow artifact OpenMusicPlayer5730-0.5.0. The JAD JAR-size field is generated from the actual output.

The current source and build workflow still require a successful Actions run and on-device testing before this release can be called verified.
