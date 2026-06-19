#!/usr/bin/env python3
"""Generate ResiMemo Play Store assets from the approved reference icon."""

from __future__ import annotations

import shutil
from pathlib import Path

from PIL import Image

ROOT = Path(__file__).resolve().parents[1]
RES = ROOT.parent / "app" / "src" / "main" / "res"
SOURCE_DIR = ROOT / "source"
OUT = ROOT

REFERENCE_ICON = SOURCE_DIR / "resimemo_icon_reference.png"
FEATURE_SRC = SOURCE_DIR / "feature_graphic_reference.png"

# Fallback paths (Cursor workspace assets)
FALLBACK_ICON = Path(
    r"C:\Users\yasuh\.cursor\projects\d-AndroidStudioProjects-SnapSwiftV2\assets"
    r"\c__Users_yasuh_AppData_Roaming_Cursor_User_workspaceStorage_empty-window_images"
    r"_ChatGPT_Image_2026_6_17__13_37_26__1_-0f423c4b-e8ba-4ace-9c42-0eaa07cad8f2.png"
)
FALLBACK_FEATURE = Path(
    r"C:\Users\yasuh\.cursor\projects\d-AndroidStudioProjects-SnapSwiftV2\assets"
    r"\c__Users_yasuh_AppData_Roaming_Cursor_User_workspaceStorage_empty-window_images"
    r"_ChatGPT_Image_2026_6_17__13_37_26__2_-5a896b82-e54c-49d3-ab2d-d558eaedb1e7.png"
)

BG_FALLBACK = (0xF7, 0xF5, 0xF0)


def resolve_reference() -> Path:
    SOURCE_DIR.mkdir(parents=True, exist_ok=True)
    if not REFERENCE_ICON.exists():
        src = FALLBACK_ICON if FALLBACK_ICON.exists() else None
        if src is None:
            raise FileNotFoundError("Reference icon not found")
        shutil.copy2(src, REFERENCE_ICON)
    return REFERENCE_ICON


def flatten_rgb(image: Image.Image, bg: tuple[int, int, int]) -> Image.Image:
    if image.mode == "RGBA":
        base = Image.new("RGB", image.size, bg)
        base.paste(image, mask=image.split()[3])
        return base
    return image.convert("RGB")


def sample_background(image: Image.Image) -> tuple[int, int, int]:
    px = image.getpixel((24, 24))
    if isinstance(px, int):
        return (px, px, px)
    return px[:3]


def export_play_icon(reference: Image.Image, bg: tuple[int, int, int]) -> None:
    icon = flatten_rgb(reference, bg).resize((512, 512), Image.Resampling.LANCZOS)
    out = OUT / "icon_512.png"
    icon.save(out, format="PNG", optimize=True)
    print(f"Wrote {out}")


def export_adaptive_foreground(reference: Image.Image, bg: tuple[int, int, int]) -> None:
    """Adaptive foreground: 432x432 px (108dp @ xxxhdpi), artwork centered."""
    size = 432
    canvas = Image.new("RGB", (size, size), bg)
    src = flatten_rgb(reference, bg)
    # Scale to ~82% so mask clipping is safe on circle/squircle launchers
    inner = int(size * 0.82)
    scaled = src.resize((inner, inner), Image.Resampling.LANCZOS)
    offset = (size - inner) // 2
    canvas.paste(scaled, (offset, offset))
    nodpi = RES / "drawable-nodpi"
    nodpi.mkdir(parents=True, exist_ok=True)
    out = nodpi / "ic_launcher_foreground.png"
    canvas.save(out, format="PNG", optimize=True)
    print(f"Wrote {out}")


def export_feature_graphic(bg: tuple[int, int, int]) -> None:
    if FEATURE_SRC.exists():
        src_path = FEATURE_SRC
    elif FALLBACK_FEATURE.exists():
        shutil.copy2(FALLBACK_FEATURE, FEATURE_SRC)
        src_path = FEATURE_SRC
    else:
        print("Feature graphic reference not found, skipped")
        return
    img = flatten_rgb(Image.open(src_path), bg)
    if img.size != (1024, 500):
        img = img.resize((1024, 500), Image.Resampling.LANCZOS)
    out = OUT / "feature_graphic_1024x500.png"
    img.save(out, format="PNG", optimize=True)
    print(f"Wrote {out}")


def write_background_color(bg: tuple[int, int, int]) -> None:
    hex_color = "#{:02X}{:02X}{:02X}".format(*bg)
    colors_path = RES / "values" / "colors.xml"
    text = colors_path.read_text(encoding="utf-8")
    import re

    new_text, n = re.subn(
        r'<color name="ic_launcher_background">#[0-9A-Fa-f]{6}</color>',
        f'<color name="ic_launcher_background">{hex_color}</color>',
        text,
        count=1,
    )
    if n:
        colors_path.write_text(new_text, encoding="utf-8")
        print(f"Updated ic_launcher_background -> {hex_color}")


def main() -> None:
    ref_path = resolve_reference()
    reference = Image.open(ref_path)
    bg = sample_background(reference)
    export_play_icon(reference, bg)
    export_adaptive_foreground(reference, bg)
    export_feature_graphic(bg)
    write_background_color(bg)


if __name__ == "__main__":
    main()
