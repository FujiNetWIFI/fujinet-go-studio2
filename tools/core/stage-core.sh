#!/usr/bin/env bash
#
# Stage the emulator core the app compiles, into
# app/src/main/cpp-generated/studio2/:
#
#   core/                 the machine, the host, the session and the cartridge
#                         device, from fujinet-go-studio2-desktop at
#                         DESKTOP_COMMIT
#   core/studio2/fuji-generated/  the cartridge firmware's own sources and the
#                         baked CONFIG, from the firmware commit that
#                         tools/fujinet/build-fujinet.sh builds
#   generated/            the BIOS table, all four images of it
#
# and then this app's patches (tools/core/patches/).
#
#   STUDIO2_DESKTOP_SRC=/path   take the desktop repo from a local checkout
#                             (still at DESKTOP_COMMIT, through git)
#   STUDIO2_FIRMWARE_SRC=/path  the same for the firmware
#   STUDIO2_NO_PATCHES=/dir     leave the unpatched tree in /dir and stop
#                             (see export-patches.sh)
#
set -euo pipefail

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
REPO_ROOT="$(cd "${SCRIPT_DIR}/../.." && pwd)"
WORK="${SCRIPT_DIR}/work"
OUT="${REPO_ROOT}/app/src/main/cpp-generated/studio2"
PATCHES="${SCRIPT_DIR}/patches"

DESKTOP_URL="https://github.com/FujiNetWIFI/fujinet-go-studio2-desktop.git"
DESKTOP_COMMIT="6f19628"
FIRMWARE_URL="https://github.com/FujiNetWIFI/fujinet-firmware.git"

# The cartridge's protocol, as pico/studio2/emu/apply.sh takes it, and the
# CONFIG client the cartridge serves with nothing staged.
PROTO=(
    pico/common/src/fujimail.c
    pico/common/src/fujibus.c
    pico/common/src/fuji_crc.c
    pico/common/include/fujimail.h
    pico/common/include/fujibus.h
    pico/common/include/fuji_crc.h
    pico/common/include/fuji_mailbox_proto.h
    pico/common/include/fuji_mailbox_check.h
    pico/common/emu/fujitcp.h
    pico/studio2/firmware/src/s2map.c
    pico/studio2/firmware/src/fuji_load.c
    pico/studio2/firmware/src/s2_text.c
    pico/studio2/firmware/src/s2_font.c
    pico/studio2/firmware/include/s2map.h
    pico/studio2/firmware/include/s2_cart.h
    pico/studio2/firmware/include/s2_text.h
    pico/studio2/firmware/include/fuji_load.h
    pico/studio2/firmware/include/fuji_mailbox.h
    pico/studio2/firmware/baked/fujiconfigrom.h
)

fail() { echo "stage-core.sh: $*" >&2; exit 1; }

# provide NAME URL COMMIT LOCAL -> work/NAME.git holds COMMIT. Blobs come when
# they are asked for: the firmware is large and a dozen files of it are wanted.
provide() {
    local name="$1" url="$2" commit="$3" local_src="${4:-}" git_dir="${WORK}/$1.git"
    if [[ ! -d "${git_dir}" ]]; then
        git init -q --bare "${git_dir}"
        git -C "${git_dir}" remote add origin "${url}"
        git -C "${git_dir}" config remote.origin.promisor true
        git -C "${git_dir}" config remote.origin.partialclonefilter blob:none
    fi
    git -C "${git_dir}" cat-file -e "${commit}^{commit}" 2>/dev/null && return
    if [[ -n "${local_src}" ]]; then
        git -C "${git_dir}" fetch -q "${local_src}" "+HEAD:refs/heads/local" "+refs/remotes/origin/*:refs/heads/origin/*"
    elif [[ "${#commit}" -eq 40 ]]; then
        git -C "${git_dir}" fetch -q --depth 1 --filter=blob:none origin "${commit}"
    else
        git -C "${git_dir}" fetch -q --filter=blob:none origin "+refs/heads/main:refs/heads/main"
    fi
    git -C "${git_dir}" cat-file -e "${commit}^{commit}" 2>/dev/null \
        || fail "${name}: commit ${commit} is not in ${local_src:-${url}}"
}

FW_COMMIT="$(sed -n 's/^FUJINET_COMMIT="\([0-9a-f]*\)".*/\1/p' "${REPO_ROOT}/tools/fujinet/build-fujinet.sh")"
[[ "${#FW_COMMIT}" -eq 40 ]] || fail "no FUJINET_COMMIT in tools/fujinet/build-fujinet.sh"

mkdir -p "${WORK}"
provide desktop "${DESKTOP_URL}" "${DESKTOP_COMMIT}" "${STUDIO2_DESKTOP_SRC:-}"
DESKTOP_GIT="${WORK}/desktop.git"
DESKTOP_SHA="$(git -C "${DESKTOP_GIT}" rev-parse "${DESKTOP_COMMIT}^{commit}")"
DESKTOP_VERSION="$(git -C "${DESKTOP_GIT}" show "${DESKTOP_SHA}:CMakeLists.txt" \
    | sed -n "s/^project(.* VERSION \([0-9][0-9.]*\).*/\1/p")"

shopt -s nullglob
patches=("${PATCHES}"/*.patch)
script_hash="$(cat "${BASH_SOURCE[0]}" "${patches[@]}" | sha256sum | cut -c1-16)"
want="desktop_commit=${DESKTOP_SHA}
desktop_version=${DESKTOP_VERSION}
firmware_commit=${FW_COMMIT}
script=${script_hash}"
if [[ -z "${STUDIO2_NO_PATCHES:-}" && -f "${OUT}/.source-info" && "$(cat "${OUT}/.source-info")" == "${want}" ]]; then
    exit 0
fi
provide firmware "${FIRMWARE_URL}" "${FW_COMMIT}" "${STUDIO2_FIRMWARE_SRC:-}"

TMP="${WORK}/tree"
rm -rf "${TMP}"
mkdir -p "${TMP}/generated" "${WORK}/proto"
git -C "${DESKTOP_GIT}" archive "${DESKTOP_SHA}" core tools/roms | tar -x -C "${TMP}"

mkdir -p "${TMP}/core/studio2/fuji-generated"
git -C "${WORK}/firmware.git" archive "${FW_COMMIT}" "${PROTO[@]}" | tar -x -C "${WORK}/proto"
for f in "${PROTO[@]}"; do cp "${WORK}/proto/${f}" "${TMP}/core/studio2/fuji-generated/"; done
rm -rf "${WORK}/proto"

python3 -I "${TMP}/tools/roms/embed-roms.py" "${TMP}/generated/roms_embedded.c" "${TMP}/tools/roms"
cp -r "${TMP}/tools/roms" "${TMP}/generated/bios"      # for the release check
rm -rf "${TMP}/tools" "${TMP}/core/tests" "${TMP}/core/debugger"/*.c "${TMP}/core/src/audio_sdl.c" "${TMP}/core/src/debug.c" \
    "${TMP}/core/src"/help*

if [[ -n "${STUDIO2_NO_PATCHES:-}" ]]; then
    mkdir -p "${STUDIO2_NO_PATCHES}"
    rsync -a --delete --exclude=.git "${TMP}/" "${STUDIO2_NO_PATCHES}/"
    exit 0
fi
for p in "${patches[@]}"; do
    patch -s -p1 --fuzz=0 --no-backup-if-mismatch -d "${TMP}" < "${p}" || fail "$(basename "${p}") does not apply"
done

printf "%s\n" "${want}" > "${TMP}/.source-info"
# rsync keeps the times of unchanged files, so a re-stage rebuilds only what moved.
mkdir -p "${OUT}"
rsync -a --checksum --no-times --delete "${TMP}/" "${OUT}/"
rm -rf "${TMP}"
echo "core staged: desktop ${DESKTOP_VERSION} (${DESKTOP_SHA:0:9}), firmware ${FW_COMMIT:0:9}"
