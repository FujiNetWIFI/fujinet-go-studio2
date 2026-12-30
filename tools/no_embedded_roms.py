#!/usr/bin/env python3
"""Assert that an APK or a bundle carries no cartridge.

It takes a distinctive slice out of each ROM image in a directory (or a .zip in
it) and looks for it in every file of the package, unpacked. FujiNet's CONFIG is
the only Studio II program that is meant to be there, and the console's BIOS, which
is in the public domain: what a cartridge shares with it is not looked for.

usage: no_embedded_roms.py <apk or aab> <rom-dir> <bios image>...
"""

import sys
import zipfile
from pathlib import Path

PROBE = 64


def probe_bytes(data, bios):
    """A slice distinctive enough that finding it means something.

    Reject any chunk dominated by a single byte value and require real
    variety, so a run of 0x00 or 0xFF padding -- which occurs in almost any
    binary of a reasonable size -- can never be mistaken for a match. Scan the
    whole file rather than a few fixed offsets.
    """
    max_run = PROBE // 2      # no single byte value may cover half the slice
    min_distinct = 12

    for start in range(0, max(1, len(data) - PROBE), PROBE):
        chunk = data[start:start + PROBE]
        if len(chunk) != PROBE:
            continue
        if max(chunk.count(b) for b in set(chunk)) > max_run:
            continue
        if len(set(chunk)) < min_distinct:
            continue
        if any(chunk in b for b in bios):
            continue
        return chunk
    return None


def main():
    if len(sys.argv) < 4:
        sys.exit(__doc__)
    with zipfile.ZipFile(sys.argv[1]) as z:
        files = {n: z.read(n) for n in z.namelist()}
    romdir = Path(sys.argv[2])
    bios = [Path(b).read_bytes() for b in sys.argv[3:]]
    if not any(b in f for b in bios for f in files.values()):
        sys.exit("the BIOS is not in the package")

    checked = 0
    leaked = []
    unprobeable = []

    images = []
    for f in sorted(romdir.rglob("*")) if romdir.is_dir() else []:
        if not f.is_file():
            continue
        if f.suffix.lower() == ".zip":
            try:
                with zipfile.ZipFile(f) as z:
                    for name in z.namelist():
                        images.append((f.name + ":" + name, z.read(name)))
            except zipfile.BadZipFile:
                pass
        elif f.suffix.lower() in (".rom", ".bin", ".st2"):
            images.append((f.name, f.read_bytes()))

    for name, data in images:
        if len(data) < 128:
            continue
        chunk = probe_bytes(data, bios)
        if chunk is None:
            # Nothing distinctive enough to search for -- report it rather
            # than quietly treating it as checked.
            unprobeable.append(name)
            continue
        checked += 1
        leaked += [f"{name} in {n}" for n, data in files.items() if chunk in data]

    for name in leaked:
        print(f"FAIL: {name}")
    if unprobeable:
        print("not checked (no distinctive slice): " + ", ".join(sorted(unprobeable)))
    print(f"no_embedded_roms: {checked} ROM images looked for in {len(files)} files, {len(leaked)} found")
    return 1 if leaked or checked == 0 else 0


if __name__ == "__main__":
    sys.exit(main())
