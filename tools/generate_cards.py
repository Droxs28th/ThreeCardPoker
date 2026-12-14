"""Generates the playing-card images in src/main/resources/cards/.

Produces 52 faces named <rank><suit>.png (e.g. AS.png, 10D.png, QH.png) and
BACK.png, each 300x500 px. Requires Pillow and the DejaVu fonts.

    python3 tools/generate_cards.py
"""
from pathlib import Path
from PIL import Image, ImageDraw, ImageFont

OUT = Path(__file__).resolve().parent.parent / "src" / "main" / "resources" / "cards"
W, H, S = 300, 500, 2  # final size and supersampling factor
FONT_DIR = Path("/usr/share/fonts/truetype/dejavu")
SERIF_BOLD = str(FONT_DIR / "DejaVuSerif-Bold.ttf")
SANS = str(FONT_DIR / "DejaVuSans.ttf")

SUITS = {"S": "♠", "H": "♥", "D": "♦", "C": "♣"}
RED, BLACK = (196, 30, 45), (25, 25, 30)
RANKS = ["2", "3", "4", "5", "6", "7", "8", "9", "10", "J", "Q", "K", "A"]

# Pip positions as (x, y) fractions of the inner pip area.
L, M, R = 0.0, 0.5, 1.0
PIPS = {
    2: [(M, 0), (M, 1)],
    3: [(M, 0), (M, .5), (M, 1)],
    4: [(L, 0), (R, 0), (L, 1), (R, 1)],
    5: [(L, 0), (R, 0), (M, .5), (L, 1), (R, 1)],
    6: [(L, 0), (R, 0), (L, .5), (R, .5), (L, 1), (R, 1)],
    7: [(L, 0), (R, 0), (M, .25), (L, .5), (R, .5), (L, 1), (R, 1)],
    8: [(L, 0), (R, 0), (M, .25), (L, .5), (R, .5), (M, .75), (L, 1), (R, 1)],
    9: [(L, 0), (R, 0), (L, 1/3), (R, 1/3), (M, .5), (L, 2/3), (R, 2/3), (L, 1), (R, 1)],
    10: [(L, 0), (R, 0), (M, 1/6), (L, 1/3), (R, 1/3), (L, 2/3), (R, 2/3), (M, 5/6), (L, 1), (R, 1)],
}


def font(path, size):
    return ImageFont.truetype(path, size * S)


def blank():
    img = Image.new("RGBA", (W * S, H * S), (0, 0, 0, 0))
    d = ImageDraw.Draw(img)
    d.rounded_rectangle([2 * S, 2 * S, (W - 3) * S, (H - 3) * S], radius=22 * S,
                        fill=(253, 253, 250), outline=(150, 150, 150), width=2 * S)
    return img, d


def centered(d, xy, text, f, fill):
    d.text((xy[0] * S, xy[1] * S), text, font=f, fill=fill, anchor="mm")


def corner_indices(img, rank, suit, color):
    """Draws rank + suit top-left, and the same rotated 180 degrees bottom-right."""
    layer = Image.new("RGBA", img.size, (0, 0, 0, 0))
    d = ImageDraw.Draw(layer)
    centered(d, (34, 42), rank, font(SERIF_BOLD, 40 if rank != "10" else 34), color)
    centered(d, (34, 84), SUITS[suit], font(SANS, 34), color)
    img.alpha_composite(layer)
    img.alpha_composite(layer.rotate(180))


def pip(img, x, y, suit, color, size):
    layer = Image.new("RGBA", img.size, (0, 0, 0, 0))
    centered(ImageDraw.Draw(layer), (x, y), SUITS[suit], font(SANS, size), color)
    if y > H / 2 + 1:  # pips in the lower half point the other way
        cx, cy = x * S, y * S
        box = (int(cx - size * S), int(cy - size * S), int(cx + size * S), int(cy + size * S))
        piece = layer.crop(box).rotate(180)
        layer = Image.new("RGBA", img.size, (0, 0, 0, 0))
        layer.paste(piece, box[:2])
    img.alpha_composite(layer)


def number_card(rank, suit, color):
    img, _ = blank()
    corner_indices(img, rank, suit, color)
    n = int(rank)
    left, right, top, bottom = 95, 205, 120, 380
    for fx, fy in PIPS[n]:
        pip(img, left + fx * (right - left), top + fy * (bottom - top), suit, color, 56)
    return img


def ace_card(suit, color):
    img, _ = blank()
    corner_indices(img, "A", suit, color)
    pip(img, W / 2, H / 2, suit, color, 150)
    return img


def face_card(rank, suit, color):
    img, d = blank()
    corner_indices(img, rank, suit, color)
    tint = (250, 232, 214) if color == RED else (222, 230, 244)
    box = [66 * S, 70 * S, (W - 66) * S, (H - 70) * S]
    d.rounded_rectangle(box, radius=12 * S, fill=tint, outline=color, width=3 * S)
    d.rounded_rectangle([b + (10 * S if i < 2 else -10 * S) for i, b in enumerate(box)],
                        radius=8 * S, outline=color, width=1 * S)
    # Horizontal divider with mirrored halves (court-card symmetry).
    d.line([box[0] + 18 * S, H / 2 * S, box[2] - 18 * S, H / 2 * S], fill=color, width=1 * S)
    half = Image.new("RGBA", img.size, (0, 0, 0, 0))
    hd = ImageDraw.Draw(half)
    centered(hd, (W / 2, H / 2 - 112), SUITS[suit], font(SANS, 30), color)
    centered(hd, (W / 2, H / 2 - 52), rank, font(SERIF_BOLD, 80), color)
    img.alpha_composite(half)
    img.alpha_composite(half.rotate(180))
    return img


def back_card():
    img = Image.new("RGBA", (W * S, H * S), (0, 0, 0, 0))
    d = ImageDraw.Draw(img)
    d.rounded_rectangle([2 * S, 2 * S, (W - 3) * S, (H - 3) * S], radius=22 * S,
                        fill=(253, 253, 250), outline=(150, 150, 150), width=2 * S)
    inner = [16 * S, 16 * S, (W - 16) * S, (H - 16) * S]
    d.rounded_rectangle(inner, radius=14 * S, fill=(128, 22, 36))
    # Diamond lattice
    step = 24
    for i in range(-H, W + H, step):
        d.line([(i * S, 16 * S), ((i + H) * S, (H + 16) * S)], fill=(160, 48, 62), width=2 * S)
        d.line([(i * S, 16 * S), ((i - H) * S, (H + 16) * S)], fill=(160, 48, 62), width=2 * S)
    mask = Image.new("L", img.size, 0)
    ImageDraw.Draw(mask).rounded_rectangle(inner, radius=14 * S, fill=255)
    base, _ = blank()
    base.paste(img, (0, 0), mask)
    d = ImageDraw.Draw(base)
    d.rounded_rectangle([28 * S, 28 * S, (W - 28) * S, (H - 28) * S], radius=10 * S,
                        outline=(240, 214, 140), width=3 * S)
    cx, cy, r = W / 2 * S, H / 2 * S, 58 * S
    d.ellipse([cx - r, cy - r, cx + r, cy + r], fill=(128, 22, 36), outline=(240, 214, 140), width=3 * S)
    centered(d, (W / 2, H / 2 - 4), "3", font(SERIF_BOLD, 64), (240, 214, 140))
    return base


def save(img, name):
    img.resize((W, H), Image.LANCZOS).save(OUT / name, optimize=True)


def main():
    OUT.mkdir(parents=True, exist_ok=True)
    for suit in SUITS:
        color = RED if suit in "HD" else BLACK
        for rank in RANKS:
            if rank == "A":
                img = ace_card(suit, color)
            elif rank in "JQK":
                img = face_card(rank, suit, color)
            else:
                img = number_card(rank, suit, color)
            save(img, f"{rank}{suit}.png")
    save(back_card(), "BACK.png")


if __name__ == "__main__":
    main()
