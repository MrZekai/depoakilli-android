#!/usr/bin/env python3
"""16 KB page-size gate: python3 check_16kb.py <apk>

Google Play refuses updates whose 64-bit native libraries do not work on
devices with 16 KB memory pages. Checked for arm64-v8a and x86_64:
every LOAD segment is aligned to 16 KB or more, and a library stored
uncompressed starts at a 16 KB boundary inside the APK.
"""
import struct
import sys
import zipfile

PAGE = 16 * 1024
ABIS = ("lib/arm64-v8a/", "lib/x86_64/")


def load_alignments(data: bytes) -> list[int]:
    if data[:4] != b"\x7fELF" or data[4] != 2:
        raise ValueError("not a 64-bit ELF file")
    offset, = struct.unpack_from("<Q", data, 32)
    size, count = struct.unpack_from("<HH", data, 54)
    aligns = []
    for i in range(count):
        base = offset + i * size
        kind, = struct.unpack_from("<I", data, base)
        if kind == 1:
            aligns.append(struct.unpack_from("<Q", data, base + 48)[0])
    return aligns


def main(path: str) -> int:
    failures, checked = [], 0
    with zipfile.ZipFile(path) as apk, open(path, "rb") as raw:
        for info in apk.infolist():
            if not info.filename.startswith(ABIS) or not info.filename.endswith(".so"):
                continue
            checked += 1
            worst = min(load_alignments(apk.read(info)), default=0)
            line = f"{info.filename}: LOAD align {worst}"
            if worst < PAGE:
                failures.append(line)
            if info.compress_type == zipfile.ZIP_STORED:
                raw.seek(info.header_offset + 26)
                name_len, extra_len = struct.unpack("<HH", raw.read(4))
                start = info.header_offset + 30 + name_len + extra_len
                if start % PAGE:
                    failures.append(f"{info.filename}: starts at {start}, not on a 16 KB boundary")
            print(line)
    if failures:
        print("16 KB CHECK FAILED:", *failures, sep="\n  ")
        return 1
    print(f"16 KB check: PASS ({checked} native libraries)")
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1]))
