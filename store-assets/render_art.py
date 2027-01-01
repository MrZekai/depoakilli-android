"""Draws the app's own robot icon set (no outside artwork). Needs rsvg-convert and Pillow."""
import subprocess, tempfile
from pathlib import Path
from PIL import Image, ImageDraw, ImageFont

OUT = Path(__file__).resolve().parent
ROOT = OUT.parent
RES = ROOT / "app/src/main/res"
COBALT, TURQ, MINT, NAVY, SOFT = "#2855E7", "#00C9B1", "#72EAD5", "#102345", "#B9CBF9"
GRAD = f'<defs><linearGradient id="g" x1="0" y1="0" x2="1" y2="1"><stop offset="0.1" stop-color="{COBALT}"/><stop offset="1" stop-color="{TURQ}"/></linearGradient></defs>'


def arm(d): return f'<path d="{d}" fill="none" stroke="{TURQ}" stroke-width="13" stroke-linecap="round"/>'


def body(brush=MINT, bristle="#FFFFFF", case="#FFFFFF"):
    b = "".join(f'<path d="M{x} 178L{100 + (x - 100) * 1.09:.1f} 200" stroke="{bristle}" stroke-width="12" stroke-linecap="round"/>' for x in range(51, 150, 14))
    t = "".join(f'<rect x="{x}" y="{y}" width="15" height="15" rx="4" fill="{c}"/>' for x, y, c in [(84, 108, COBALT), (102, 108, SOFT), (84, 126, SOFT), (102, 126, TURQ)])
    return (b + f'<rect x="38" y="164" width="124" height="22" rx="10" fill="{brush}"/><rect x="88" y="152" width="24" height="18" fill="{brush}"/>'
            f'<rect x="50" y="18" width="100" height="140" rx="30" fill="{case}"/><rect x="56" y="24" width="88" height="128" rx="25" fill="#FFFFFF"/>'
            f'<rect x="90" y="31" width="20" height="5" rx="2.5" fill="{SOFT}"/><rect x="64" y="42" width="72" height="56" rx="20" fill="{NAVY}"/>'
            f'<circle cx="85" cy="66" r="8" fill="{MINT}"/><circle cx="115" cy="66" r="8" fill="{MINT}"/><path d="M92 84q8 6 16 0" fill="none" stroke="{MINT}" stroke-width="4" stroke-linecap="round"/>{t}')


# One colour: the face and the tiles are holes.
def mono():
    b = "".join(f'<path d="M{x} 180L{100 + (x - 100) * 1.09:.1f} 200" stroke="#fff" stroke-width="12" stroke-linecap="round"/>' for x in range(51, 150, 14))
    return ('<mask id="m"><rect width="220" height="220" fill="#fff"/><rect x="64" y="42" width="72" height="56" rx="20" fill="#000"/>'
            '<circle cx="85" cy="68" r="9" fill="#fff"/><circle cx="115" cy="68" r="9" fill="#fff"/>'
            '<path d="M36 161.5h128" stroke="#000" stroke-width="5"/></mask>'
            f'<g mask="url(#m)"><rect x="50" y="18" width="100" height="140" rx="30" fill="#fff"/></g><rect x="38" y="165" width="124" height="20" rx="10" fill="#fff"/>{b}')


def render(svg, size, to, height=None):
    with tempfile.NamedTemporaryFile("w", suffix=".svg") as f:
        f.write(svg); f.flush()
        subprocess.run(["rsvg-convert", "-w", str(size), "-h", str(height or size), f.name, "-o", str(to)], check=True)


def icon(inner, ground="", radius=0):
    bg = f'<rect width="108" height="108" rx="{radius}" fill="{ground}"/>' if ground else ""
    return f'<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 108 108">{GRAD}{bg}<g transform="{inner[0]}">{inner[1]}</g></svg>'


# The launcher shows the middle 66 of 108; the robot stays inside it.
SAFE = "rotate(-7 54 54) translate(24.5 22.3) scale(0.295)"
WIDE = "rotate(-7 54 54) translate(4 -0.5) scale(0.5)"
if __name__ == "__main__":
    big = RES / "drawable-xxxhdpi"
    render(icon((SAFE, body())), 432, big / "ic_launcher_foreground_art.png")
    render(icon((SAFE, mono())), 432, big / "ic_launcher_monochrome_art.png")
    render(icon((WIDE, body()), "url(#g)", 24), 432, big / "ic_launcher_legacy_art.png")
    render(icon((WIDE, body()), "url(#g)"), 512, OUT / "icon-512.png")
    for d, px in (("mdpi", 24), ("hdpi", 36), ("xhdpi", 48), ("xxhdpi", 72), ("xxxhdpi", 96)):
        render(f'<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 8 200 200"><g>{mono()}</g></svg>', px, RES / f"drawable-{d}" / "ic_stat_watch.png")
    wave = arm("M50 104L26 126") + arm("M150 104L176 76")
    render(f'<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 1024 500">{GRAD}<rect width="1024" height="500" fill="url(#g)"/><g transform="translate(590 32) scale(2.02)">{wave.replace(TURQ, MINT)}{body(case=NAVY)}</g></svg>', 1024, OUT / "feature-graphic-1024x500.png", 500)
    img = Image.open(OUT / "feature-graphic-1024x500.png").convert("RGB")
    draw = ImageDraw.Draw(img)

    def font(size, weight):
        face = ImageFont.truetype(str(RES / "font/archivo_variable.ttf"), size)
        face.set_variation_by_axes([weight, 100] if len(face.get_variation_axes()) == 2 else [weight])
        return face
    for y, line in ((120, "Finds it."), (202, "Says why."), (284, "Asks you.")):
        draw.text((64, y), line, font=font(76, 850), fill="#FFFFFF")
    img.save(OUT / "feature-graphic-1024x500.png")
    img = Image.open(OUT / "icon-512.png").convert("RGB"); img.save(OUT / "icon-512.png")
