#!/usr/bin/env python3
"""Generate icons for Ravand (رَوَند) Tauri app."""
# Target: src-tauri/icons (Tauri app icons)
import os
from PIL import Image, ImageDraw, ImageFont

OUT_DIR = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "src-tauri", "icons")
OUT_DIR = os.path.normpath(OUT_DIR)
os.makedirs(OUT_DIR, exist_ok=True)

GREEN = (33, 168, 122, 255)
GREEN_DARK = (17, 132, 94, 255)
DARK = (19, 40, 35, 255)

def make_image(size):
    img = Image.new("RGBA", (size, size), (0, 0, 0, 0))
    d = ImageDraw.Draw(img)
    # rounded square
    rad = int(size * 0.24)
    d.rounded_rectangle([0, 0, size - 1, size - 1], radius=rad, fill=GREEN)
    # inner dark bar bottom (like logo)
    d.rounded_rectangle([0, int(size * 0.68), size - 1, size - 1], radius=rad, fill=DARK)
    d.rectangle([0, int(size * 0.60), size - 1, int(size * 0.68)], fill=DARK)
    # white check / clock
    cx = size / 2
    cy = size * 0.42
    r = size * 0.22
    d.ellipse([cx - r, cy - r, cx + r, cy + r], outline=(255, 255, 255, 255), width=max(2, size // 16))
    # hands
    d.line([(cx, cy), (cx, cy - r * 0.65)], fill=(255, 255, 255, 255), width=max(2, size // 14))
    d.line([(cx, cy), (cx + r * 0.5, cy)], fill=(255, 255, 255, 255), width=max(2, size // 14))
    d.ellipse([cx - size * 0.03, cy - size * 0.03, cx + size * 0.03, cy + size * 0.03], fill=(255, 255, 255, 255))
    return img

for sz in (32, 128, 256, 512):
    im = make_image(sz)
    im.save(os.path.join(OUT_DIR, f"{sz}x{sz}.png"))
    print(f"saved {sz}x{sz}.png")

# master 1024
master = make_image(1024)
master.save(os.path.join(OUT_DIR, "icon.png"))
master.save(os.path.join(OUT_DIR, "1024x1024.png"))
print("saved icon.png")

# ICO from 256
ico_sizes = [(256, 256), (128, 128), (64, 64), (48, 48), (32, 32), (16, 16)]
master256 = make_image(256)
master256.save(os.path.join(OUT_DIR, "icon.ico"), sizes=ico_sizes)
print("saved icon.ico")

# icns (macOS) - Tauri needs at least placeholder; generate simple PNG-based ICNS via Pillow fallback
try:
    master.save(os.path.join(OUT_DIR, "icon.icns"), sizes=[(16,16),(32,32),(128,128),(256,256),(512,512)])
    print("saved icon.icns")
except Exception as e:
    # copy png as fallback, tauri only needs it for macOS bundle
    import shutil
    shutil.copy(os.path.join(OUT_DIR, "icon.png"), os.path.join(OUT_DIR, "icon.icns"))
    print(f"icns fallback: {e}")

print(f"icons in {OUT_DIR}")
