#!/usr/bin/env bash
# Build the signed release: the APK for GitHub and the bundle for Google Play.
set -euo pipefail
cd "$(dirname "$0")/.."
roms="${STUDIO2_ROMS:?set STUDIO2_ROMS to a directory with Studio II cartridges, to look for in the packages}"
[[ -f keystore.properties ]] || { echo "keystore.properties missing (see docs/play-checklist.md)" >&2; exit 1; }
tools/build.sh :app:testDebugUnitTest :app:assembleRelease :app:bundleRelease
apk=app/build/outputs/apk/release/app-release.apk
aab=app/build/outputs/bundle/release/app-release.aab
bios=(app/src/main/cpp-generated/studio2/generated/bios/*.ic*)     # public domain, and built in
for f in "$apk" "$aab"; do
    [[ -f "$f" ]] || { echo "not built: $f" >&2; exit 1; }
    if unzip -Z1 "$f" | grep -iE '\.(rom|st2|ic1[1-4])$|keystore'; then
        echo "should not ship in $f" >&2; exit 1
    fi
    python3 tools/no_embedded_roms.py "$f" "$roms" "${bios[@]}"
done
keytool -printcert -jarfile "$aab" | head -5
echo "GitHub: $apk"
echo "Play:   $aab"
