#!/usr/bin/env python3
"""Генератор текстур для мода Heartstrings.

Создаёт:
  * 5 скинов девушек 64x64  -> assets/heartstrings/textures/girl/<key>.png
  * текстуры предметов 16x16 -> assets/heartstrings/textures/item/<name>.png
  * иконку мода 64x64       -> assets/heartstrings/icon.png

Запуск:  python3 tools/gen_textures.py   (нужен Pillow: pip install pillow)
"""

from __future__ import annotations

import os

from PIL import Image, ImageDraw

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
GIRL_DIR = os.path.join(ROOT, "src/main/resources/assets/heartstrings/textures/girl")
ITEM_DIR = os.path.join(ROOT, "src/main/resources/assets/heartstrings/textures/item")
ICON_PATH = os.path.join(ROOT, "src/main/resources/assets/heartstrings/icon.png")

# ---------------------------------------------------------------------------
# Скины девушек
# ---------------------------------------------------------------------------

# palette: skin, hair, top, bottom, shoe, eye, fringe(лоб), sides(боковые пряди)
GIRLS = {
    "alisa": dict(
        skin=(247, 208, 186), hair=(196, 170, 132), top=(86, 148, 148),
        bottom=(62, 72, 112), shoe=(110, 80, 60), eye=(120, 90, 50),
        fringe=2, sides=4, accent=(235, 225, 205),
    ),
    "miya": dict(
        skin=(228, 184, 152), hair=(70, 52, 38), top=(196, 84, 62),
        bottom=(72, 72, 78), shoe=(52, 42, 42), eye=(70, 145, 90),
        fringe=1, sides=6, accent=(240, 200, 90),
    ),
    "kira": dict(
        skin=(246, 222, 212), hair=(124, 92, 176), top=(84, 62, 118),
        bottom=(62, 46, 94), shoe=(42, 42, 48), eye=(146, 106, 206),
        fringe=3, sides=6, accent=(170, 140, 220),
    ),
    "nika": dict(
        skin=(236, 196, 166), hair=(176, 98, 58), top=(232, 152, 172),
        bottom=(246, 240, 230), shoe=(146, 74, 52), eye=(116, 74, 44),
        fringe=2, sides=3, accent=(255, 255, 255),
    ),
    "luna": dict(
        skin=(232, 216, 226), hair=(226, 226, 238), top=(52, 58, 106),
        bottom=(36, 36, 48), shoe=(42, 46, 86), eye=(124, 184, 232),
        fringe=2, sides=7, accent=(150, 160, 210),
    ),
}


def make_girl_skin(key: str, p: dict) -> Image.Image:
    """Скин 64x64 по ваничной раскладке UV (слой PLAYER_SLIM).

    Раскладка граней куба при texOffs(u, v) и размерах (w, h, d):
      top    = (u+d, v, w, d)      bottom = (u+d+w, v, w, d)
      right  = (u, v+d, d, h)      front  = (u+d, v+d, w, h)
      left   = (u+d+w, v+d, d, h)  back   = (u+d+w+d, v+d, w, h)
    Лицо головы = (8, 8, 8, 8) — подтверждено vanilla PlayerFaceRenderer
    (SKIN_HEAD_U/V = 8/8). Геометрия граней — из PlayerModel.createMesh
    (slim: руки 3px, texOffs правой (40,16), левой (32,48); ноги (0,16)
    и (16,48)).
    """
    img = Image.new("RGBA", (64, 64), (0, 0, 0, 0))
    d = ImageDraw.Draw(img)

    skin, hair, top, bottom, shoe, eye = p["skin"], p["hair"], p["top"], p["bottom"], p["shoe"], p["eye"]
    accent, fringe, sides = p["accent"], p["fringe"], p["sides"]

    def rect(x, y, w, h, c):
        d.rectangle([x, y, x + w - 1, y + h - 1], fill=c)

    def shade(c, f):
        return tuple(max(0, min(255, int(round(v * f)))) for v in c)

    # ---------- Голова: texOffs(0,0), 8x8x8 ----------
    rect(8, 0, 8, 8, hair)                          # макушка
    rect(16, 0, 8, 8, skin)                         # низ головы (шея)
    rect(0, 8, 8, 8, shade(hair, 0.92))             # право
    rect(8, 8, 8, 8, skin)                          # ЛИЦО (8,8)!
    rect(16, 8, 8, 8, shade(hair, 0.92))            # лево
    rect(24, 8, 8, 8, shade(hair, 0.85))            # затылок

    # чёлка и боковые пряди поверх лица
    rect(8, 8, 8, fringe, hair)
    rect(8, 8, 1, sides, hair)
    rect(15, 8, 1, sides, hair)

    # глаза (белок + радужка), румянец, рот — строки 12..14
    for ex in (10, 13):
        rect(ex, 12, 2, 2, (245, 245, 245))
        rect(ex + 1, 12, 1, 2, eye)
    rect(9, 14, 1, 1, (244, 168, 170))
    rect(14, 14, 1, 1, (244, 168, 170))
    rect(11, 14, 2, 1, (206, 120, 120))

    # ---------- Шляпа (объём волос): texOffs(32,0) ----------
    rect(40, 0, 8, 8, hair)                         # макушка
    rect(48, 0, 8, 8, shade(hair, 0.8))             # низ (у шеи)
    rect(32, 8, 8, 8, shade(hair, 0.95))            # право
    rect(40, 8, 8, max(1, fringe), hair)            # чёлка спереди
    rect(40, 8, 1, sides, hair)                     # прядь-рамка
    rect(47, 8, 1, sides, hair)
    rect(48, 8, 8, 8, shade(hair, 0.95))            # лево
    rect(56, 8, 8, 8, shade(hair, 0.9))             # затылок

    # ---------- Торс: texOffs(16,16), 8x12x4 ----------
    rect(20, 16, 8, 4, top)                         # плечи (верх)
    rect(28, 16, 8, 4, shade(top, 0.75))            # низ торса
    rect(16, 20, 4, 12, shade(top, 0.92))           # право
    rect(20, 20, 8, 12, top)                        # грудь (front)
    rect(28, 20, 4, 12, shade(top, 0.92))           # лево
    rect(32, 20, 8, 12, shade(top, 0.85))           # спинка

    rect(20, 20, 8, 1, accent)                      # воротник
    if key == "alisa":        # кляксы от краски
        rect(23, 23, 1, 1, (220, 90, 120))
        rect(25, 26, 1, 1, (240, 200, 80))
        rect(22, 28, 1, 1, (90, 140, 220))
    elif key == "miya":       # пояс
        rect(20, 28, 8, 2, (50, 34, 30))
    elif key == "kira":       # звезда на груди
        rect(23, 23, 2, 2, accent)
        rect(24, 22, 1, 4, accent)
        rect(22, 24, 5, 1, accent)
    elif key == "nika":       # фартук
        rect(22, 24, 4, 7, (250, 246, 240))
        rect(22, 24, 4, 1, (230, 220, 210))
    elif key == "luna":       # серебряные полосы
        rect(20, 23, 8, 1, accent)
        rect(20, 26, 8, 1, accent)
    # пряди волос падают на спину
    rect(32, 20, 8, min(6, max(2, sides - 1)), hair)

    # ---------- Руки slim: texOffs (40,16) и (32,48), 3x12x4 ----------
    def arm(u, v):
        rect(u + 4, v, 3, 4, shade(top, 0.95))          # верх плеча
        rect(u + 7, v, 3, 4, skin)                      # кончики пальцев (низ)
        rect(u, v + 4, 4, 12, shade(top, 0.92))         # право
        rect(u + 4, v + 4, 3, 12, top)                  # перед (рукав)
        rect(u + 7, v + 4, 4, 12, shade(top, 0.92))     # лево
        rect(u + 11, v + 4, 3, 12, shade(top, 0.85))    # назад
        # кисти: нижние 4 строки всех боковых граней
        rect(u, v + 12, 4, 4, skin)
        rect(u + 4, v + 12, 3, 4, skin)
        rect(u + 7, v + 12, 4, 4, skin)
        rect(u + 11, v + 12, 3, 4, skin)

    arm(40, 16)   # правая
    arm(32, 48)   # левая

    # ---------- Ноги: texOffs (0,16) и (16,48), 4x12x4 ----------
    def leg(u, v):
        rect(u + 4, v, 4, 4, shade(bottom, 0.95))        # бедро (верх)
        rect(u + 8, v, 4, 4, shoe)                      # подошва (низ)
        rect(u, v + 4, 4, 12, shade(bottom, 0.92))       # право
        rect(u + 4, v + 4, 4, 12, bottom)               # перед
        rect(u + 8, v + 4, 4, 12, shade(bottom, 0.92))   # лево
        rect(u + 12, v + 4, 4, 12, shade(bottom, 0.85))  # назад
        # ботинки: нижние 3 строки боковых граней
        rect(u, v + 13, 4, 3, shoe)
        rect(u + 4, v + 13, 4, 3, shoe)
        rect(u + 8, v + 13, 4, 3, shoe)
        rect(u + 12, v + 13, 4, 3, shoe)

    leg(0, 16)    # правая
    leg(16, 48)   # левая

    return img


# ---------------------------------------------------------------------------
# Предметы 16x16
# ---------------------------------------------------------------------------

def _new_item() -> tuple[Image.Image, ImageDraw.ImageDraw]:
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    return img, ImageDraw.Draw(img)


def item_bouquet() -> Image.Image:
    img, d = _new_item()
    # три соцветия
    def bloom(cx, cy, r, c):
        d.ellipse([cx - r, cy - r, cx + r, cy + r], fill=c)
        d.point((cx, cy), fill=(255, 255, 255, 255) if len(c) == 3 else c)

    bloom(4, 4, 2, (214, 48, 60))
    bloom(11, 3, 2, (240, 200, 70))
    bloom(8, 6, 2, (236, 130, 180))
    # стебли
    for x0, x1 in ((4, 8), (11, 8), (8, 8)):
        steps = 6
        for i in range(steps):
            t = i / (steps - 1)
            x = int(round(x0 + (x1 - x0) * t))
            y = 6 + i
            d.point((x, y), fill=(66, 140, 70, 255))
            d.point((x + 1, y), fill=(66, 140, 70, 255))
    # листья
    d.point((5, 10), fill=(90, 170, 90, 255))
    d.point((10, 10), fill=(90, 170, 90, 255))
    d.point((4, 11), fill=(90, 170, 90, 255))
    d.point((11, 11), fill=(90, 170, 90, 255))
    # обёртка
    d.rectangle([6, 12, 9, 15], fill=(238, 224, 200))
    d.rectangle([6, 13, 9, 13], fill=(210, 190, 160))
    d.point((7, 14), fill=(210, 190, 160, 255))
    d.point((8, 14), fill=(210, 190, 160, 255))
    return img


def item_chocolate() -> Image.Image:
    img, d = _new_item()
    d.rectangle([2, 1, 13, 14], fill=(92, 58, 38))          # плитка
    d.rectangle([3, 2, 12, 13], fill=(124, 82, 54))         # лицевая сторона
    # сегменты
    for x in (5, 8, 11):
        d.line([(x, 2), (x, 13)], fill=(92, 58, 38))
    d.line([(3, 7), (12, 7)], fill=(92, 58, 38))
    # обёртка снизу
    d.rectangle([2, 12, 13, 15], fill=(196, 62, 74))
    d.rectangle([2, 13, 13, 13], fill=(226, 96, 108))
    # блик
    d.point((4, 3), fill=(170, 130, 100, 255))
    d.point((4, 4), fill=(170, 130, 100, 255))
    return img


def item_ring() -> Image.Image:
    img, d = _new_item()
    gold = (246, 206, 86)
    gold_dark = (196, 154, 48)
    cx, cy = 7.5, 9.0
    for y in range(16):
        for x in range(16):
            dist = ((x - cx) ** 2 + (y - cy) ** 2) ** 0.5
            if 3.4 <= dist <= 5.6:
                c = gold if (x + y) % 3 else gold_dark
                d.point((x, y), fill=c + (255,))
    # кристалл сверху
    diamond = [(7, 2), (8, 2), (6, 3), (9, 3), (7, 4), (8, 4), (7, 5), (8, 5)]
    for x, y in diamond:
        d.point((x, y), fill=(170, 236, 250, 255))
    d.point((7, 3), fill=(240, 255, 255, 255))
    d.point((8, 4), fill=(110, 200, 230, 255))
    return img


def item_medallion() -> Image.Image:
    img, d = _new_item()
    gold = (240, 200, 90)
    gold_dark = (190, 148, 50)
    # лента
    for i in range(5):
        d.point((4 + i, i), fill=(176, 44, 66, 255))
        d.point((11 - i, i), fill=(176, 44, 66, 255))
        d.point((5 + i, i), fill=(206, 74, 96, 255))
        d.point((10 - i, i), fill=(206, 74, 96, 255))
    # медальон
    cx, cy = 7.5, 10.0
    for y in range(16):
        for x in range(16):
            dist = ((x - cx) ** 2 + (y - cy) ** 2) ** 0.5
            if dist <= 5.4:
                if dist >= 4.0:
                    c = gold if (x + y) % 3 else gold_dark
                else:
                    c = (74, 46, 110)
                d.point((x, y), fill=c + (255,))
    # серединка — сердечко
    for x, y in ((6, 9), (7, 9), (9, 9), (10, 9), (7, 10), (8, 10), (9, 10), (8, 11)):
        d.point((x, y), fill=(240, 110, 150, 255))
    d.point((7, 9), fill=(255, 170, 200, 255))
    return img


def item_spawn_egg() -> Image.Image:
    img, d = _new_item()
    base = (246, 240, 234)
    spot = (240, 120, 164)
    # форма яйца (эллипс)
    for y in range(16):
        for x in range(16):
            nx = (x - 7.5) / 5.6
            ny = (y - 7.5) / 6.8
            if nx * nx + ny * ny <= 1.0:
                d.point((x, y), fill=base + (255,))
    # пятна
    for x, y in ((5, 5), (6, 5), (5, 6), (10, 8), (11, 8), (10, 9), (7, 11), (8, 11), (6, 9)):
        d.point((x, y), fill=spot + (255,))
    # тень снизу
    for x in range(5, 11):
        d.point((x, 13), fill=(214, 204, 196, 255))
    return img


# ---------------------------------------------------------------------------
# Иконка мода 64x64
# ---------------------------------------------------------------------------

def make_icon() -> Image.Image:
    img = Image.new("RGBA", (64, 64), (0, 0, 0, 0))
    d = ImageDraw.Draw(img)

    def heart(draw, cx, cy, scale, color):
        # сердце из пикселей: два круга + треугольник
        r = scale
        draw.ellipse([cx - 2 * r, cy - 2 * r, cx, cy], fill=color)
        draw.ellipse([cx, cy - 2 * r, cx + 2 * r, cy], fill=color)
        draw.polygon([(cx - 2 * r + 1, cy - r // 2), (cx + 2 * r - 1, cy - r // 2), (cx, cy + 2 * r)], fill=color)

    heart(d, 32, 30, 13, (255, 105, 165))
    heart(d, 32, 30, 9, (255, 140, 185))
    # блик
    d.ellipse([18, 16, 26, 24], fill=(255, 210, 230, 255))
    # колечко внизу
    for y in range(48, 62):
        for x in range(24, 40):
            dist = ((x - 31.5) ** 2 + (y - 54.5) ** 2) ** 0.5
            if 4.0 <= dist <= 6.2:
                d.point((x, y), fill=(246, 206, 86, 255))
    d.point((31, 46), fill=(170, 236, 250, 255))
    d.point((32, 46), fill=(170, 236, 250, 255))
    return img


# ---------------------------------------------------------------------------

def main() -> None:
    os.makedirs(GIRL_DIR, exist_ok=True)
    os.makedirs(ITEM_DIR, exist_ok=True)
    os.makedirs(os.path.dirname(ICON_PATH), exist_ok=True)

    # Скины, присланные пользователем: генератор их не перезаписывает.
    custom = {"miya", "kira", "nika", "luna"}

    for key, palette in GIRLS.items():
        if key in custom:
            print("girl : пропущен (пользовательский скин):", key)
            continue
        path = os.path.join(GIRL_DIR, f"{key}.png")
        make_girl_skin(key, palette).save(path)
        print("girl :", path)

    items = {
        "bouquet": item_bouquet,
        "chocolate": item_chocolate,
        "ring": item_ring,
        "medallion": item_medallion,
        "girl_spawn_egg": item_spawn_egg,
    }
    for name, fn in items.items():
        path = os.path.join(ITEM_DIR, f"{name}.png")
        fn().save(path)
        print("item :", path)

    make_icon().save(ICON_PATH)
    print("icon :", ICON_PATH)


if __name__ == "__main__":
    main()
