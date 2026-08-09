from __future__ import annotations

import math
from pathlib import Path

from PIL import Image, ImageDraw, ImageFilter

ROOT = Path(__file__).resolve().parents[1]
ASSETS = ROOT / "assets"
ASSETS.mkdir(parents=True, exist_ok=True)
SIZE = 256


def hex_rgb(value: str) -> tuple[int, int, int]:
    value = value.lstrip("#")
    return (
        int(value[0:2], 16),
        int(value[2:4], 16),
        int(value[4:6], 16),
    )


def dashed_line(draw: ImageDraw.ImageDraw, start, end, fill, width=1, dash=5, gap=4):
    x1, y1 = start
    x2, y2 = end
    length = math.hypot(x2 - x1, y2 - y1)
    if length == 0:
        return
    ux, uy = (x2 - x1) / length, (y2 - y1) / length
    position = 0.0
    while position < length:
        end_position = min(position + dash, length)
        draw.line(
            [(x1 + ux * position, y1 + uy * position),
             (x1 + ux * end_position, y1 + uy * end_position)],
            fill=fill,
            width=width,
        )
        position += dash + gap


def glow_dot(base: Image.Image, center, radius, color, blur=7):
    layer = Image.new("RGBA", base.size, 0)
    draw = ImageDraw.Draw(layer)
    x, y = center
    draw.ellipse((x - radius, y - radius, x + radius, y + radius), fill=(*color, 130))
    layer = layer.filter(ImageFilter.GaussianBlur(blur))
    base.alpha_composite(layer)


def draw_wheat(draw, x, y):
    gold = (219, 175, 61)
    green = (71, 151, 87)
    for offset in (0, 4, 8):
        draw.line((x + offset, y + 9, x + offset - 2, y), fill=green, width=2)
        draw.rectangle((x + offset - 3, y - 2, x + offset - 1, y + 1), fill=gold)
        draw.rectangle((x + offset - 4, y + 2, x + offset - 2, y + 4), fill=gold)


def draw_mine(draw, x, y):
    dark = (35, 33, 47)
    wood = (132, 78, 45)
    draw.polygon([(x, y + 17), (x + 13, y), (x + 26, y + 17)], fill=dark, outline=(98, 208, 197))
    draw.line((x + 3, y + 17, x + 23, y + 17), fill=wood, width=3)
    draw.line((x + 6, y + 4, x + 6, y + 17), fill=wood, width=3)
    draw.line((x + 20, y + 4, x + 20, y + 17), fill=wood, width=3)
    draw.rectangle((x + 13, y + 11, x + 17, y + 15), fill=(202, 166, 72))


def draw_stall(draw, x, y):
    draw.rectangle((x, y + 9, x + 28, y + 22), fill=(99, 63, 49), outline=(241, 177, 69))
    draw.polygon([(x - 3, y + 10), (x + 14, y), (x + 31, y + 10)], fill=(201, 79, 75), outline=(255, 190, 74))
    draw.rectangle((x + 10, y + 14, x + 15, y + 19), fill=(87, 210, 182))
    draw.rectangle((x + 19, y + 14, x + 23, y + 19), fill=(70, 178, 105))


def draw_tower(draw, x, y):
    draw.rectangle((x + 6, y + 6, x + 20, y + 27), fill=(73, 83, 101), outline=(74, 216, 202))
    draw.polygon([(x + 2, y + 7), (x + 13, y - 1), (x + 24, y + 7)], fill=(224, 145, 64), outline=(255, 201, 83))
    draw.rectangle((x + 10, y + 12, x + 16, y + 18), fill=(35, 51, 75))


def draw_law_book(draw, x, y):
    draw.rectangle((x, y, x + 20, y + 15), fill=(71, 128, 184), outline=(239, 203, 91))
    draw.line((x + 10, y + 1, x + 10, y + 14), fill=(38, 70, 103), width=1)
    draw.line((x + 3, y + 5, x + 8, y + 5), fill=(238, 223, 163), width=1)
    draw.line((x + 12, y + 5, x + 17, y + 5), fill=(238, 223, 163), width=1)


def draw_agent(draw, cx, cy, shirt, accent, role_index):
    shirt_rgb = hex_rgb(shirt)
    accent_rgb = hex_rgb(accent)
    # Network node and small halo.
    draw.ellipse((cx - 18, cy - 18, cx + 18, cy + 18), fill=(19, 39, 49), outline=accent_rgb, width=2)
    # Role glyph above the head, each one is intentionally abstract and readable at icon scale.
    gx, gy = cx - 5, cy - 19
    if role_index == 0:  # wheat
        draw.line((gx + 3, gy + 9, gx + 5, gy), fill=(95, 184, 99), width=1)
        draw.rectangle((gx, gy + 1, gx + 3, gy + 3), fill=(239, 191, 68))
        draw.rectangle((gx + 5, gy + 3, gx + 8, gy + 5), fill=(239, 191, 68))
    elif role_index == 1:  # pickaxe
        draw.line((gx + 1, gy + 2, gx + 8, gy + 9), fill=(231, 175, 75), width=2)
        draw.line((gx, gy + 2, gx + 9, gy + 2), fill=(91, 194, 201), width=2)
    elif role_index == 2:  # shield
        draw.polygon([(gx + 1, gy), (gx + 9, gy), (gx + 8, gy + 7), (gx + 5, gy + 10), (gx + 2, gy + 7)], fill=(218, 101, 91), outline=(250, 207, 104))
    elif role_index == 3:  # emerald
        draw.polygon([(gx + 4, gy), (gx + 9, gy + 4), (gx + 4, gy + 9), (gx, gy + 4)], fill=(70, 213, 160), outline=(185, 255, 190))
    elif role_index == 4:  # torch
        draw.rectangle((gx + 4, gy + 3, gx + 6, gy + 9), fill=(180, 109, 59))
        draw.rectangle((gx + 3, gy, gx + 7, gy + 4), fill=(255, 201, 75))
    elif role_index == 5:  # faith star
        draw.polygon([(gx + 4, gy), (gx + 6, gy + 3), (gx + 9, gy + 4), (gx + 6, gy + 6), (gx + 4, gy + 10), (gx + 2, gy + 6), (gx, gy + 4), (gx + 2, gy + 3)], fill=(207, 141, 233))
    elif role_index == 6:  # compass
        draw.ellipse((gx, gy, gx + 9, gy + 9), outline=(94, 216, 201), width=1)
        draw.polygon([(gx + 5, gy + 1), (gx + 7, gy + 7), (gx + 2, gy + 5)], fill=(241, 184, 73))
    else:  # law mark
        draw.rectangle((gx + 1, gy + 1, gx + 8, gy + 8), fill=(92, 142, 210), outline=(245, 204, 100))
        draw.line((gx + 3, gy + 3, gx + 6, gy + 3), fill=(239, 227, 168), width=1)
        draw.line((gx + 3, gy + 5, gx + 7, gy + 5), fill=(239, 227, 168), width=1)
    # Blocky villager silhouette.
    draw.rectangle((cx - 8, cy - 10, cx + 8, cy + 5), fill=shirt_rgb, outline=(11, 21, 29))
    draw.rectangle((cx - 11, cy - 4, cx - 8, cy + 3), fill=shirt_rgb)
    draw.rectangle((cx + 8, cy - 4, cx + 11, cy + 3), fill=shirt_rgb)
    draw.rectangle((cx - 7, cy - 17, cx + 7, cy - 5), fill=(207, 145, 96), outline=(11, 21, 29))
    draw.rectangle((cx - 8, cy - 19, cx + 8, cy - 15), fill=accent_rgb)
    draw.rectangle((cx - 6, cy - 14, cx - 4, cy - 12), fill=(21, 33, 42))
    draw.rectangle((cx + 4, cy - 14, cx + 6, cy - 12), fill=(21, 33, 42))
    draw.rectangle((cx - 6, cy + 5, cx - 2, cy + 11), fill=(49, 56, 70))
    draw.rectangle((cx + 2, cy + 5, cx + 6, cy + 11), fill=(49, 56, 70))


def build_icon():
    image = Image.new("RGBA", (SIZE, SIZE), 0)
    pixels = image.load()
    assert pixels is not None
    for y in range(SIZE):
        for x in range(SIZE):
            radial = max(0.0, 1.0 - math.hypot(x - 128, y - 118) / 190.0)
            r = int(8 + 10 * radial)
            g = int(19 + 36 * radial)
            b = int(29 + 34 * radial)
            pixels[x, y] = (r, g, b, 255)

    image = image.convert("RGBA")
    glow_dot(image, (128, 119), 52, (44, 205, 189), 16)
    glow_dot(image, (128, 119), 27, (239, 176, 67), 9)
    draw = ImageDraw.Draw(image)

    # Framed pixel-art background.
    draw.rounded_rectangle((5, 5, 250, 250), radius=17, fill=(8, 16, 24, 120), outline=(57, 174, 164), width=2)
    for grid in range(20, 241, 20):
        draw.line((grid, 16, grid, 240), fill=(31, 68, 74, 90), width=1)
        draw.line((16, grid, 240, grid), fill=(31, 68, 74, 90), width=1)

    # Eight social links behind the agents.
    centers = [(128, 31), (196, 59), (222, 128), (196, 198), (128, 226), (59, 198), (34, 128), (59, 59)]
    for point in centers:
        dashed_line(draw, (128, 119), point, (67, 201, 191), width=1, dash=4, gap=3)
    draw.ellipse((86, 77, 170, 161), outline=(68, 209, 193), width=1)
    draw.ellipse((95, 86, 161, 152), outline=(232, 178, 72), width=1)

    # World details representing the different social roles.
    draw_wheat(draw, 28, 43)
    draw_mine(draw, 203, 35)
    draw_stall(draw, 202, 91)
    draw_tower(draw, 209, 161)
    draw_law_book(draw, 28, 204)
    draw.rectangle((32, 164, 49, 181), fill=(35, 43, 60), outline=(79, 191, 187))
    draw.line((35, 177, 47, 168), fill=(242, 184, 72), width=2)
    draw.line((35, 168, 47, 177), fill=(242, 184, 72), width=2)
    draw_wheat(draw, 202, 214)

    # Central community hall.
    draw.rectangle((94, 100, 162, 162), fill=(46, 47, 61), outline=(18, 29, 38), width=2)
    draw.rectangle((101, 112, 155, 159), fill=(137, 87, 56), outline=(237, 180, 73), width=2)
    draw.polygon([(86, 104), (128, 70), (170, 104)], fill=(174, 72, 64), outline=(255, 192, 79))
    draw.polygon([(91, 102), (128, 77), (165, 102)], fill=(205, 91, 73))
    draw.rectangle((118, 75, 138, 101), fill=(62, 76, 95), outline=(234, 178, 72), width=1)
    draw.rectangle((123, 80, 133, 90), fill=(67, 210, 198))
    draw.rectangle((111, 125, 124, 139), fill=(50, 148, 151), outline=(234, 180, 73))
    draw.rectangle((132, 125, 145, 139), fill=(50, 148, 151), outline=(234, 180, 73))
    draw.rectangle((122, 143, 134, 162), fill=(54, 42, 45), outline=(242, 176, 70))
    draw.rectangle((126, 151, 130, 155), fill=(236, 193, 84))
    draw.rectangle((101, 105, 155, 109), fill=(234, 176, 69))
    draw.rectangle((105, 158, 151, 164), fill=(42, 64, 67))

    # Agents with distinct color accents.
    palette = [
        ("#d89d4d", "#79c95e"), ("#5aa7d9", "#78d9cf"), ("#d96c5d", "#eab45a"),
        ("#c68ddd", "#72d6b1"), ("#70bf6d", "#e5b056"), ("#d28a62", "#c89ae8"),
        ("#56c7bd", "#e4bc60"), ("#dd6ea7", "#72b7e1"),
    ]
    for index, (center, colors) in enumerate(zip(centers, palette)):
        draw_agent(draw, center[0], center[1], colors[0], colors[1], index)

    # Tiny cyan and gold particles reinforce the AI/social-network motif.
    for x, y, color in [(23, 83, (86, 214, 195)), (238, 75, (232, 177, 69)), (229, 229, (86, 214, 195)), (78, 225, (232, 177, 69)), (79, 27, (86, 214, 195)), (177, 27, (232, 177, 69))]:
        draw.rectangle((x, y, x + 2, y + 2), fill=color)

    final = image.resize((1024, 1024), Image.Resampling.NEAREST)
    final.save(ASSETS / "projectsid-icon.png", format="PNG", optimize=True)


if __name__ == "__main__":
    build_icon()
    print(ASSETS / "projectsid-icon.png")
