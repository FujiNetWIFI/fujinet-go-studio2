# Getting started

FujiNet Go Studio II is an RCA Studio II with a FujiNet cartridge in its slot. The FujiNet runs inside the app, so CONFIG comes up at once and can boot games from the network.

1. **Pick a game in CONFIG.** Choose a host (the SD folder or a server on the network) and a game on it: **2** and **8** move, **5** opens, **0** goes back. FujiNet sends the game to the cartridge and it starts. See [FujiNet](#fujinet).
2. **Or open a cartridge of your own.** **Cartridges** in the menu takes a `.st2`, `.bin` or `.rom` image, or a `.zip` of one. See [Cartridges](#cartridges).
3. **Play.** Use the keypads on the screen, a gamepad or a keyboard. See [Controllers and keys](#controllers-and-keys).

## This Help

The box at the top finds every section that has all the words you type. The **?** on a page opens the topic for that page.

# The screen

The picture is at the top with the keypads under it. Hold the device sideways and they move to both sides of the picture. The menu is the button with three lines; on a TV, or with a gamepad, press **Back**.

The bar over the picture has the status, and buttons for the on-screen controls, cartridges, FujiNet's configuration page and Reset to CONFIG. The dot is lit while the cartridge is connected to FujiNet, and the text names the cartridge or FujiNet's state.

Messages (a cartridge opened, a gamepad connected) show for a few seconds over the picture.

## Reset

- **Reset to CONFIG** turns the console off and on: it ejects the cartridge and boots CONFIG. It is the way out of a game.
- **CLEAR** is the console's own key: it starts the cartridge over. Many of the old games want it for another round.

## Behind other apps

The console and FujiNet keep running while you use another app, so a network game stays connected. A notification shows they are running. They are silent there unless **Sound behind other apps** is on in [Settings](#settings). **Shut down**, in the menu and in the notification, stops everything.

## On a TV

Many TVs have no file picker. There are two other ways to bring in a cartridge:

- **From a file manager app**: choose the file and open it with, or share it to, FujiNet Go Studio II.
- **From a computer**: copy the files to the TV's folder `Android/data/online.fujinet.go.studio2/files`, for example with `adb push`, then choose **Open a file…** in the app, or **Import cartridge to SD** for CONFIG to boot them. It takes them in and empties the folder.

CONFIG boots games from the network without any of this.

# Controllers and keys

The Studio II has no joysticks. It has two keypads, **A** and **B**, with the keys 1 to 9 and 0, and a **CLEAR** key. One player mostly uses A.

Games steer with **2** (up), **4** (left), **6** (right) and **8** (down), and some with the corners 1, 3, 7 and 9 for the slants. The old games mostly fire with **0** and FujiNet games with **5**. Many start with a menu: a number picks the game.

What is held lights up in tan, whoever holds it, so the screen also shows what a gamepad or a keyboard does.

## The keypads on the screen

- **Keys** can be held together, one for each finger. A thumb can slide from key to key without lifting.
- **A + B** chooses the keypads: both, only A or only B. One alone is larger.
- **STICK** turns a keypad into a stick that goes eight ways, with the 5 and the 0 as large buttons beside it. A thumb laid across both holds both. **KEYS** turns it back. A phone has one stick at a time, and a tablet two.
- **CLEAR** is the console's key.

The app keeps what you choose for each cartridge. **Touch controls** in the menu hides everything but the picture. **Swap sides** in Settings puts keypad A, or the stick, under the right thumb.

## Gamepads

USB and Bluetooth gamepads are picked up as they are connected. The first plays keypad A and the next keypad B; or choose a keypad for each in **Controllers and keys**, which is remembered.

| Gamepad | Old games, CONFIG | FujiNet games |
|---|---|---|
| D-pad, left stick | 2 4 6 8, and 1 3 7 9 | 2 4 6 8, and 1 3 7 9 |
| A | 0 | 5 |
| B | 5 | 0 |
| Start | CLEAR | CLEAR |
| Guide | the menu | the menu |

Switch off **A is 5 in FujiNet games** to have A and B the same everywhere. Buttons that you map yourself stay as you put them. **Left stick steers too** can be switched off, for a stick that drifts. **Back**, on the device or on a pad that has one, opens the menu.

## TV remote

The arrows are keypad A's 2, 4, 6 and 8. **OK** is the 5 in CONFIG and FujiNet games and the 0 in old games. **Rewind** and **Fast forward** are the other of the two, if the remote has them.

For the other keys, press **Play/Pause**, or choose **Keypads** in the menu: both keypads come up beside the picture, the arrows go from key to key and **OK** presses one. **Back** puts them away.

## Keyboard

Keys go by where they are on a US keyboard.

| Keypad | Keys |
|---|---|
| A, 1 2 3 | <kbd>Q</kbd> <kbd>W</kbd> <kbd>E</kbd> |
| A, 4 5 6 | <kbd>A</kbd> <kbd>S</kbd> <kbd>D</kbd> |
| A, 7 8 9 | <kbd>Z</kbd> <kbd>X</kbd> <kbd>C</kbd> |
| A, 0 | <kbd>Left Alt</kbd> |
| A, 2 4 6 8 too | the arrow keys |
| A, 5 too | <kbd>Ctrl</kbd> or <kbd>Enter</kbd> |
| B, 1 to 9 | the number pad, <kbd>7</kbd> <kbd>8</kbd> <kbd>9</kbd> at the top as 1 2 3 |
| B, 0 | the number pad's <kbd>0</kbd> |

<kbd>F3</kbd> is CLEAR and <kbd>Escape</kbd> is Reset to CONFIG.

The app keeps <kbd>F9</kbd> (touch controls), <kbd>F11</kbd> (full screen), <kbd>Ctrl+O</kbd> (open a file), <kbd>Ctrl+R</kbd> (Reset to CONFIG), <kbd>Ctrl+,</kbd> (Settings) and <kbd>Ctrl+Shift+H</kbd> (Help).

## Map

Under **Map**, pick a control and press the key or the gamepad button it should have. A key or a button does one thing: giving it a new job takes it from the old one. The bin takes both off a control, and **Defaults** puts everything back. **Show bindings on the controls** writes them on the screen's keypads.

# Cartridges

The cartridge in the slot is always the FujiNet one: a game is loaded into it, from CONFIG or from a file.

## Open a cartridge

**Cartridges** in the menu, then **Open a file…**, runs the file. The app keeps a copy, listed under **Opened before**; the bin removes it. The cartridge starts again next time; **Eject cartridge** or **Reset to CONFIG** forgets it.

A cartridge is an `.st2` file of up to 48K, or a plain image of up to 1K. What the FujiNet cartridge cannot run is refused with the reason. Programs for the MPT-02, the Visicom and CHIP-8 are for other machines.

## Import a cartridge to SD

**Import cartridge to SD** copies a cartridge into FujiNet's SD folder, so CONFIG can list it and boot it.

# FujiNet

The FujiNet is FujiNet's own firmware, running inside the app, and the cartridge in the slot is its connection to the console.

## CONFIG

CONFIG is FujiNet's program for choosing what to run. Both keypads work it:

| Key | Does |
|---|---|
| 2, 8 | up and down; past the end, the next page |
| 4, 6 | the page before and after |
| 5 | opens a host or a folder, starts a game |
| 0 | back |

The bottom line has the other keys that a screen uses. **Reset to CONFIG** brings CONFIG back from a game.

## Configuration

**Configuration** opens FujiNet's own settings page: hosts, files and the rest. Only this device can reach it. **Restart FujiNet** starts FujiNet again under a running console.

## The console log

**Console log** shows what FujiNet prints, following the end while you are at the bottom. **Copy** puts it on the clipboard.

## An external FujiNet

**External FujiNet** in Settings skips the built-in one and connects to another FujiNet at the address you give, for example `192.168.1.20:11518`. Leave it empty for `127.0.0.1:11518`. That FujiNet must be listening there (its `[BOIP]` port). Use its own page and log.

# Settings

## The BIOS

The console's own BIOS is in the app. It is in the public domain, and the old games need it. Nothing has to be imported.

- **Use the BIOS**, when off, runs a small stand-in instead, which starts CONFIG and FujiNet games but not the old ones.
- **BIOS** takes a BIOS of your own in place of the built-in one: a 2K or 1K image, the four ROMs of the console, or a zip of them such as MAME's `studio2.zip`. The bin brings the built-in one back.

## Picture

- **Border**: the empty part round the picture that the console also sends. Off, what the games draw in fills the screen.
- **TV aspect**: wide pixels, as a television showed them, or square ones, which make a tall and narrow picture.
- **Smooth scaling** blends the pixels when the picture is stretched; off leaves them sharp.
- **Full screen** hides the system's bars.

## Sound

- **Volume** is the console's own, under the device's.
- **Sound behind other apps** keeps it audible while you use something else.

# Troubleshooting

- **FujiNet is not connected**: it is still starting, it is off in Settings, or the external address is wrong. The cartridge tries again by itself.
- **A game shows nothing, or stays still**: press a number, which picks a game or a level. Then try **CLEAR**.
- **"This game needs the BIOS"**: turn on **Use the BIOS** in [Settings](#settings).
- **It steers by itself**: a gamepad's stick drifts. Switch off **Left stick steers too** in [Controllers and keys](#controllers-and-keys).
- **A gamepad does nothing**: it may be on the other keypad, or its buttons may be given other jobs. See [Gamepads](#gamepads).
- **No sound**: check both volumes. The console only beeps. Another app may have the sound: leave this one and come back.
- **It stops in the background**: some devices stop apps to save power. Allow this one to run in the background in the device's battery settings.

# About and licences

FujiNet Go Studio II is free software under the GNU General Public License, version 3 or later. Copyright © 2026 Thomas Cherryhomes.

- **The console** comes from MAME's Studio II, its CDP1802 and its CDP1861 (BSD-3-Clause). The beeper is Elle Ball's, from the Studio II core for MiSTer (GPL-2.0-or-later).
- **The FujiNet firmware** (GPL-3.0-or-later) runs inside the app, and the cartridge's own sources are the firmware's.
- **Oboe** (Apache-2.0) plays the sound. **Mbed TLS** (Apache-2.0 or GPL-2.0-or-later) secures FujiNet's connections.
- **The BIOS** is in the public domain. No game is part of the app.

FujiNet Go Studio II is not made or endorsed by RCA.

[fujinet.online](https://fujinet.online/) · [Report an issue](https://github.com/FujiNetWIFI/fujinet-go-studio2/issues)
