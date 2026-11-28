"""Render the launcher mark as a raster, for the README and the website.

The launcher icon is a vector drawable and GitHub needs a raster. Screenshotting
the phone would bake the launcher's own wallpaper and shadow into the corners,
so this redraws the same geometry from the same numbers the drawables use.

THE NUMBERS ARE DUPLICATED, not parsed. They come from
app/src/main/res/drawable/ic_launcher_foreground.xml (disc and mic geometry)
and app/src/main/res/values-night/colors.xml (the colours). If either changes,
change them here too and re-run; the check is that the output matches the icon
on the phone's launcher in dark mode.

The mark is a disc with half a studio microphone on its left: a half ellipse
cut into eight slats and a spine, measured on the adaptive icon's 108dp canvas.
A launcher shows the central 72dp of it, so this crops to that before masking.
The corners are made TRANSPARENT with a squircle mask, because the README is
read on a white page or a near-black one and an opaque square shows its own
edge against both.

Two outputs, one drawing: docs/icon.png at 112px for the README and the site,
and the store icon at 512px. They use the dark look, the icon's default on most
phones; the launcher switches to the light look by itself in light mode.

Run from anywhere:  python3 tools/render_icon.py
"""
import math
import pathlib
from PIL import Image, ImageDraw

# Supersample, then downscale: the slat edges are curved and a 112px draw of
# them is visibly stepped.
S = 8
VIEWPORT = 108
SAFE = 72          # what a launcher actually shows of the 108dp canvas
OUT_SIZE = 112     # what the README asks for
STORE_SIZE = 512   # what the store listing asks for

LOOKS = {
    "dark": dict(background="#0A0C0B", disc="#0F3F28", mic="#3FDC8A"),
    "light": dict(background="#FFFFFF", disc="#22B96D", mic="#FFFFFF"),
}

# Disc, and the half ellipse of the mic head, in viewport units.
DISC_CX, DISC_CY, DISC_R = 54.0, 54.0, 31.0
MIC_CX, MIC_CY, MIC_RX, MIC_RY = 50.0, 54.0, 25.0, 28.0
SPINE_X = 56.5     # right edge of the half head
SLATS, GAP = 8, 2.4


def _left_edge(y: float) -> float:
    inside = max(0.0, 1 - ((y - MIC_CY) / MIC_RY) ** 2)
    return MIC_CX - MIC_RX * math.sqrt(inside)


def _bands():
    """(y0, y1) of each slat. The first and last run to the clipped top and
    bottom of the head; the gaps between slats are GAP wide."""
    top = MIC_CY - MIC_RY * math.sqrt(1 - ((SPINE_X - MIC_CX) / MIC_RX) ** 2)
    bottom = 2 * MIC_CY - top
    pitch = (bottom - top) / SLATS
    for i in range(SLATS):
        y0 = top + i * pitch + (GAP / 2 if i else 0)
        y1 = top + (i + 1) * pitch - (GAP / 2 if i < SLATS - 1 else 0)
        yield y0, y1, top, bottom


def squircle(size: int, n: float = 4.0) -> Image.Image:
    """A superellipse mask, roughly the shape Android masks an icon to."""
    mask = Image.new("L", (size, size), 0)
    pixels = mask.load()
    half = size / 2
    for y in range(size):
        v = abs((y + 0.5 - half) / half)
        for x in range(size):
            u = abs((x + 0.5 - half) / half)
            if u ** n + v ** n <= 1.0:
                pixels[x, y] = 255
    return mask


def render(size: int = OUT_SIZE, look: str = "dark", mask: bool = True) -> Image.Image:
    colours = LOOKS[look]
    canvas = Image.new("RGBA", (VIEWPORT * S, VIEWPORT * S), colours["background"])
    draw = ImageDraw.Draw(canvas)
    draw.ellipse(
        ((DISC_CX - DISC_R) * S, (DISC_CY - DISC_R) * S,
         (DISC_CX + DISC_R) * S, (DISC_CY + DISC_R) * S),
        fill=colours["disc"],
    )

    for y0, y1, top, bottom in _bands():
        points = [(SPINE_X - 2.6, y0), (_left_edge(y0), y0)]
        steps = 24
        for k in range(1, steps):
            y = y0 + (y1 - y0) * k / steps
            points.append((_left_edge(y), y))
        points += [(_left_edge(y1), y1), (SPINE_X - 2.6, y1)]
        draw.polygon([(x * S, y * S) for x, y in points], fill=colours["mic"])

    _, _, top, bottom = next(_bands())
    draw.rounded_rectangle(
        ((SPINE_X - 2.6) * S, top * S, SPINE_X * S, bottom * S),
        radius=1.3 * S,
        fill=colours["mic"],
    )

    inset = (VIEWPORT - SAFE) // 2
    canvas = canvas.crop(
        (inset * S, inset * S, (inset + SAFE) * S, (inset + SAFE) * S)
    ).resize((size, size), Image.LANCZOS)

    if mask:
        canvas.putalpha(squircle(size))
    return canvas


if __name__ == "__main__":
    root = pathlib.Path(__file__).resolve().parent.parent
    for out, size in (
        (root / "docs" / "icon.png", OUT_SIZE),
        (root / "fastlane" / "metadata" / "android" / "en-US" / "images" / "icon.png", STORE_SIZE),
    ):
        out.parent.mkdir(parents=True, exist_ok=True)
        render(size).save(out)
        print(f"wrote {out.relative_to(root)} ({size}px, {out.stat().st_size} bytes)")
