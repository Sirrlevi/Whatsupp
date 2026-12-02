#!/usr/bin/env python3
"""Writes tiny placeholder media for example_chat.json into ./media (needs Pillow; ffmpeg optional for the audio/video).

    python3 -I tools/example/make_example_media.py tools/example/media
"""
import os
import shutil
import subprocess
import sys

from PIL import Image, ImageDraw


def main(out):
    os.makedirs(out, exist_ok=True)
    img = Image.new("RGB", (480, 360), (70, 130, 180))
    ImageDraw.Draw(img).ellipse((160, 90, 320, 250), fill=(250, 220, 120))
    img.save(os.path.join(out, "place.jpg"), quality=80)
    st = Image.new("RGBA", (256, 256), (0, 0, 0, 0))
    ImageDraw.Draw(st).ellipse((16, 16, 240, 240), fill=(255, 200, 60, 255))
    st.save(os.path.join(out, "sticker1.webp"), "WEBP")
    frames = []
    for i in range(6):
        f = Image.new("RGB", (160, 160), (30, 30, 30))
        ImageDraw.Draw(f).ellipse((20 + i * 12, 60, 60 + i * 12, 100), fill=(240, 240, 240))
        frames.append(f)
    frames[0].save(os.path.join(out, "wave.gif"), save_all=True, append_images=frames[1:], duration=120, loop=0)
    with open(os.path.join(out, "plan.pdf"), "wb") as fh:
        fh.write(b"%PDF-1.1\n1 0 obj<</Type/Catalog/Pages 2 0 R>>endobj\n2 0 obj<</Type/Pages/Kids[3 0 R]/Count 1>>endobj\n"
                 b"3 0 obj<</Type/Page/Parent 2 0 R/MediaBox[0 0 200 200]>>endobj\ntrailer<</Root 1 0 R>>\n%%EOF\n")
    ff = shutil.which("ffmpeg")
    if ff:
        subprocess.run([ff, "-y", "-v", "error", "-f", "lavfi", "-i", "sine=frequency=440:duration=7", "-c:a", "libopus",
                        os.path.join(out, "note1.opus")], check=True)
        subprocess.run([ff, "-y", "-v", "error", "-f", "lavfi", "-i", "color=c=blue:s=160x120:d=2", "-pix_fmt", "yuv420p",
                        os.path.join(out, "clip.mp4")], check=True)
    else:
        print("ffmpeg not found: note1.opus and clip.mp4 were not written", file=sys.stderr)


if __name__ == "__main__":
    main(sys.argv[1] if len(sys.argv) > 1 else "media")
