#!/usr/bin/env python3
"""Prepare the WhatsApp Emoji 2.26.8.72 image set for the Whatsupp Compose renderer.

The upstream PNGs are not committed to this repository. CI downloads the pinned
upstream tag, converts the 160px PNGs to smaller WebP files, and builds a Unicode
metadata index from the matching Unicode Emoji 17.0 data file.
"""
from __future__ import annotations

import argparse
import json
import re
import sys
from pathlib import Path

from PIL import Image

ASSET_RE = re.compile(r"^emoji_u([0-9a-f_]+)\.png$", re.IGNORECASE)
TEST_RE = re.compile(
    r"^([0-9A-F ]+)\s*;\s*fully-qualified\s*#\s*(\S+)\s+E[0-9.]+\s+(.+?)\s*$"
)


def decode_sequence(hex_sequence: str) -> str:
    return "".join(chr(int(part, 16)) for part in hex_sequence.split("_"))


def read_emoji_test(path: Path) -> dict[str, dict[str, str]]:
    metadata: dict[str, dict[str, str]] = {}
    group = "Other"
    subgroup = "Other"
    for line in path.read_text(encoding="utf-8").splitlines():
        if line.startswith("# group: "):
            group = line.removeprefix("# group: ").strip()
            continue
        if line.startswith("# subgroup: "):
            subgroup = line.removeprefix("# subgroup: ").strip()
            continue
        match = TEST_RE.match(line.strip())
        if not match:
            continue
        sequence = "".join(chr(int(part, 16)) for part in match.group(1).split())
        metadata[sequence] = {
            "group": group,
            "subgroup": subgroup,
            "name": match.group(3).strip(),
        }
    return metadata


def main() -> int:
    parser = argparse.ArgumentParser()
    parser.add_argument("--source", required=True, type=Path)
    parser.add_argument("--emoji-test", required=True, type=Path)
    parser.add_argument("--dest", required=True, type=Path)
    args = parser.parse_args()

    if not args.source.is_dir():
        raise SystemExit(f"Emoji PNG source directory not found: {args.source}")
    if not args.emoji_test.is_file():
        raise SystemExit(f"Unicode emoji-test file not found: {args.emoji_test}")

    metadata = read_emoji_test(args.emoji_test)
    args.dest.mkdir(parents=True, exist_ok=True)
    entries: list[dict[str, str]] = []
    seen_sequences: set[str] = set()

    pngs = sorted(args.source.glob("emoji_u*.png"))
    if len(pngs) < 3500:
        raise SystemExit(f"Expected the full WhatsApp emoji set; found only {len(pngs)} PNGs")

    for source in pngs:
        match = ASSET_RE.match(source.name)
        if not match:
            continue

        hex_sequence = match.group(1).lower()
        sequence = decode_sequence(hex_sequence)
        target_name = f"emoji_u{hex_sequence}.webp"
        target = args.dest / target_name

        with Image.open(source) as original:
            image = original.convert("RGBA")
            image.thumbnail((128, 128), Image.Resampling.LANCZOS)
            image.save(target, "WEBP", quality=90, method=4, exact=True)

        details = metadata.get(sequence, {})
        entries.append({
            "unicode": sequence,
            "asset": target_name,
            "group": details.get("group", "Other"),
            "subgroup": details.get("subgroup", "Other"),
            "name": details.get("name", sequence),
        })
        seen_sequences.add(sequence)

    if len(entries) < 3500:
        raise SystemExit(f"Emoji conversion incomplete: only {len(entries)} assets were produced")

    index = {
        "source": "dmlls/whatsapp-emoji-linux",
        "sourceVersion": "2.26.8.72-1",
        "unicodeVersion": "17.0",
        "count": len(entries),
        "emojis": entries,
    }
    (args.dest / "emoji_index.json").write_text(
        json.dumps(index, ensure_ascii=False, separators=(",", ":")),
        encoding="utf-8",
    )
    (args.dest / "ATTRIBUTION.txt").write_text(
        "Whatsupp includes emoji artwork sourced from dmlls/whatsapp-emoji-linux "
        "tag 2.26.8.72-1.\n"
        "The upstream project states that the emoji images belong to WhatsApp "
        "and are provided for non-commercial, educational purposes only.\n"
        "WhatsApp is a trademark of WhatsApp LLC. Whatsupp is an independent "
        "local conversation editor and is not affiliated with or endorsed by WhatsApp.\n"
        "Do not use this bundled artwork for commercial distribution without "
        "separate permission from the rights holder.\n",
        encoding="utf-8",
    )
    print(f"Prepared {len(entries)} WhatsApp emoji assets in {args.dest}")
    return 0


if __name__ == "__main__":
    sys.exit(main())
