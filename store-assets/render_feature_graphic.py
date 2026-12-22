"""Renders the Play icon and the feature graphic from the launcher artwork."""
from pathlib import Path

from PIL import Image, ImageDraw, ImageFont

ROOT = Path(__file__).resolve().parent.parent
OUT = Path(__file__).resolve().parent
LIME, INK = "#2BE878", "#04210F"
art = Image.open(ROOT / "app/src/main/res/drawable-xxxhdpi/ic_launcher_legacy_art.png").convert("RGB")

# Play rounds the corners itself, so the disc may fill more of the square.
art.crop((46, 46, 390, 390)).resize((512, 512), Image.Resampling.LANCZOS).save(OUT / "icon-512.png")


def font(size: int, weight: int) -> ImageFont.FreeTypeFont:
    face = ImageFont.truetype(str(ROOT / "app/src/main/res/font/archivo_variable.ttf"), size)
    face.set_variation_by_axes([weight, 100] if len(face.get_variation_axes()) == 2 else [weight])
    return face


canvas = Image.new("RGB", (1024, 500), LIME)
canvas.paste(art.crop((60, 60, 376, 376)).resize((408, 408), Image.Resampling.LANCZOS), (580, 46))
draw = ImageDraw.Draw(canvas)
draw.text((56, 112), "Clean photos.", font=font(68, 900), fill=INK)
draw.text((56, 186), "Keep the", font=font(68, 900), fill=INK)
draw.text((56, 260), "best one.", font=font(68, 900), fill=INK)
draw.text((58, 372), "AI phone cleaner, on your phone", font=font(30, 700), fill=INK)
canvas.save(OUT / "feature-graphic-1024x500.png")
