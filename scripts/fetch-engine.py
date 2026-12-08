#!/usr/bin/env python3
"""Downloads the Outpace engine binaries (unmodified, from the official release) into the project.

The version comes from engine/VERSION. Every archive is checked against the release's SHA256SUMS before
anything is extracted. Run it before building:

    python3 scripts/fetch-engine.py            # everything
    python3 scripts/fetch-engine.py windows    # only the Windows desktop binary
    python3 scripts/fetch-engine.py macos      # only the macOS desktop binaries
    python3 scripts/fetch-engine.py android    # only the Android libraries

Source code of the engine: https://github.com/outpace-stream/outpace-engine (AGPL-3.0).
"""
import hashlib
import io
import os
import shutil
import sys
import tarfile
import urllib.request
import zipfile

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
REPO = "outpace-stream/outpace-engine"
DESKTOP = os.path.join(ROOT, "composeApp", "src", "desktopMain", "resources")
JNI = os.path.join(ROOT, "composeApp", "src", "androidMain", "jniLibs")

# group, release target triple, archive extension, binary inside the archive, destination
TARGETS = [
    ("macos", "aarch64-apple-darwin", "tar.gz", "outpace", os.path.join(DESKTOP, "macos-arm64", "outpace")),
    ("macos", "x86_64-apple-darwin", "tar.gz", "outpace", os.path.join(DESKTOP, "macos-x64", "outpace")),
    ("windows", "x86_64-pc-windows-msvc", "zip", "outpace.exe", os.path.join(DESKTOP, "windows-x64", "outpace.exe")),
    ("android", "aarch64-linux-android", "tar.gz", "outpace", os.path.join(JNI, "arm64-v8a", "liboutpace.so")),
    ("android", "armv7-linux-androideabi", "tar.gz", "outpace", os.path.join(JNI, "armeabi-v7a", "liboutpace.so")),
    ("android", "x86_64-linux-android", "tar.gz", "outpace", os.path.join(JNI, "x86_64", "liboutpace.so")),
]


def get(url: str) -> bytes:
    req = urllib.request.Request(url, headers={"User-Agent": "zigurat-player-build"})
    with urllib.request.urlopen(req, timeout=120) as r:
        return r.read()


def main() -> int:
    groups = set(sys.argv[1:]) or {"macos", "windows", "android"}
    with open(os.path.join(ROOT, "engine", "VERSION")) as f:
        version = f.read().strip()
    base = f"https://github.com/{REPO}/releases/download/v{version}"
    sums = None  # fetched only when something actually has to be downloaded (works offline otherwise)

    for group, triple, ext, inner, dest in TARGETS:
        if group not in groups:
            continue
        stamp = dest + ".version"
        if os.path.exists(dest) and os.path.exists(stamp) and open(stamp).read().strip() == version:
            print(f"ok   {os.path.relpath(dest, ROOT)} (engine {version})")
            continue
        name = f"outpace-{version}-{triple}.{ext}"
        if sums is None:
            sums = {}
            for line in get(f"{base}/SHA256SUMS").decode().splitlines():
                parts = line.split()
                if len(parts) == 2:
                    sums[parts[1].lstrip("*")] = parts[0]
        expected = sums.get(name)
        if expected is None:
            # Some archives (Android) are not in SHA256SUMS but come with their own <name>.sha256 file
            try:
                expected = get(f"{base}/{name}.sha256").decode().split()[0]
            except Exception:
                print(f"ERROR: no checksum published for {name}", file=sys.stderr)
                return 1
        data = get(f"{base}/{name}")
        digest = hashlib.sha256(data).hexdigest()
        if digest != expected:
            print(f"ERROR: checksum mismatch for {name}\n  expected {expected}\n  got      {digest}", file=sys.stderr)
            return 1
        if ext == "zip":
            with zipfile.ZipFile(io.BytesIO(data)) as z:
                member = next(n for n in z.namelist() if n.replace("\\", "/").endswith("/" + inner) or n == inner)
                content = z.read(member)
        else:
            with tarfile.open(fileobj=io.BytesIO(data), mode="r:gz") as t:
                member = next(m for m in t.getmembers() if m.isfile() and m.name.endswith("/" + inner))
                content = t.extractfile(member).read()
        os.makedirs(os.path.dirname(dest), exist_ok=True)
        with open(dest, "wb") as out:
            out.write(content)
        os.chmod(dest, 0o755)
        with open(stamp, "w") as s:
            s.write(version + "\n")
        print(f"got  {os.path.relpath(dest, ROOT)} <- {name} (sha256 verified)")
    return 0


if __name__ == "__main__":
    sys.exit(main())
