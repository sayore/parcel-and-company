#!/usr/bin/env python3
"""Generates all textures, models, blockstates, recipes, loot tables, catalogs, and lang files for Parcel & Company."""
import json
import os
import struct
import zlib

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
RES = os.path.join(ROOT, "src", "main", "resources")


def ensure_dir(path):
    os.makedirs(os.path.dirname(path), exist_ok=True)


def write_json(rel_path, data):
    full = os.path.join(RES, rel_path)
    ensure_dir(full)
    with open(full, "w", encoding="utf-8") as f:
        json.dump(data, f, indent=2, ensure_ascii=False)


def write_png(rel_path, width, height, pixels):
    """pixels: list of (r, g, b, a) length width*height, row-major top-to-bottom."""
    full = os.path.join(RES, rel_path)
    ensure_dir(full)
    raw = bytearray()
    for y in range(height):
        raw.append(0)
        for x in range(width):
            r, g, b, a = pixels[y * width + x]
            raw.extend((r & 255, g & 255, b & 255, a & 255))

    def chunk(tag, data):
        return struct.pack(">I", len(data)) + tag + data + struct.pack(">I", zlib.crc32(tag + data) & 0xFFFFFFFF)

    ihdr = struct.pack(">IIBBBBB", width, height, 8, 6, 0, 0, 0)
    png = b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", ihdr) + chunk(b"IDAT", zlib.compress(bytes(raw), 9)) + chunk(b"IEND", b"")
    with open(full, "wb") as f:
        f.write(png)


def make_grid(w, h, color):
    return [color] * (w * h)


def fill_rect(px, w, x0, y0, x1, y1, color):
    for y in range(max(0, y0), min(len(px) // w, y1)):
        for x in range(max(0, x0), min(w, x1)):
            px[y * w + x] = color


def generate_parcel_decals():
    def write_sprite(name, rows, colors):
        pixels = [colors[pixel] if pixel != "." else (0, 0, 0, 0)
                  for row in rows for pixel in row]
        write_png(f"assets/parcelco/textures/decal/{name}.png", len(rows[0]), len(rows), pixels)

    write_sprite("tape", ["lyyd", "lyyd", "lhyd", "lyyd", "lyhd", "lyyd", "lyyd", "lhyd"], {
        "l": (182, 123, 35, 255), "y": (230, 171, 53, 255),
        "h": (254, 207, 89, 255), "d": (163, 109, 34, 255),
    })
    write_sprite("waybill", [
        ".pppppp.", "phhhhhhp", "pihihhih", "phhhhhhp",
        "pddhdddp", "phhhhhhp", "pdddddhp", ".pppppp.",
    ], {"p": (209, 195, 164, 255), "h": (246, 238, 216, 255),
        "i": (55, 54, 51, 255), "d": (132, 122, 102, 255)})
    symbols = {
        "fragile": (["#####", ".###.", "..#..", "..#..", ".###."], (152, 49, 48, 255)),
        "chilled": (["#.#.#", ".###.", "#####", ".###.", "#.#.#"], (34, 105, 135, 255)),
        "priority": (["..#..", ".###.", "##.##", "..#..", "..#.."], (174, 105, 29, 255)),
        "stamp": (["....#", "...##", "#.##.", "###..", ".#..."], (146, 44, 49, 255)),
        "damaged": (["..#..", "..##.", "..#..", ".##..", ".#..."], (99, 61, 43, 255)),
    }
    for name, (symbol, ink) in symbols.items():
        rows = [row.replace(".", "h") for row in symbol]
        colors = {"h": (243, 224, 181, 255), "#": ink}
        write_sprite(name, rows, colors)
    write_sprite("zone", [".pp.", "phhp", "phhp", ".pp."], {
        "p": (152, 152, 152, 255), "h": (255, 255, 255, 255),
    })


def generate_textures():
    # Recycled kraft board with small clusters of visible paper fibres.
    px = make_grid(16, 16, (191, 142, 91, 255))
    for y in range(16):
        for x in range(16):
            shade = ((x * 11 ^ y * 7) % 17) - 8
            if (x + 3 * y) % 19 == 0:
                shade += 12
            px[y * 16 + x] = (191 + shade, 142 + shade, 91 + shade, 255)
    write_png("assets/parcelco/textures/block/parcel_cardboard.png", 16, 16, px)

    # Discrete flecks and dark edges give the brushed iron pan a readable finish.
    px = []
    for y in range(16):
        for x in range(16):
            shade = ((y * 7) % 13) - 6 + ((x * 3 + y) % 5) - 2
            if y in (0, 15):
                shade -= 17
            px.append((173 + shade, 184 + shade, 193 + shade, 255))
    write_png("assets/parcelco/textures/block/parcel_brushed_iron.png", 16, 16, px)

    # Unpainted shipping slats, with end grain and dark nailheads.
    px = []
    for y in range(16):
        for x in range(16):
            shade = (0, 9, -5, 5)[y // 4] + ((x * 3 + y * 13) % 9) - 4
            if y % 4 == 3:
                shade -= 28
            elif (x + y * 5) % 11 < 3:
                shade -= 9
            px.append((153 + shade, 112 + shade, 72 + shade, 255))
    for x, y in ((1, 1), (14, 1), (1, 9), (14, 9)):
        px[y * 16 + x] = (67, 55, 48, 255)
    write_png("assets/parcelco/textures/block/parcel_pallet.png", 16, 16, px)

    generate_parcel_decals()

    generate_workshop_surfaces()

    # Inventory sprites use the same kraft, yellow tape and paper as the parcels in world.
    for name, box in [("parcel_small", (4, 6, 12, 13)), ("parcel_medium", (3, 4, 13, 14)), ("parcel_large", (1, 2, 15, 15))]:
        px = make_grid(16, 16, (0, 0, 0, 0))
        x0, y0, x1, y1 = box
        fill_rect(px, 16, x0, y0, x1, y1, (110, 75, 43, 255))
        for y in range(y0 + 1, y1 - 1):
            for x in range(x0 + 1, x1 - 1):
                shade = ((x * 7 + y * 5) % 9) - 4
                shade += 12 if y == y0 + 1 else 0
                px[y * 16 + x] = (192 + shade, 145 + shade, 92 + shade, 255)
        mid = (x0 + x1) // 2
        fill_rect(px, 16, mid - 1, y0 + 1, mid + 1, y1 - 1, (232, 175, 58, 255))
        fill_rect(px, 16, mid + 1, y0 + 2, x1 - 1, y0 + 5, (238, 226, 195, 255))
        fill_rect(px, 16, mid + 1, y0 + 3, x1 - 1, y0 + 4, (112, 96, 78, 255))
        write_png(f"assets/parcelco/textures/item/{name}.png", 16, 16, px)

    # Platform trolley with a wood deck, iron fittings and rubber wheels.
    px = make_grid(16, 16, (0, 0, 0, 0))
    fill_rect(px, 16, 2, 8, 13, 10, (111, 76, 46, 255))
    fill_rect(px, 16, 2, 7, 13, 8, (184, 134, 80, 255))
    fill_rect(px, 16, 12, 3, 14, 9, (141, 98, 56, 255))
    fill_rect(px, 16, 12, 3, 14, 4, (68, 66, 63, 255))
    fill_rect(px, 16, 3, 4, 7, 7, (194, 149, 99, 255))
    fill_rect(px, 16, 7, 3, 11, 7, (183, 132, 81, 255))
    fill_rect(px, 16, 8, 3, 9, 7, (232, 175, 58, 255))
    for x in (4, 9):
        fill_rect(px, 16, x, 10, x + 3, 13, (38, 40, 42, 255))
        px[11 * 16 + x + 1] = (157, 165, 170, 255)
    write_png("assets/parcelco/textures/item/parcel_cart.png", 16, 16, px)

    generate_workshop_icons()


def generate_workshop_surfaces():
    def material(color, shading):
        pixels = []
        for y in range(16):
            for x in range(16):
                offset = shading(x, y)
                pixels.append(tuple(channel + offset for channel in color) + (255,))
        return pixels

    def grain(x, y):
        return ((x * 7 + y * 13) ^ (x * y)) % 9 - 4

    def wood(x, y):
        return grain(x, y) + (-19, 9, 2, -3)[y % 4] + (6 if y < 8 else 0)

    def save(name, pixels):
        write_png(f"assets/parcelco/textures/block/{name}.png", 16, 16, pixels)

    save("shelter_timber", material((161, 122, 76),
             lambda x, y: grain(x, y) + (-15, 7, 3, 0)[x % 4] + (7 if x < 5 else 0)))
    save("shelter_deck", material((176, 136, 88), wood))
    save("shelter_roof", material((128, 62, 53),
             lambda x, y: grain(x, y) + (-11 if x % 2 == y % 2 else 4) + (7 if y % 4 == 0 else 0)))
    save("machine_enamel", material((67, 82, 84),
             lambda x, y: grain(x, y) + (15 if y == 0 else -14 if y == 15 else 0)))
    save("machine_brass", material((187, 142, 71),
             lambda x, y: grain(x, y) + (18 if y < 2 else -22 if y > 13 else 0)))
    save("cart_rubber", material((45, 45, 42),
             lambda x, y: grain(x, y) - (11 if (x + y // 2) % 4 == 0 else 0)))

    counter = material((145, 110, 75), wood)
    for x in (0, 8, 15):
        fill_rect(counter, 16, x, 3, x + 1, 16, (108, 79, 52, 255))
    for x in (3, 11):
        fill_rect(counter, 16, x, 7, x + 3, 9, (109, 74, 44, 255))
        fill_rect(counter, 16, x, 7, x + 3, 8, (209, 157, 75, 255))
    save("post_office_desk", counter)

    scale = material((103, 105, 97), grain)
    fill_rect(scale, 16, 1, 0, 15, 2, (148, 157, 156, 255))
    fill_rect(scale, 16, 0, 12, 16, 14, (169, 110, 76, 255))
    fill_rect(scale, 16, 0, 14, 16, 16, (100, 72, 53, 255))
    for x in (1, 14):
        scale[11 * 16 + x] = (192, 189, 170, 255)
    save("parcel_scale", scale)

    desk = material((169, 129, 83), wood)
    paper = (236, 221, 185, 255)
    ink = (63, 64, 59, 255)
    fill_rect(desk, 16, 2, 4, 9, 14, (132, 102, 65, 255))
    fill_rect(desk, 16, 2, 4, 8, 13, paper)
    fill_rect(desk, 16, 3, 5, 7, 6, (156, 66, 54, 255))
    for x in (3, 5, 6):
        fill_rect(desk, 16, x, 7, x + 1, 9, ink)
    fill_rect(desk, 16, 3, 10, 7, 11, (141, 130, 105, 255))
    fill_rect(desk, 16, 10, 2, 15, 10, (57, 72, 72, 255))
    fill_rect(desk, 16, 11, 3, 14, 6, (119, 134, 133, 255))
    fill_rect(desk, 16, 11, 9, 14, 12, paper)
    save("parcel_label_desk", desk)

    press = material((140, 108, 76), wood)
    fill_rect(press, 16, 3, 3, 13, 13, (71, 72, 68, 255))
    fill_rect(press, 16, 4, 4, 12, 12, (139, 151, 152, 255))
    fill_rect(press, 16, 5, 5, 11, 11, (140, 67, 58, 255))
    fill_rect(press, 16, 5, 5, 11, 6, (181, 91, 77, 255))
    save("parcel_stamp_press", press)

    screen = make_grid(32, 16, (31, 44, 47, 255))
    fill_rect(screen, 32, 1, 1, 31, 15, (43, 62, 63, 255))
    fill_rect(screen, 32, 1, 1, 31, 4, (172, 124, 54, 255))
    for x in (3, 13, 23):
        fill_rect(screen, 32, x, 6, x + 6, 12, (187, 147, 101, 255))
        fill_rect(screen, 32, x + 3, 6, x + 4, 12, (230, 180, 78, 255))
        fill_rect(screen, 32, x, 13, x + 5, 14, (154, 189, 174, 255))
    fill_rect(screen, 32, 2, 2, 11, 3, (239, 218, 163, 255))
    write_png("assets/parcelco/textures/decal/workstation_screen.png", 32, 16, screen)

    keys = make_grid(16, 8, (39, 49, 50, 255))
    for y in (1, 3, 5):
        for x in range(1, 15, 2):
            keys[y * 16 + x] = (130, 145, 141, 255)
    fill_rect(keys, 16, 5, 6, 11, 7, (166, 177, 165, 255))
    write_png("assets/parcelco/textures/decal/workstation_keys.png", 16, 8, keys)

    gauge = make_grid(16, 8, (40, 56, 55, 255))
    for x, height in ((3, 2), (6, 3), (9, 4), (12, 5)):
        fill_rect(gauge, 16, x, 6 - height, x + 2, 6, (167, 229, 188, 255))
    write_png("assets/parcelco/textures/decal/scale_gauge.png", 16, 8, gauge)


    sign = make_grid(16, 8, (103, 65, 38, 255))
    fill_rect(sign, 16, 1, 1, 15, 7, (232, 210, 162, 255))
    fill_rect(sign, 16, 3, 2, 13, 6, (249, 235, 196, 255))
    for x, y in ((4, 2), (5, 3), (6, 4), (7, 5), (8, 5), (9, 4), (10, 3), (11, 2)):
        sign[y * 16 + x] = (142, 64, 53, 255)
    write_png("assets/parcelco/textures/decal/station_badge.png", 16, 8, sign)


def generate_workshop_icons():
    # Inventory silhouettes show the whole object, including equipment rendered only in world.
    palette = {
        'p': (237, 223, 186, 255), 'i': (71, 64, 54, 255), 'r': (158, 69, 57, 255),
        'w': (145, 104, 63, 255), 'W': (192, 147, 90, 255), 'd': (97, 70, 46, 255),
        'g': (212, 165, 79, 255), 'e': (55, 72, 73, 255), 'E': (89, 113, 109, 255),
        'm': (147, 166, 166, 255), 'M': (204, 215, 209, 255), 's': (126, 201, 168, 255),
    }
    icons = {
        'parcel_shelter': [
            '..rrrrrrrr....', '.rrrgrrrgrr...', 'rrrrrrrrrrrr..', '.ggggggggggg..',
            '..Ww......Ww..', '..Ww......Ww..', '..Ww...p..Ww..', '..Ww..Wgw.Ww..',
            '.WWWWWWWWWWWW.', '.wWwwWwwWwwWd.', '..dddddddddd..',
        ],
        'post_office_desk': [
            '.ggggggggggg..', '.ggpppppppgg..', '.WwwWwwWwwWd..', '.WppWppWppWd..',
            '.WwwWwwWwwWd..', '.WwwWwpWwwWd..', 'WWWWWWWWWWWWW.', 'WwwWwwWwwWwwd.',
            'WggWwwWggWwwd.', 'WwwWwwWwwWwwd.', 'ddddddddddddd.',
        ],
        'parcel_label_desk': [
            '........eee...', '.......eMmee..', '.......eeeeee.', '..ppppp..ppp..',
            '.WppipipWWWw..', 'WWppppWWWWWwd.', 'WwwWwwWwwWwwd.', 'WggWwwWggWwwd.',
            'WwwWwwWwwWwwd.', 'ddddddddddddd.',
        ],
        'parcel_scale': [
            '........eeeee.', '........EssEe.', '........eeeee.', '..........e...',
            '..........e...', '..MMMMMMMMm...', '.Mmmmmmmmmmm..', 'eeeegeeeegeee.',
            'Wwwwwwwwwwwwd.', 'ddddddddddddd.',
        ],
        'parcel_stamp_press': [
            '...MMMMMMMMm..', '...mmrrrrmmm..', '...mm..m..mm..', '...mm..M..mm..',
            '...mm.rrr.mm..', '...mm.....mm..', '..WWWWrrrWWW..', '.Wwwwwwwwwwwd.',
            '.dddddddddddd.',
        ],
        'parcel_pc': [
            '.eeeeeeeeee...', '.EgggggggEe...', '.EeseeseeEe.ee', '.EewgewgeEe.Em',
            '.eeeeeeeeee.ee', '.....MM.....Ee', '....mmmm....Ee', '..eeeeeeee..ee',
            '.mmmmmmmmmm.ee',
        ],
        'parcel_phone': [
            '....mmmm......', '...mEEEEe.....', '...EessEe.....', '...EeEeEe.....',
            '...EegEEe.....', '...EeEsee.....', '...EeeEse.....', '...Eeeeee.....',
            '...eEgee......', '....eee.......',
        ],
        'shipping_manifest': [
            '...pppppp.....', '..pppppppp....', '..prrrrrpp....', '..pppppppp....',
            '..piipiipp....', '..pppppppp....', '..piiiippp....', '..pppppppp....',
            '..piiipppr....', '..pppppppp....', '...wwwwww.....',
        ],
        'parcel_guide': [
            '....gggggg....', '...Wrrrrrrw...', '..Wrrrrrprw...', '..Wrrrppprw...',
            '..Wrrpipprw...', '..Wrrpppprw...', '..Wrrrrrrrw...', '..Wpppppppd...',
            '...wwwwgwd....', '.......g......',
        ],
    }
    for name, rows in icons.items():
        pixels = make_grid(16, 16, (0, 0, 0, 0))
        y0 = (16 - len(rows)) // 2
        for y, row in enumerate(rows, y0):
            for x, token in enumerate(row, 1):
                if token != '.':
                    pixels[y * 16 + x] = palette[token]
        write_png(f"assets/parcelco/textures/item/{name}.png", 16, 16, pixels)


def workshop_element(start, end, texture, *, angle=0, axis="z", origin=None):
    element = {"from": start, "to": end,
               "faces": {face: {"texture": f"#{texture}"}
                         for face in ("up", "down", "north", "south", "west", "east")}}
    if angle:
        element["rotation"] = {"origin": origin, "axis": axis, "angle": angle}
    return element


def workstation_model(surface, profile):
    textures = {
        "surface": f"parcelco:block/{surface}", "particle": "parcelco:block/shelter_timber",
        "wood": "parcelco:block/shelter_timber", "iron": "parcelco:block/parcel_brushed_iron",
        "enamel": "parcelco:block/machine_enamel", "brass": "parcelco:block/machine_brass",
        "paper": "minecraft:block/white_wool",
    }
    top = 14 if profile == "packing" else 8
    frame = top - 2
    parts = [
        workshop_element([0, frame, 0], [16, top, 16], "surface"),
        workshop_element([1, frame - 1, 1], [15, frame, 15], "wood"),
    ]
    leg_x = (5, 9) if profile == "packing" else (4, 10)
    for x, angle in zip(leg_x, (-22.5, 22.5)):
        for z in (2, 11):
            parts.append(workshop_element([x, 0.5, z], [x + 2, frame, z + 3], "wood",
                                          angle=angle, origin=[x + 1, frame, z + 1.5]))
    if profile == "repair":
        parts += [
            workshop_element([0.3, 5, 5], [2.4, 7.5, 10.5], "iron",
                             angle=22.5, axis="x", origin=[1.35, 6, 8]),
            workshop_element([13, 4.2, 7], [15.6, 7, 12.5], "brass",
                             angle=-22.5, axis="x", origin=[14, 5.5, 10]),
            workshop_element([2, 3.2, 0.8], [14, 5.5, 3], "wood"),
            workshop_element([0.1, 8, 6], [1.1, 9.5, 12], "iron"),
            workshop_element([0.1, 9.2, 7], [1.1, 11.6, 11], "brass",
                             angle=45, axis="x", origin=[0.6, 10.4, 9]),
            workshop_element([0, 9.9, 8.5], [0.18, 11, 9.5], "wood"),
            workshop_element([0.1, 8.4, 10.5], [0.65, 10.2, 13], "paper",
                             angle=-22.5, axis="x", origin=[0.4, 9.3, 11.75]),
        ]
    elif profile == "label":
        parts += [
            workshop_element([2, 3, 1.2], [14, 6, 4.8], "enamel"),
            workshop_element([3, 5, 2.4], [13, 7.25, 5.5], "iron",
                             angle=22.5, axis="x", origin=[8, 6, 4]),
            workshop_element([5, 4.4, 4.7], [11, 5.3, 5.8], "brass"),
            workshop_element([12.5, 4.5, 0.4], [13.7, 5.5, 1.3], "brass"),
            workshop_element([14.9, 8, 2], [16, 10, 13], "enamel"),
            workshop_element([14.85, 9, 3], [16, 12.6, 7], "iron",
                             angle=22.5, axis="x", origin=[15.4, 10, 5]),
            workshop_element([14.85, 10, 5.5], [15.9, 12.5, 10], "paper",
                             angle=22.5, axis="x", origin=[15.4, 11, 7.5]),
            workshop_element([14.85, 8.9, 10], [16, 9.8, 14], "brass"),
        ]
    else:
        parts += [
            workshop_element([1.5, 7, 1.5], [14.5, 11, 14.5], "wood"),
            workshop_element([4, 8.5, 0.6], [12, 10, 1.8], "iron",
                             angle=-22.5, axis="x", origin=[8, 9.25, 1.25]),
            workshop_element([2, 10, 12.5], [14, 12, 15], "wood",
                             angle=22.5, axis="x", origin=[8, 10.5, 14]),
        ]
    return {"parent": "minecraft:block/block", "textures": textures, "elements": parts}


def generate_postal_assets():
    base = "assets/parcelco"
    for name, tint, accent, height in (
        ("repair_station", (155, 110, 67), (228, 176, 63), 8),
        ("label_machine", (86, 116, 113), (225, 214, 178), 8),
        ("dispatch_floor", (157, 125, 84), (227, 181, 81), 16),
    ):
        px = []
        for y in range(16):
            for x in range(16):
                offset = ((x * 11 ^ y * 7) % 13) - 6 - (15 if y % 4 == 3 else 0)
                px.append(tuple(channel + offset for channel in tint) + (255,))
        for x in (1, 13):
            for y in (1, 13):
                fill_rect(px, 16, x, y, x + 2, y + 2, accent + (255,))
        if name != "dispatch_floor":
            fill_rect(px, 16, 5, 1, 11, 3, accent + (255,))
        write_png(f"{base}/textures/block/{name}.png", 16, 16, px)
        write_json(f"{base}/blockstates/{name}.json", {"variants": {"": {"model": f"parcelco:block/{name}"}}})
        model = workstation_model(name, "repair" if name == "repair_station" else "label")
        if name == "dispatch_floor":
            model["elements"] = [workshop_element([0, 0, 0], [16, height, 16], "surface")]
        write_json(f"{base}/models/block/{name}.json", model)
        write_json(f"{base}/models/item/{name}.json", {"parent": f"parcelco:block/{name}"})
        write_json(f"data/parcelco/loot_table/blocks/{name}.json", {
            "type": "minecraft:block", "pools": [{"rolls": 1,
                "entries": [{"type": "minecraft:item", "name": f"parcelco:{name}"}],
                "conditions": [{"condition": "minecraft:survives_explosion"}]}],
        })

    tape = make_grid(16, 16, (0, 0, 0, 0))
    for y in range(2, 14):
        for x in range(2, 14):
            radius = (x - 7.5)**2 + (y - 7.5)**2
            if 5 < radius <= 35:
                offset = ((x + y * 3) % 9) - 4
                tape[y * 16 + x] = (213 + offset, 155 + offset, 51 + offset, 255)
            elif radius <= 5:
                tape[y * 16 + x] = (119, 82, 45, 255)
    fill_rect(tape, 16, 11, 10, 15, 13, (233, 178, 77, 255))
    write_png(f"{base}/textures/item/packing_tape.png", 16, 16, tape)
    write_json(f"{base}/models/item/packing_tape.json", {
        "parent": "minecraft:item/generated", "textures": {"layer0": "parcelco:item/packing_tape"},
    })

    recipes = {
        "repair_station": ([" T ", "PIP", "PPP"], {"T": "packing_tape", "I": "minecraft:iron_ingot"}, 1),
        "label_machine": ([" P ", "IRI", "WWW"], {"P": "minecraft:paper", "I": "minecraft:iron_ingot", "R": "minecraft:redstone"}, 1),
        "dispatch_floor": (["PCP"], {"C": "minecraft:yellow_dye"}, 2),
        "packing_tape": (["PS"], {"P": "minecraft:paper", "S": "minecraft:slime_ball"}, 4),
    }
    for name, (pattern, ingredients, count) in recipes.items():
        key = {symbol: {"item": item if ":" in item else f"parcelco:{item}"}
               for symbol, item in ingredients.items()}
        for symbol in set("".join(pattern)) - set(key) - {" "}:
            key[symbol] = {"tag": "minecraft:planks"}
        write_json(f"data/parcelco/recipe/{name}.json", {
            "type": "minecraft:crafting_shaped", "pattern": pattern, "key": key,
            "result": {"id": f"parcelco:{name}", "count": count},
        })


def generate_models_and_blockstates():
    # Simple blockstates & models
    blocks = {
        "parcel_shelter": {"top": "parcelco:block/shelter_deck", "side": "parcelco:block/shelter_timber", "h": 8},
        "post_office_desk": {"top": "parcelco:block/shelter_deck", "side": "parcelco:block/post_office_desk", "h": 14},
        "parcel_pallet": {"top": "parcelco:block/parcel_pallet", "side": "parcelco:block/parcel_pallet", "h": 4},
        "parcel_scale": {"top": "parcelco:block/parcel_scale", "side": "parcelco:block/parcel_scale", "h": 6},
        "parcel_label_desk": {"top": "parcelco:block/parcel_label_desk", "side": "parcelco:block/shelter_timber", "h": 14},
        "parcel_stamp_press": {"top": "parcelco:block/parcel_stamp_press", "side": "parcelco:block/shelter_timber", "h": 4},
    }

    for name, cfg in blocks.items():
        if name in ("parcel_shelter", "post_office_desk"):
            write_json(f"assets/parcelco/blockstates/{name}.json", {
                "variants": {
                    "facing=north": {"model": f"parcelco:block/{name}"},
                    "facing=east": {"model": f"parcelco:block/{name}", "y": 90},
                    "facing=south": {"model": f"parcelco:block/{name}", "y": 180},
                    "facing=west": {"model": f"parcelco:block/{name}", "y": 270},
                }
            })
        else:
            write_json(f"assets/parcelco/blockstates/{name}.json", {
                "variants": {"": {"model": f"parcelco:block/{name}"}}
            })

        write_json(f"assets/parcelco/models/block/{name}.json", {
            "parent": "minecraft:block/block",
            "textures": {
                "top": cfg["top"],
                "side": cfg["side"],
                "particle": cfg["side"],
            },
            "elements": [{
                "from": [0, 0, 0],
                "to": [16, cfg["h"], 16],
                "faces": {
                    "up": {"texture": "#top"},
                    "down": {"texture": "#side"},
                    "north": {"texture": "#side"},
                    "south": {"texture": "#side"},
                    "east": {"texture": "#side"},
                    "west": {"texture": "#side"},
                }
            }]
        })

        if name == "parcel_label_desk":
            write_json(f"assets/parcelco/models/block/{name}.json", workstation_model(name, "packing"))

        if name == "parcel_pallet":
            write_json(f"assets/parcelco/models/item/{name}.json", {"parent": f"parcelco:block/{name}"})
        else:
            write_json(f"assets/parcelco/models/item/{name}.json", {
                "parent": "minecraft:item/generated",
                "textures": {"layer0": f"parcelco:item/{name}"}
            })

    # Invisible parcel_pile & parcel_pc blockstates (rendered via BER)
    write_json("assets/parcelco/blockstates/parcel_pile.json", {
        "variants": {"": {"model": "parcelco:block/parcel_pile"}}
    })
    write_json("assets/parcelco/models/block/parcel_pile.json", {
        "textures": {"particle": "parcelco:block/parcel_cardboard"}
    })
    write_json("assets/parcelco/blockstates/parcel_pc.json", {
        "variants": {
            "facing=north": {"model": "parcelco:block/parcel_pc"},
            "facing=east": {"model": "parcelco:block/parcel_pc", "y": 90},
            "facing=south": {"model": "parcelco:block/parcel_pc", "y": 180},
            "facing=west": {"model": "parcelco:block/parcel_pc", "y": 270},
        }
    })
    write_json("assets/parcelco/models/block/parcel_pc.json", {
        "textures": {"particle": "parcelco:block/shelter_timber"}
    })

    # Parcel item models with size overrides
    for sz in ("small", "medium", "large"):
        write_json(f"assets/parcelco/models/item/parcel_{sz}.json", {
            "parent": "minecraft:item/generated",
            "textures": {"layer0": f"parcelco:item/parcel_{sz}"}
        })
    write_json("assets/parcelco/models/item/parcel.json", {
        "parent": "minecraft:item/generated",
        "textures": {"layer0": "parcelco:item/parcel_small"},
        "overrides": [
            {"predicate": {"parcelco:parcel_size": 0.0}, "model": "parcelco:item/parcel_small"},
            {"predicate": {"parcelco:parcel_size": 0.5}, "model": "parcelco:item/parcel_medium"},
            {"predicate": {"parcelco:parcel_size": 1.0}, "model": "parcelco:item/parcel_large"},
        ]
    })

    for item in ("parcel_cart", "shipping_manifest", "parcel_phone", "parcel_pc", "parcel_guide"):
        write_json(f"assets/parcelco/models/item/{item}.json", {
            "parent": "minecraft:item/generated",
            "textures": {"layer0": f"parcelco:item/{item}"}
        })


def generate_recipes_and_loot():
    recipes = {
        "parcel_shelter": {
            "type": "minecraft:crafting_shaped",
            "pattern": ["WWW", "LPL", "PCP"],
            "key": {
                "W": {"tag": "minecraft:wool"},
                "L": {"tag": "minecraft:logs"},
                "P": {"item": "minecraft:paper"},
                "C": {"item": "minecraft:chest"},
            },
            "result": {"id": "parcelco:parcel_shelter", "count": 1}
        },
        "post_office_desk": {
            "type": "minecraft:crafting_shaped",
            "pattern": ["GBG", "LSL", "PCP"],
            "key": {
                "G": {"item": "minecraft:gold_ingot"},
                "B": {"item": "minecraft:lectern"},
                "L": {"tag": "minecraft:logs"},
                "S": {"item": "parcelco:parcel_shelter"},
                "P": {"tag": "minecraft:planks"},
                "C": {"item": "minecraft:chest"},
            },
            "result": {"id": "parcelco:post_office_desk", "count": 1}
        },
        "parcel_pallet": {
            "type": "minecraft:crafting_shaped",
            "pattern": ["SSS", "P P"],
            "key": {
                "S": {"tag": "minecraft:wooden_slabs"},
                "P": {"tag": "minecraft:planks"},
            },
            "result": {"id": "parcelco:parcel_pallet", "count": 2}
        },
        "parcel_scale": {
            "type": "minecraft:crafting_shaped",
            "pattern": [" W ", "ICI", "PPP"],
            "key": {
                "W": {"item": "minecraft:heavy_weighted_pressure_plate"},
                "I": {"item": "minecraft:iron_ingot"},
                "C": {"item": "minecraft:copper_ingot"},
                "P": {"tag": "minecraft:planks"},
            },
            "result": {"id": "parcelco:parcel_scale", "count": 1}
        },
        "parcel_label_desk": {
            "type": "minecraft:crafting_shaped",
            "pattern": ["PSI", "PPP", "P P"],
            "key": {
                "P": {"tag": "minecraft:planks"},
                "S": {"item": "minecraft:string"},
                "I": {"item": "minecraft:ink_sac"},
            },
            "result": {"id": "parcelco:parcel_label_desk", "count": 1}
        },
        "parcel_stamp_press": {
            "type": "minecraft:crafting_shaped",
            "pattern": [" I ", "IRI", "PPP"],
            "key": {
                "I": {"item": "minecraft:iron_ingot"},
                "R": {"item": "minecraft:red_dye"},
                "P": {"tag": "minecraft:planks"},
            },
            "result": {"id": "parcelco:parcel_stamp_press", "count": 1}
        },
        "parcel_cart": {
            "type": "minecraft:crafting_shaped",
            "pattern": ["F F", "PPP", "S S"],
            "key": {
                "F": {"tag": "minecraft:wooden_fences"},
                "P": {"tag": "minecraft:planks"},
                "S": {"item": "minecraft:stick"},
            },
            "result": {"id": "parcelco:parcel_cart", "count": 1}
        },
        "shipping_manifest": {
            "type": "minecraft:crafting_shapeless",
            "ingredients": [
                {"item": "minecraft:paper"},
                {"item": "minecraft:feather"},
                {"item": "minecraft:ink_sac"},
            ],
            "result": {"id": "parcelco:shipping_manifest", "count": 1}
        },
        "parcel_phone": {
            "type": "minecraft:crafting_shaped",
            "pattern": ["IGI", "IRI", "IYI"],
            "key": {
                "I": {"item": "minecraft:iron_ingot"},
                "G": {"item": "minecraft:glass_pane"},
                "R": {"item": "minecraft:redstone"},
                "Y": {"item": "minecraft:yellow_dye"},
            },
            "result": {"id": "parcelco:parcel_phone", "count": 1}
        },
        "parcel_pc": {
            "type": "minecraft:crafting_shaped",
            "pattern": ["GGG", "IRI", "SYS"],
            "key": {
                "G": {"item": "minecraft:glass_pane"},
                "I": {"item": "minecraft:iron_ingot"},
                "R": {"item": "minecraft:redstone"},
                "S": {"item": "minecraft:smooth_stone"},
                "Y": {"item": "minecraft:yellow_dye"},
            },
            "result": {"id": "parcelco:parcel_pc", "count": 1}
        },
    }
    for name, data in recipes.items():
        write_json(f"data/parcelco/recipe/{name}.json", data)

    for block in ("parcel_shelter", "post_office_desk", "parcel_pallet", "parcel_scale", "parcel_label_desk", "parcel_stamp_press", "parcel_pc"):
        write_json(f"data/parcelco/loot_table/blocks/{block}.json", {
            "type": "minecraft:block",
            "pools": [{
                "rolls": 1,
                "entries": [{"type": "minecraft:item", "name": f"parcelco:{block}"}],
                "conditions": [{"condition": "minecraft:survives_explosion"}]
            }]
        })


def generate_catalogs():
    write_json("data/parcelco/parcel_catalog/vanilla_basics.json", [
        {"id": "oak_log", "item": "minecraft:oak_log", "count": 32, "buy_price": 16, "sell_price": 10, "daily_stock": 12, "delivery_days": 1, "category": "basics", "min_reputation": 0, "season_tag": "NONE", "parcel_size": "medium"},
        {"id": "coal", "item": "minecraft:coal", "count": 32, "buy_price": 22, "sell_price": 14, "daily_stock": 10, "delivery_days": 1, "category": "basics", "min_reputation": 0, "season_tag": "WINTER_FUEL", "parcel_size": "medium"},
        {"id": "iron_ingot", "item": "minecraft:iron_ingot", "count": 16, "buy_price": 24, "sell_price": 16, "daily_stock": 10, "delivery_days": 1, "category": "basics", "min_reputation": 0, "season_tag": "NONE", "parcel_size": "small"},
        {"id": "copper_ingot", "item": "minecraft:copper_ingot", "count": 32, "buy_price": 30, "sell_price": 18, "daily_stock": 10, "delivery_days": 1, "category": "basics", "min_reputation": 0, "season_tag": "NONE", "parcel_size": "medium"},
        {"id": "gold_ingot", "item": "minecraft:gold_ingot", "count": 12, "buy_price": 44, "sell_price": 28, "daily_stock": 6, "delivery_days": 2, "category": "basics", "min_reputation": 10, "season_tag": "NONE", "parcel_size": "small"},
        {"id": "redstone", "item": "minecraft:redstone", "count": 32, "buy_price": 28, "sell_price": 16, "daily_stock": 8, "delivery_days": 1, "category": "basics", "min_reputation": 0, "season_tag": "NONE", "parcel_size": "small"},
        {"id": "diamond", "item": "minecraft:diamond", "count": 4, "buy_price": 160, "sell_price": 110, "daily_stock": 3, "delivery_days": 3, "category": "basics", "min_reputation": 40, "season_tag": "NONE", "parcel_size": "small"},
        {"id": "golden_carrot", "item": "minecraft:golden_carrot", "count": 16, "buy_price": 48, "sell_price": 30, "daily_stock": 6, "delivery_days": 1, "category": "food", "min_reputation": 10, "season_tag": "AUTUMN_HARVEST", "parcel_size": "small"},
        {"id": "paper", "item": "minecraft:paper", "count": 32, "buy_price": 14, "sell_price": 8, "daily_stock": 16, "delivery_days": 1, "category": "basics", "min_reputation": 0, "season_tag": "NONE", "parcel_size": "small"},
        {"id": "ender_pearl", "item": "minecraft:ender_pearl", "count": 4, "buy_price": 75, "sell_price": 45, "daily_stock": 4, "delivery_days": 2, "category": "basics", "min_reputation": 30, "season_tag": "NONE", "parcel_size": "small"},
    ])

    write_json("data/parcelco/parcel_catalog/create_logistics.json", [
        {"id": "create_andesite_alloy", "item": "create:andesite_alloy", "count": 32, "buy_price": 36, "sell_price": 24, "daily_stock": 10, "delivery_days": 1, "category": "create", "min_reputation": 0, "season_tag": "NONE", "parcel_size": "medium"},
        {"id": "create_zinc_ingot", "item": "create:zinc_ingot", "count": 16, "buy_price": 32, "sell_price": 20, "daily_stock": 10, "delivery_days": 1, "category": "create", "min_reputation": 0, "season_tag": "NONE", "parcel_size": "small"},
        {"id": "create_shaft", "item": "create:shaft", "count": 32, "buy_price": 22, "sell_price": 14, "daily_stock": 12, "delivery_days": 1, "category": "create", "min_reputation": 0, "season_tag": "NONE", "parcel_size": "small"},
        {"id": "create_cogwheel", "item": "create:cogwheel", "count": 16, "buy_price": 26, "sell_price": 16, "daily_stock": 10, "delivery_days": 1, "category": "create", "min_reputation": 0, "season_tag": "NONE", "parcel_size": "small"},
        {"id": "create_large_cogwheel", "item": "create:large_cogwheel", "count": 8, "buy_price": 30, "sell_price": 18, "daily_stock": 8, "delivery_days": 1, "category": "create", "min_reputation": 0, "season_tag": "NONE", "parcel_size": "medium"},
        {"id": "create_belt_connector", "item": "create:belt_connector", "count": 12, "buy_price": 34, "sell_price": 22, "daily_stock": 10, "delivery_days": 1, "category": "create", "min_reputation": 0, "season_tag": "NONE", "parcel_size": "medium"},
        {"id": "create_chute", "item": "create:chute", "count": 8, "buy_price": 28, "sell_price": 18, "daily_stock": 8, "delivery_days": 1, "category": "create", "min_reputation": 0, "season_tag": "NONE", "parcel_size": "small"},
        {"id": "create_andesite_funnel", "item": "create:andesite_funnel", "count": 4, "buy_price": 32, "sell_price": 20, "daily_stock": 8, "delivery_days": 1, "category": "create", "min_reputation": 0, "season_tag": "NONE", "parcel_size": "small"},
        {"id": "create_water_wheel", "item": "create:water_wheel", "count": 2, "buy_price": 38, "sell_price": 24, "daily_stock": 6, "delivery_days": 1, "category": "create", "min_reputation": 0, "season_tag": "NONE", "parcel_size": "medium"},
        {"id": "create_cardboard", "item": "create:cardboard", "count": 16, "buy_price": 18, "sell_price": 12, "daily_stock": 12, "delivery_days": 1, "category": "create", "min_reputation": 0, "season_tag": "NONE", "parcel_size": "small"},
        {"id": "create_wrench", "item": "create:wrench", "count": 1, "buy_price": 42, "sell_price": 26, "daily_stock": 4, "delivery_days": 1, "category": "create", "min_reputation": 0, "season_tag": "NONE", "parcel_size": "small"},
        {"id": "create_mechanical_press", "item": "create:mechanical_press", "count": 1, "buy_price": 48, "sell_price": 30, "daily_stock": 5, "delivery_days": 1, "category": "create", "min_reputation": 0, "season_tag": "NONE", "parcel_size": "medium"},
        {"id": "create_mechanical_mixer", "item": "create:mechanical_mixer", "count": 1, "buy_price": 52, "sell_price": 32, "daily_stock": 5, "delivery_days": 1, "category": "create", "min_reputation": 0, "season_tag": "NONE", "parcel_size": "medium"},
        {"id": "create_mechanical_saw", "item": "create:mechanical_saw", "count": 2, "buy_price": 56, "sell_price": 34, "daily_stock": 5, "delivery_days": 1, "category": "create", "min_reputation": 10, "season_tag": "NONE", "parcel_size": "medium"},
        {"id": "create_mechanical_drill", "item": "create:mechanical_drill", "count": 2, "buy_price": 56, "sell_price": 34, "daily_stock": 5, "delivery_days": 1, "category": "create", "min_reputation": 10, "season_tag": "NONE", "parcel_size": "medium"},
        {"id": "create_brass_ingot", "item": "create:brass_ingot", "count": 16, "buy_price": 68, "sell_price": 45, "daily_stock": 8, "delivery_days": 2, "category": "create", "min_reputation": 15, "season_tag": "NONE", "parcel_size": "small"},
        {"id": "create_brass_funnel", "item": "create:brass_funnel", "count": 4, "buy_price": 64, "sell_price": 42, "daily_stock": 6, "delivery_days": 2, "category": "create", "min_reputation": 20, "season_tag": "NONE", "parcel_size": "small"},
        {"id": "create_deployer", "item": "create:deployer", "count": 1, "buy_price": 78, "sell_price": 50, "daily_stock": 4, "delivery_days": 2, "category": "create", "min_reputation": 25, "season_tag": "NONE", "parcel_size": "medium"},
        {"id": "create_blaze_burner", "item": "create:blaze_burner", "count": 1, "buy_price": 84, "sell_price": 54, "daily_stock": 4, "delivery_days": 2, "category": "create", "min_reputation": 25, "season_tag": "WINTER_FUEL", "parcel_size": "medium"},
        {"id": "create_blaze_cake", "item": "create:blaze_cake", "count": 4, "buy_price": 62, "sell_price": 40, "daily_stock": 6, "delivery_days": 1, "category": "create", "min_reputation": 20, "season_tag": "WINTER_FUEL", "parcel_size": "small"},
        {"id": "create_packager", "item": "create:packager", "count": 2, "buy_price": 82, "sell_price": 52, "daily_stock": 4, "delivery_days": 2, "category": "create", "min_reputation": 30, "season_tag": "NONE", "parcel_size": "medium"},
        {"id": "create_frogport", "item": "create:package_frogport", "count": 2, "buy_price": 88, "sell_price": 56, "daily_stock": 4, "delivery_days": 2, "category": "create", "min_reputation": 30, "season_tag": "NONE", "parcel_size": "medium"},
        {"id": "create_stock_link", "item": "create:stock_link", "count": 2, "buy_price": 92, "sell_price": 58, "daily_stock": 4, "delivery_days": 2, "category": "create", "min_reputation": 35, "season_tag": "NONE", "parcel_size": "small"},
        {"id": "create_electron_tube", "item": "create:electron_tube", "count": 8, "buy_price": 72, "sell_price": 46, "daily_stock": 6, "delivery_days": 2, "category": "create", "min_reputation": 20, "season_tag": "NONE", "parcel_size": "small"},
        {"id": "create_track", "item": "create:track", "count": 32, "buy_price": 54, "sell_price": 34, "daily_stock": 8, "delivery_days": 1, "category": "create", "min_reputation": 10, "season_tag": "NONE", "parcel_size": "large"},
        {"id": "create_precision_mechanism", "item": "create:precision_mechanism", "count": 4, "buy_price": 140, "sell_price": 92, "daily_stock": 3, "delivery_days": 3, "category": "create", "min_reputation": 50, "season_tag": "NONE", "parcel_size": "small"},
    ])

    write_json("data/parcelco/parcel_catalog/food_farming.json", [
        {"id": "fd_tomato", "item": "farmersdelight:tomato", "count": 16, "buy_price": 16, "sell_price": 11, "daily_stock": 12, "delivery_days": 1, "category": "food", "min_reputation": 0, "season_tag": "SPRING_CROP", "parcel_size": "small"},
        {"id": "fd_onion", "item": "farmersdelight:onion", "count": 16, "buy_price": 16, "sell_price": 11, "daily_stock": 12, "delivery_days": 1, "category": "food", "min_reputation": 0, "season_tag": "SPRING_CROP", "parcel_size": "small"},
        {"id": "fd_cabbage", "item": "farmersdelight:cabbage", "count": 16, "buy_price": 18, "sell_price": 12, "daily_stock": 12, "delivery_days": 1, "category": "food", "min_reputation": 0, "season_tag": "AUTUMN_HARVEST", "parcel_size": "medium"},
        {"id": "fd_rice", "item": "farmersdelight:rice", "count": 24, "buy_price": 20, "sell_price": 13, "daily_stock": 12, "delivery_days": 1, "category": "food", "min_reputation": 0, "season_tag": "SPRING_CROP", "parcel_size": "small"},
        {"id": "fd_dumplings", "item": "farmersdelight:dumplings", "count": 8, "buy_price": 28, "sell_price": 18, "daily_stock": 8, "delivery_days": 1, "category": "food", "min_reputation": 0, "season_tag": "NONE", "parcel_size": "small"},
        {"id": "fd_fried_rice", "item": "farmersdelight:fried_rice", "count": 4, "buy_price": 32, "sell_price": 21, "daily_stock": 8, "delivery_days": 1, "category": "food", "min_reputation": 0, "season_tag": "NONE", "parcel_size": "small"},
        {"id": "fd_mushroom_rice", "item": "farmersdelight:mushroom_rice", "count": 4, "buy_price": 30, "sell_price": 20, "daily_stock": 8, "delivery_days": 1, "category": "food", "min_reputation": 0, "season_tag": "AUTUMN_HARVEST", "parcel_size": "small"},
        {"id": "fd_hamburger", "item": "farmersdelight:hamburger", "count": 6, "buy_price": 34, "sell_price": 22, "daily_stock": 8, "delivery_days": 1, "category": "food", "min_reputation": 0, "season_tag": "NONE", "parcel_size": "small"},
        {"id": "fd_bacon_sandwich", "item": "farmersdelight:bacon_sandwich", "count": 6, "buy_price": 32, "sell_price": 20, "daily_stock": 8, "delivery_days": 1, "category": "food", "min_reputation": 0, "season_tag": "NONE", "parcel_size": "small"},
        {"id": "fd_steak_potatoes", "item": "farmersdelight:steak_and_potatoes", "count": 4, "buy_price": 38, "sell_price": 25, "daily_stock": 6, "delivery_days": 1, "category": "food", "min_reputation": 0, "season_tag": "WINTER_FUEL", "parcel_size": "small"},
        {"id": "fd_apple_pie", "item": "farmersdelight:apple_pie", "count": 4, "buy_price": 40, "sell_price": 26, "daily_stock": 6, "delivery_days": 1, "category": "food", "min_reputation": 0, "season_tag": "AUTUMN_HARVEST", "parcel_size": "medium"},
        {"id": "fd_cheesecake", "item": "farmersdelight:sweet_berry_cheesecake", "count": 4, "buy_price": 44, "sell_price": 28, "daily_stock": 6, "delivery_days": 1, "category": "food", "min_reputation": 5, "season_tag": "SUMMER_CHILLED", "parcel_size": "medium"},
        {"id": "fd_apple_cider", "item": "farmersdelight:apple_cider", "count": 6, "buy_price": 26, "sell_price": 17, "daily_stock": 8, "delivery_days": 1, "category": "food", "min_reputation": 0, "season_tag": "AUTUMN_HARVEST", "parcel_size": "small"},
        {"id": "fd_melon_juice", "item": "farmersdelight:melon_juice", "count": 6, "buy_price": 24, "sell_price": 15, "daily_stock": 8, "delivery_days": 1, "category": "food", "min_reputation": 0, "season_tag": "SUMMER_CHILLED", "parcel_size": "small"},
        {"id": "fd_hot_cocoa", "item": "farmersdelight:hot_cocoa", "count": 6, "buy_price": 26, "sell_price": 17, "daily_stock": 8, "delivery_days": 1, "category": "food", "min_reputation": 0, "season_tag": "WINTER_FUEL", "parcel_size": "small"},
        {"id": "fd_cooking_pot", "item": "farmersdelight:cooking_pot", "count": 1, "buy_price": 46, "sell_price": 28, "daily_stock": 4, "delivery_days": 1, "category": "food", "min_reputation": 0, "season_tag": "NONE", "parcel_size": "medium"},
        {"id": "fd_skillet", "item": "farmersdelight:skillet", "count": 1, "buy_price": 38, "sell_price": 24, "daily_stock": 4, "delivery_days": 1, "category": "food", "min_reputation": 0, "season_tag": "NONE", "parcel_size": "small"},
        {"id": "fd_rich_soil", "item": "farmersdelight:rich_soil", "count": 16, "buy_price": 52, "sell_price": 34, "daily_stock": 6, "delivery_days": 2, "category": "food", "min_reputation": 10, "season_tag": "SPRING_CROP", "parcel_size": "large"},
    ])

    write_json("data/parcelco/parcel_catalog/pam_harvestcraft.json", [
        {"id": "pam_ramen", "item": "pamhc2foodextended:ramenitem", "count": 6, "buy_price": 34, "sell_price": 22, "daily_stock": 10, "delivery_days": 1, "category": "food", "min_reputation": 0, "season_tag": "WINTER_FUEL", "parcel_size": "small"},
        {"id": "pam_sushi", "item": "pamhc2foodextended:sushiitem", "count": 8, "buy_price": 36, "sell_price": 24, "daily_stock": 10, "delivery_days": 1, "category": "food", "min_reputation": 0, "season_tag": "SUMMER_CHILLED", "parcel_size": "small"},
        {"id": "pam_onigiri", "item": "pamhc2foodextended:onigiriitem", "count": 12, "buy_price": 24, "sell_price": 16, "daily_stock": 12, "delivery_days": 1, "category": "food", "min_reputation": 0, "season_tag": "NONE", "parcel_size": "small"},
        {"id": "pam_mochi", "item": "pamhc2foodextended:mochiitem", "count": 12, "buy_price": 26, "sell_price": 17, "daily_stock": 10, "delivery_days": 1, "category": "food", "min_reputation": 0, "season_tag": "SPRING_CROP", "parcel_size": "small"},
        {"id": "pam_mochi_cake", "item": "pamhc2foodextended:mochicakeitem", "count": 6, "buy_price": 38, "sell_price": 25, "daily_stock": 8, "delivery_days": 1, "category": "food", "min_reputation": 0, "season_tag": "NONE", "parcel_size": "medium"},
        {"id": "pam_curry", "item": "pamhc2foodextended:curryitem", "count": 6, "buy_price": 36, "sell_price": 24, "daily_stock": 8, "delivery_days": 1, "category": "food", "min_reputation": 0, "season_tag": "WINTER_FUEL", "parcel_size": "small"},
        {"id": "pam_coffee", "item": "pamhc2foodextended:coffeeconlecheitem", "count": 8, "buy_price": 28, "sell_price": 18, "daily_stock": 10, "delivery_days": 1, "category": "food", "min_reputation": 0, "season_tag": "WINTER_FUEL", "parcel_size": "small"},
        {"id": "pam_pancakes", "item": "pamhc2foodextended:pancakesitem", "count": 8, "buy_price": 30, "sell_price": 20, "daily_stock": 8, "delivery_days": 1, "category": "food", "min_reputation": 0, "season_tag": "NONE", "parcel_size": "small"},
        {"id": "pam_pizza", "item": "pamhc2foodextended:pizzasliceitem", "count": 8, "buy_price": 34, "sell_price": 22, "daily_stock": 8, "delivery_days": 1, "category": "food", "min_reputation": 0, "season_tag": "NONE", "parcel_size": "medium"},
        {"id": "pam_taco", "item": "pamhc2foodextended:tacoitem", "count": 8, "buy_price": 32, "sell_price": 21, "daily_stock": 8, "delivery_days": 1, "category": "food", "min_reputation": 0, "season_tag": "NONE", "parcel_size": "small"},
        {"id": "pam_apple_donut", "item": "pamhc2foodcore:appledonutitem", "count": 10, "buy_price": 28, "sell_price": 18, "daily_stock": 10, "delivery_days": 1, "category": "food", "min_reputation": 0, "season_tag": "AUTUMN_HARVEST", "parcel_size": "small"},
        {"id": "pam_cheeseburger", "item": "pamhc2foodcore:baconcheeseburgeritem", "count": 6, "buy_price": 38, "sell_price": 24, "daily_stock": 8, "delivery_days": 1, "category": "food", "min_reputation": 0, "season_tag": "NONE", "parcel_size": "small"},
        {"id": "pam_veggieburger", "item": "pamhc2foodcore:basicveggieburgeritem", "count": 6, "buy_price": 30, "sell_price": 20, "daily_stock": 8, "delivery_days": 1, "category": "food", "min_reputation": 0, "season_tag": "SPRING_CROP", "parcel_size": "small"},
        {"id": "pam_smoothie", "item": "pamhc2foodcore:applesmoothieitem", "count": 8, "buy_price": 26, "sell_price": 17, "daily_stock": 10, "delivery_days": 1, "category": "food", "min_reputation": 0, "season_tag": "SUMMER_CHILLED", "parcel_size": "small"},
        {"id": "pam_strawberry", "item": "pamhc2crops:strawberryitem", "count": 16, "buy_price": 20, "sell_price": 13, "daily_stock": 10, "delivery_days": 1, "category": "food", "min_reputation": 0, "season_tag": "SPRING_CROP", "parcel_size": "small"},
        {"id": "pam_coffeebean", "item": "pamhc2crops:coffeebeanitem", "count": 16, "buy_price": 22, "sell_price": 14, "daily_stock": 10, "delivery_days": 1, "category": "food", "min_reputation": 0, "season_tag": "NONE", "parcel_size": "small"},
        {"id": "pam_soybean", "item": "pamhc2crops:soybeanitem", "count": 16, "buy_price": 18, "sell_price": 12, "daily_stock": 10, "delivery_days": 1, "category": "food", "min_reputation": 0, "season_tag": "SPRING_CROP", "parcel_size": "small"},
        {"id": "pam_ginger", "item": "pamhc2crops:gingeritem", "count": 16, "buy_price": 20, "sell_price": 13, "daily_stock": 10, "delivery_days": 1, "category": "food", "min_reputation": 0, "season_tag": "AUTUMN_HARVEST", "parcel_size": "small"},
        {"id": "pam_chili", "item": "pamhc2crops:chilipepperitem", "count": 16, "buy_price": 20, "sell_price": 13, "daily_stock": 10, "delivery_days": 1, "category": "food", "min_reputation": 0, "season_tag": "SUMMER_CHILLED", "parcel_size": "small"},
        {"id": "pam_corn", "item": "pamhc2crops:cornitem", "count": 16, "buy_price": 18, "sell_price": 12, "daily_stock": 10, "delivery_days": 1, "category": "food", "min_reputation": 0, "season_tag": "AUTUMN_HARVEST", "parcel_size": "small"},
    ])

    write_json("data/parcelco/parcel_catalog/tech_storage.json", [
        {"id": "ae2_certus", "item": "ae2:certus_quartz_crystal", "count": 16, "buy_price": 58, "sell_price": 36, "daily_stock": 6, "delivery_days": 2, "category": "tech", "min_reputation": 35, "season_tag": "NONE", "parcel_size": "small"},
        {"id": "ae2_fluix", "item": "ae2:fluix_crystal", "count": 16, "buy_price": 76, "sell_price": 48, "daily_stock": 5, "delivery_days": 2, "category": "tech", "min_reputation": 45, "season_tag": "NONE", "parcel_size": "small"},
        {"id": "ae2_cell_1k", "item": "ae2:cell_component_1k", "count": 2, "buy_price": 120, "sell_price": 78, "daily_stock": 3, "delivery_days": 3, "category": "tech", "min_reputation": 70, "season_tag": "NONE", "parcel_size": "small"},
        {"id": "mi_bronze", "item": "modern_industrialization:bronze_ingot", "count": 16, "buy_price": 46, "sell_price": 30, "daily_stock": 6, "delivery_days": 2, "category": "tech", "min_reputation": 25, "season_tag": "NONE", "parcel_size": "small"},
        {"id": "mi_steel", "item": "modern_industrialization:steel_ingot", "count": 16, "buy_price": 82, "sell_price": 54, "daily_stock": 5, "delivery_days": 2, "category": "tech", "min_reputation": 50, "season_tag": "NONE", "parcel_size": "medium"},
        {"id": "mi_motor", "item": "modern_industrialization:motor", "count": 2, "buy_price": 135, "sell_price": 88, "daily_stock": 3, "delivery_days": 3, "category": "tech", "min_reputation": 75, "season_tag": "NONE", "parcel_size": "medium"},
    ])


def generate_lang():
    de = {
        "itemGroup.parcelco": "Parcel & Company",
        "block.parcelco.parcel_shelter": "Paketunterstand",
        "block.parcelco.post_office_desk": "Postfiliale-Schalter",
        "block.parcelco.parcel_pile": "Paketstapel",
        "block.parcelco.parcel_pallet": "Paketpalette",
        "block.parcelco.parcel_scale": "Paketwaage",
        "block.parcelco.parcel_label_desk": "Etikettier- & Packtisch",
        "block.parcelco.parcel_stamp_press": "Stempelstation",
        "block.parcelco.parcel_pc": "Parazon Bestell-PC",
        "item.parcelco.parcel": "Paket",
        "item.parcelco.parcel.named": "%s-Paket [%s]",
        "item.parcelco.parcel_phone": "Parazon Smartphone",
        "item.parcelco.parcel_phone.tooltip": "Rechtsklick: Öffnet die Parazon Express App zum Bestellen von überall!",
        "item.parcelco.parcel_cart": "Paketkarren",
        "item.parcelco.parcel_cart.tooltip": "Rechtsklick: Menü öffnen oder Paket aufladen. Schleichen + leere Hand: ein Paket entladen.",
        "item.parcelco.shipping_manifest": "Versandmanifest",
        "entity.parcelco.parcel_cart": "Paketkarren",
        "parcelco.size.small": "S",
        "parcelco.size.medium": "M",
        "parcelco.size.large": "L",
        "parcelco.zone.lindenbrook": "Lindenbrook",
        "parcelco.zone.harborward": "Harborward",
        "parcelco.zone.highpeak": "Highpeak",
        "parcelco.zone.millvale": "Millvale",
        "parcelco.stage.unprocessed": "Ungeprüft",
        "parcelco.stage.weighed": "Gewogen",
        "parcelco.stage.labeled": "Etikettiert",
        "parcelco.stage.stamped": "Gestempelt",
        "parcelco.stage.ready_order": "Bestellung (Auspackbar)",
        "parcelco.stage.outgoing_trade": "Versandpaket",
        "parcelco.weight.light": "Leicht",
        "parcelco.weight.medium": "Mittel",
        "parcelco.weight.heavy": "Schwer",
        "parcelco.rank.apprentice": "Lehrling",
        "parcelco.rank.courier": "Postbote",
        "parcelco.rank.manager": "Filialleiter",
        "parcelco.rank.master": "Logistikmeister",
        "parcelco.tooltip.stage": "Status: %s",
        "parcelco.tooltip.weight_unknown": "Gewicht: Ungewogen (auf Paketwaage legen)",
        "parcelco.tooltip.weight": "Gewicht: %s (%s)",
        "parcelco.tooltip.zone": "Zielregion: %s [%s]",
        "parcelco.tooltip.recipient": "Empfänger: %s",
        "parcelco.tooltip.dest_station": "Zielstation: %s",
        "parcelco.tooltip.unpack_hint": "Rechtsklick zum Auspacken (%s Stapel)",
        "parcelco.tooltip.declared_value": "Warenwert: %s C",
        "parcelco.tab.catalog": "Katalog",
        "parcelco.tab.sell": "Verkauf",
        "parcelco.tab.inbox": "Pakete & Aufträge",
        "parcelco.tab.station": "Station",
        "parcelco.cat.all": "Alle",
        "parcelco.cat.deals": "⚡ Deals",
        "parcelco.cat.basics": "Basis",
        "parcelco.cat.create": "Create",
        "parcelco.cat.food": "Essen",
        "parcelco.cat.tech": "Tech",
        "parcelco.app.title": "Parazon Express",
        "parcelco.app.search_hint": "Suchen...",
        "parcelco.app.buy_now": "Jetzt bestellen",
        "parcelco.msg.flash_deal_started": "⚡ Parazon Blitzangebot! -%s%% auf %s (+%s weitere) für %s Min.!",
        "emi.category.parcelco.parazon_market": "Parazon Express Markt",
        "parcelco.btn.order": "Bestellen",
        "parcelco.btn.sell_now": "Sofort verkaufen",
        "parcelco.btn.pack_for_sale": "Als Paket verpacken",
        "parcelco.btn.dispatch_one": "Absenden",
        "parcelco.btn.deliver": "Liefern",
        "parcelco.btn.save_name": "Speichern",
        "parcelco.btn.request_batch": "Kundenpakete anfordern",
        "parcelco.btn.auto_on": "Auto-Lieferung: AN",
        "parcelco.btn.auto_off": "Auto-Lieferung: AUS",
        "parcelco.btn.upgrade_post": "Zur Postfiliale ausbauen (350 C, 40 Rep)",
        "parcelco.btn.apply_label": "Etikettieren",
        "parcelco.btn.repair": "Reparieren (5C)",
        "parcelco.btn.cycle_dest": "Ziel wechseln",
        "parcelco.btn.pack_parcel": "Packen",
        "parcelco.btn.toggle_pull": "Ziehen an/aus",
        "parcelco.btn.park_toggle": "Rückkehr/Parken",
        "parcelco.btn.dispatch_cart": "Losschicken",
        "parcelco.ui.cart_total": "Warenkorb: %s C",
        "parcelco.ui.sell_hint": "Lege Waren in die Ablage zum Verkaufen oder Verpacken:",
        "parcelco.ui.sell_estimate": "Geschätzter Erlös: %s C",
        "parcelco.ui.incoming_buffer": "Eingehende Pakete:",
        "parcelco.ui.outgoing_slot": "Ausgang:",
        "parcelco.ui.in_transit": "Unterwegs (%s):",
        "parcelco.ui.contracts": "Haushalts-Aufträge:",
        "parcelco.ui.rank": "Rang: %s (%s Rep)",
        "parcelco.ui.network": "Stationsnetzwerk (%s):",
        "parcelco.ui.place_parcel": "Paket links einlegen",
        "parcelco.ui.market_sale": "Marktverkauf",
        "parcelco.ui.courier_hub": "Regionaler Kurierdienst",
        "parcelco.ui.cart_capacity": "Ladung: %s / %s (%s Pakete)",
        "parcelco.ui.cart_weight": "Gesamtgewicht: %s",
        "parcelco.ui.cart_payout": "Vergütung (+15%% Bonus): %s C",
        "parcelco.msg.sealed_hint": "Versiegeltes Kundenpaket — an Waage, Etikettiertisch & Stempelstation bearbeiten!",
        "parcelco.msg.weighed": "[%s] Gewogen: %s (%s)",
        "parcelco.msg.pallet_filter_all": "Paletten-Filter: Alle Regionen",
        "parcelco.msg.pallet_filter_zone": "Paletten-Filter: %s",
        "parcelco.msg.customer_batch_arrived": "%s neue Kundenpakete sind bei '%s' eingetroffen!",
        "parcelco.msg.shipment_arrived": "Deine Lieferung (%s Paket(e)) ist bei '%s' angekommen!",
        "parcelco.msg.cart_payout": "Paketkarren zurück! %s Paket(e) abgefertigt -> +%s C erhalten!",
        "parcelco.msg.cart_delivered_station": "Paketkarren hat %s Paket(e) an '%s' zugestellt!",
        "parcelco.msg.contract_completed": "Auftrag für %s erfüllt! +%s C, +%s Rep",
        "parcelco.msg.not_enough_credits": "Nicht genügend Credits!",
        "parcelco.msg.order_placed": "Bestellung aufgegeben (-%s C). Lieferung in ca. %s Sekunden!",
        "parcelco.msg.packed_for_sale": "Waren im Wert von %s C verpackt! Schicke sie per Karren für +15%% Bonus.",
        "parcelco.msg.sold_items": "Waren für +%s C verkauft!",
        "parcelco.msg.buffer_full": "Stationspuffer ist voll — bitte erst Pakete entnehmen!",
        "parcelco.msg.forwarded_parcel": "Paket an Station '%s' weitergeleitet!",
        "parcelco.msg.dispatched_single": "Paket versendet! +%s C erhalten.",
        "parcelco.msg.upgraded_post_office": "Glückwunsch! Dein Unterstand wurde zur Postfiliale ausgebaut!",
        "parcelco.msg.upgrade_requirements": "Benötigt 350 C und 40 Reputation für den Ausbau zur Postfiliale.",
        "parcelco.msg.cart_empty": "Der Paketkarren ist leer!",
        "parcelco.cmd.balance": "Guthaben: %s C | Reputation: %s | Rang: %s",
        "parcelco.cmd.no_stations": "Keine registrierten Paketstationen gefunden.",
        "parcelco.cmd.batch_spawned": "%s Kundenpakete an '%s' zugestellt.",
        "parcelco.cmd.restocked": "Tagesmarkt und Aufträge wurden aufgefüllt."
    }

    en = dict(de)
    en.update({
        "block.parcelco.parcel_shelter": "Parcel Shelter",
        "block.parcelco.post_office_desk": "Post Office Desk",
        "block.parcelco.parcel_pile": "Parcel Pile",
        "block.parcelco.parcel_pallet": "Parcel Pallet",
        "block.parcelco.parcel_scale": "Parcel Scale",
        "block.parcelco.parcel_label_desk": "Labeling & Packing Desk",
        "block.parcelco.parcel_stamp_press": "Postage Stamp Press",
        "item.parcelco.parcel": "Parcel",
        "item.parcelco.parcel.named": "%s Parcel [%s]",
        "item.parcelco.parcel_cart": "Parcel Cart",
        "item.parcelco.shipping_manifest": "Shipping Manifest",
        "entity.parcelco.parcel_cart": "Parcel Cart",
        "item.parcelco.parcel_cart.tooltip": "Right-click: open the menu or load a parcel. Sneak with an empty hand to unload one.",
        "parcelco.tab.catalog": "Catalog",
        "parcelco.tab.sell": "Sell",
        "parcelco.tab.inbox": "Parcels & Orders",
        "parcelco.tab.station": "Station",
    })

    write_json("assets/parcelco/lang/de_de.json", de)
    write_json("assets/parcelco/lang/en_us.json", en)


if __name__ == "__main__":
    generate_textures()
    generate_models_and_blockstates()
    generate_postal_assets()
    generate_recipes_and_loot()
    generate_catalogs()
    generate_lang()
    print("Generated all Parcel & Company assets successfully.")
