# FujiNet Go Studio II

An RCA Studio II with a [FujiNet](https://fujinet.online/) in it, for Android
phones, tablets and TVs. Boot the FujiNet CONFIG client, browse a network host,
boot a cartridge over the network and play others online, all in one app. The
Android sibling of
[FujiNet Go Studio II Desktop](https://github.com/FujiNetWIFI/fujinet-go-studio2-desktop).

- **The console** is the desktop app's, transposed from MAME: the same picture and
  sound, frame for frame.
- **FujiNet's own firmware** runs inside the app. The cartridge talks to it the
  way the real one does.
- **The BIOS is built in**: it is in the public domain. No game is. Your cartridges
  are your own files, or come from a FujiNet host.

## The keypads

The Studio II has two keypads, A and B, and a CLEAR key. They are drawn like the
real ones: both on the screen, or one of them larger. Keys can be held together,
and a thumb slides from key to key without lifting. As most games steer with the
keys round the 5, a keypad can be a stick instead, with the 5 and the 0 as buttons
beside it. The app keeps the choice for each cartridge.

Gamepads, TV remotes and keyboards work as well, for both keypads, and every
key can be mapped.

## Made for playing

- The machine keeps its own clock and is paced by the display, whatever the
  screen's rate.
- The controls are read just before each frame.
- Sound goes out on Android's low-latency path (AAudio, through Oboe).
- Pictures are drawn on the GPU, on their own thread.
- The FujiNet cartridge answers within the frame, and a slow network does not hold up
  the picture.

## Building

JDK 21, the Android SDK (compile SDK 36), the NDK version named in
`tools/fujinet/build-fujinet.sh`, `bash`, `git`, `python3`, `cmake`.
`local.properties` holds `sdk.dir`.

```bash
tools/build.sh :app:assembleDebug                      # every ABI
tools/build.sh -Pabi=arm64-v8a :app:assembleDebug      # one, faster
tools/build.sh :app:testDebugUnitTest                  # unit tests
tools/build.sh :app:connectedDebugAndroidTest          # on a device
STUDIO2_ROMS=~/carts tools/release-play.sh            # signed APK and AAB
```

The build fetches its own sources at fixed versions:

| What | Where it is pinned |
|---|---|
| The desktop app's emulator, session, input and cartridge | `tools/core/stage-core.sh` |
| FujiNet's cartridge protocol and CONFIG client | the same |
| FujiNet firmware, Mbed TLS | `tools/fujinet/build-fujinet.sh` |

What Android needs differently is in `tools/core/patches/`; the generated trees are
not committed. To change one, edit a copy of the staged tree and run
`tools/core/export-patches.sh`.

## Inside

| Part | Where |
|---|---|
| Picture and pacing | `app/src/main/cpp/display.cpp`, `pacer.h` |
| Sound | `app/src/main/cpp/audio_android.cpp` |
| Bridge to Kotlin | `app/src/main/cpp/jni_bridge.cpp` |
| Touch controls | `ui/ControlsView.kt`, `ui/Layout.kt`, `ui/ControllerArt.kt` |
| Opening files | `Media.kt` |
| Menus and pages | `ui/Screens.kt` |
| Help | `app/src/main/assets/help.md` |

The cartridge dials FujiNet on loopback port 11518. FujiNet's web page is on
11519.

## Licence

GPL-3.0; see [LICENSE](LICENSE), [COMPLIANCE.md](COMPLIANCE.md) and
[THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md). "RCA" and "Studio II" name the
machine; this project is not affiliated with or endorsed by the owners of those
names.
