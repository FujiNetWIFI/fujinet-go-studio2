# Google Play checklist

`tools/release-play.sh` builds the signed bundle. It needs `keystore.properties`
in the repo root (`storeFile`, `storePassword`, `keyAlias=fujinet-go-studio2`,
`keyPassword`), which is never committed.

## Once

1. Create the app: "FujiNet Go Studio II", Game, Free.
2. Upload the bundle to **Internal testing** first and accept Play App Signing.
3. GitHub Pages: deploy from `main`, `/docs`. Privacy policy URL:
   https://fujinetwifi.github.io/fujinet-go-studio2/

## Store listing

- Text from `zapstore.yaml`, with a link to the source and "No
  games are included."
- Screenshots: phone, 7" and 10" tablet, Android TV, showing CONFIG or homebrew
  only. The TV banner is `app/src/main/res/drawable-xhdpi/banner.png`.
- 512x512 icon and 1024x500 feature graphic from `tools/icons/`.

## Declarations

- **Data safety**: nothing collected, nothing shared.
- **App access**: nothing is locked. The app opens in FujiNet's CONFIG; nothing has to be
  imported and no account is needed.
- **Ads**: none. **Audience**: 13+. **Rating**: emulator, no user content.
- **Foreground service, special use**: "Keeps the emulated RCA Studio II and its
  FujiNet network connection running while another screen, such as the FujiNet
  web page, is in front." Attach a recording: start a game, press Home, show the
  notification, come back to the game.
- **Android TV**: opt in under Advanced settings, Form factors.

## Each release

- [ ] `versionCode` and `versionName` raised, CHANGELOG written.
- [ ] Unit tests, and device tests on a phone.
- [ ] A live game by touch and on a gamepad, an old game with sound, and CONFIG to a network boot.
- [ ] First run on a clean install, and on a TV.
- [ ] `tools/release-play.sh` passes.
