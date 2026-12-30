#!/usr/bin/env bash
# Writes the patches from an edited git copy of the staged tree (one commit
# "base", the edits uncommitted): export-patches.sh /path/to/tree
set -euo pipefail
out="$(cd "$(dirname "$0")" && pwd)/patches"
cd "$1"
one() { local f="$1"; shift; git diff --no-color --src-prefix=a/ --dst-prefix=b/ -- "$@" | sed "/^index /d" > "${out}/${f}"; }
one 0001-host-audio-and-pacing.patch core/studio2/host.h core/studio2/host.c
one 0002-mailbox-latency.patch core/studio2/fujinet_cart.h core/studio2/fujinet_cart.c core/studio2/fujitcp_host.h core/studio2/fujitcp_host.c
one 0003-session-additions.patch core/include/studio2session.h core/src/session.c core/src/input.c core/src/gamepad_sdl.c
one 0004-fujinet-runtime.patch core/src/fujinet_runtime.c
find "${out}" -size 0 -delete
