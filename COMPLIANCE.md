# Licensing and compliance

| Component | Licence | How it enters the build |
|---|---|---|
| This app | GPL-3.0-or-later | this repository |
| FujiNet Go Studio II Desktop's core (session, input, cartridge) | GPL-3.0-or-later | fetched at a fixed version by `tools/core/stage-core.sh` |
| The console, transposed to C from MAME's Studio II, CDP1802 and CDP1861 | BSD-3-Clause | part of the desktop's core, notices kept in each file |
| The beeper, ported from the RCA Studio II core for MiSTer | GPL-2.0-or-later; © Elle Ball | part of the desktop's core |
| FujiNet firmware, and its Studio II cartridge and CONFIG client | GPL-3.0-or-later | the cartridge's sources are staged by `tools/core/stage-core.sh`; `libfujinet.so` is built by `tools/fujinet/build-fujinet.sh` |
| Mbed TLS | Apache-2.0 or GPL-2.0-or-later | built with the firmware |
| Oboe, AndroidX, Jetpack Compose, Kotlin | Apache-2.0 | Gradle |

The combined work is distributed under **GPL-3.0**. This repository, with the
sources its scripts fetch, is the corresponding source.

## Changes to other people's code

- The desktop core: `tools/core/patches/`, one file for each purpose.
- FujiNet firmware: `tools/fujinet/build-fujinet.sh` and `tools/fujinet/patches/`
  hold every change (a shared library, an entry point the app calls, Android's
  paths, and Mbed TLS).

## ROMs

The console's BIOS is built into the app. It is in the public domain. It holds the
console's system ROM and its built-in games. The only other Studio II program in the
app is FujiNet's own CONFIG client. A user can import a BIOS of their own on the
device. No cartridge is in the app or in this repository, and none is fetched unless
the user asks FujiNet for it.

`tools/release-play.sh` looks for cartridges in every file of a release before it
passes.
