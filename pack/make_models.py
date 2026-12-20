"""Generate FrostFront item definitions and models.

* Plain 2D sprites: assets/frostfront/items/<id>.json + models/item/<id>.json
  (minecraft:item/generated with layer0).
* 3D items (Blockbench "Java Block/Item" models): warm_stone, live_coal,
  hand_warmer, hearth_charm, thaw_scroll, thermometer. Geometry is plain
  elements/faces JSON, so the files open directly in Blockbench
  (File -> Import -> Java Block/Item) and render as-is in Minecraft.
  Each model maps its faces onto the 32x32 atlas made by make_textures.py.

Run:  python pack/make_models.py
"""
import json
import os

HERE = os.path.dirname(os.path.abspath(__file__))
ASSETS = os.path.join(HERE, "resourcepack", "assets", "frostfront")
ITEMS = os.path.join(ASSETS, "items")
MODELS = os.path.join(ASSETS, "models", "item")

# ------------------------------------------------------------------ helpers

def uv(px0, py0, px1, py1):
    """Atlas pixel rect (32x32) -> model UV in 0..16."""
    return [round(px0 / 2.0, 2), round(py0 / 2.0, 2), round(px1 / 2.0, 2), round(py1 / 2.0, 2)]


FULL = uv(0, 0, 32, 32)
# quadrants of a 32x32 atlas
Q_TL = uv(0, 0, 16, 16)
Q_TR = uv(16, 0, 32, 16)
Q_BL = uv(0, 16, 16, 32)
Q_BR = uv(16, 16, 32, 32)

DISPLAY = {
    "gui": {"rotation": [30, 225, 0], "translation": [0, 0, 0], "scale": [0.625, 0.625, 0.625]},
    "ground": {"rotation": [0, 0, 0], "translation": [0, 3, 0], "scale": [0.25, 0.25, 0.25]},
    "fixed": {"rotation": [0, 0, 0], "translation": [0, 0, 0], "scale": [0.5, 0.5, 0.5]},
    "thirdperson_righthand": {"rotation": [75, 45, 0], "translation": [0, 2.5, 0], "scale": [0.375, 0.375, 0.375]},
    "thirdperson_lefthand": {"rotation": [75, 45, 0], "translation": [0, 2.5, 0], "scale": [0.375, 0.375, 0.375]},
    "firstperson_righthand": {"rotation": [0, 45, 0], "translation": [0, 0, 0], "scale": [0.4, 0.4, 0.4]},
    "firstperson_lefthand": {"rotation": [0, 45, 0], "translation": [0, 0, 0], "scale": [0.4, 0.4, 0.4]},
    "head": {"rotation": [0, 0, 0], "translation": [0, 0, 0], "scale": [1, 1, 1]},
}


def face(tex, u=FULL):
    return {"uv": list(u), "texture": "#" + tex}


def box(frm, to, faces, rot=None, name=None):
    el = {"from": list(frm), "to": list(to), "faces": faces}
    if rot:
        el["rotation"] = {"angle": rot[0], "axis": rot[1], "origin": list(rot[2])}
    return el


def all_faces(tex, u=FULL):
    return {d: face(tex, u) for d in ("north", "south", "east", "west", "up", "down")}


def write_json(path, data):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "w", encoding="utf-8") as f:
        json.dump(data, f, ensure_ascii=False, indent=2)
        f.write("\n")


def item_def(name, model=None):
    write_json(os.path.join(ITEMS, name + ".json"), {
        "model": {"type": "minecraft:model", "model": "frostfront:item/" + (model or name)}
    })


def flat_model(name):
    write_json(os.path.join(MODELS, name + ".json"), {
        "parent": "minecraft:item/generated",
        "textures": {"layer0": "frostfront:item/" + name},
    })


def model(name, textures, elements, credit="FrostFront"):
    write_json(os.path.join(MODELS, name + ".json"), {
        "credit": credit + " — Blockbench Java Block/Item",
        "textures": textures,
        "elements": elements,
        "display": DISPLAY,
    })


# ------------------------------------------------------------------ 3D models

def build_warm_stone():
    t = {"particle": "frostfront:item/warm_stone", "stone": "frostfront:item/warm_stone"}
    els = [
        box([4, 3, 6.4], [12, 13, 9.6], all_faces("stone"), (22.5, "y", [8, 8, 8]), "pebble core"),
        box([5, 4, 5.8], [11, 12, 10.2], all_faces("stone"), (-22.5, "y", [8, 8, 8]), "pebble cross"),
        box([9.5, 8.5, 7], [13, 12, 9.2], all_faces("stone"), (22.5, "y", [11, 10, 8]), "chip"),
    ]
    model("warm_stone", t, els)


def build_live_coal():
    t = {"particle": "frostfront:item/live_coal", "coal": "frostfront:item/live_coal"}
    els = [
        box([4, 4, 6.4], [12, 12, 9.6], all_faces("coal"), (22.5, "y", [8, 8, 8]), "coal chunk"),
        box([8.5, 9.5, 7], [14, 14.5, 10], all_faces("coal"), (-22.5, "y", [11, 12, 8.5]), "upper chunk"),
        box([2.5, 10.5, 6.8], [6.5, 14, 9.2], all_faces("coal"), (22.5, "y", [4.5, 12, 8]), "left chip"),
    ]
    model("live_coal", t, els)


def build_hand_warmer():
    t = {"particle": "frostfront:item/hand_warmer", "brass": "frostfront:item/hand_warmer"}
    front = {"north": face("brass", Q_TL), "south": face("brass", Q_TR),
             "east": face("brass", Q_BL), "west": face("brass", Q_BL),
             "up": face("brass", Q_BR), "down": face("brass", Q_BR)}
    body = box([4, 3, 7], [12, 13, 10], front, None, "brass case")
    brass_plain = all_faces("brass", Q_TR)
    els = [
        body,
        box([5, 13, 8], [6, 15.5, 9], brass_plain, None, "handle post left"),
        box([10, 13, 8], [11, 15.5, 9], brass_plain, None, "handle post right"),
        box([5, 15, 8], [11, 16, 9], all_faces("brass", Q_BL), None, "handle bar"),
    ]
    model("hand_warmer", t, els)


def build_hearth_charm():
    t = {"particle": "frostfront:item/hearth_charm", "gem": "frostfront:item/hearth_charm",
         "bronze": "frostfront:item/hearth_charm"}
    gem_faces = all_faces("gem", Q_TL)
    bronze = all_faces("bronze", Q_TR)
    els = [
        box([6, 4, 8], [10, 12, 10], gem_faces, (45, "y", [8, 8, 9]), "amethyst crystal"),
        box([6.4, 2.4, 7.8], [9.6, 4.2, 10.2], bronze, None, "lower bezel"),
        box([6.4, 11.8, 7.8], [9.6, 13.4, 10.2], bronze, None, "upper bezel"),
        box([4.9, 6.5, 8.3], [6.1, 9.5, 9.7], bronze, None, "prong left"),
        box([9.9, 6.5, 8.3], [11.1, 9.5, 9.7], bronze, None, "prong right"),
        box([7.2, 13.4, 8.4], [8.8, 14.0, 9.6], bronze, None, "bail"),
        box([7.1, 14.0, 8.4], [7.7, 15.6, 9.6], bronze, None, "ring left"),
        box([8.3, 14.0, 8.4], [8.9, 15.6, 9.6], bronze, None, "ring right"),
        box([7.1, 15.0, 8.4], [8.9, 15.6, 9.6], bronze, None, "ring top"),
    ]
    model("hearth_charm", t, els)


def build_thaw_scroll():
    t = {"particle": "frostfront:item/thaw_scroll", "paper": "frostfront:item/thaw_scroll",
         "wood": "frostfront:item/thaw_scroll", "ribbon": "frostfront:item/thaw_scroll"}
    paper = all_faces("paper", Q_TL)
    wood = all_faces("wood", Q_TR)
    ribbon = all_faces("ribbon", Q_BL)
    els = [
        box([6.4, 2, 7.6], [9.6, 14, 8.4], paper, None, "scroll roll a"),
        box([7.6, 2, 6.4], [8.4, 14, 9.6], paper, None, "scroll roll b"),
        box([6.2, 14, 7.2], [9.8, 15.6, 8.8], wood, None, "rod top"),
        box([6.2, 0.4, 7.2], [9.8, 2, 8.8], wood, None, "rod bottom"),
        box([6.1, 7, 6.1], [9.9, 9.2, 9.9], ribbon, None, "ribbon band"),
    ]
    model("thaw_scroll", t, els)


def build_thermometer():
    t = {"particle": "frostfront:item/thermometer", "plate": "frostfront:item/thermometer",
         "brass": "frostfront:item/thermometer", "mercury": "frostfront:item/thermometer"}
    plate = {"north": face("plate", Q_TL), "south": face("brass", Q_TR),
             "east": face("brass", Q_TR), "west": face("brass", Q_TR),
             "up": face("brass", Q_TR), "down": face("brass", Q_TR)}
    brass = all_faces("brass", Q_TR)
    mercury = all_faces("mercury", Q_BL)
    els = [
        box([5.4, 2, 8.6], [10.6, 15, 9.6], plate, None, "wooden plate"),
        box([5.1, 2, 8.3], [5.8, 15, 9.3], brass, None, "frame left"),
        box([10.2, 2, 8.3], [10.9, 15, 9.3], brass, None, "frame right"),
        box([5.1, 14.6, 8.3], [10.9, 15.4, 9.3], brass, None, "frame top"),
        box([5.1, 1.6, 8.3], [10.9, 2.4, 9.3], brass, None, "frame bottom"),
        box([7.6, 4.2, 7.6], [8.4, 12.5, 8.6], mercury, None, "mercury column"),
        box([6.9, 1.4, 7.4], [9.1, 4.2, 8.7], mercury, None, "bulb"),
        box([7.4, 15.4, 8.6], [8.6, 16, 9.6], brass, None, "hanging lug"),
    ]
    model("thermometer", t, els)


# ------------------------------------------------------------------ main

FLAT_ITEMS = [
    # armour pieces and 2D custom items already referenced by the plugin
    "quilted_helmet", "quilted_chestplate", "quilted_leggings", "quilted_boots",
    "fur_helmet", "fur_chestplate", "fur_leggings", "fur_boots",
    "flame_helmet", "flame_chestplate", "flame_leggings", "flame_boots",
    "fur_hide", "wool_padding", "fabric", "flax", "cotton_grass", "thyme", "tea",
    "barometer", "bag", "single_elytra",
]
THREE_D = ["warm_stone", "live_coal", "hand_warmer", "hearth_charm", "thaw_scroll", "thermometer"]


def main():
    for name in FLAT_ITEMS:
        item_def(name)
        flat_model(name)
    for name in THREE_D:
        item_def(name)
    build_warm_stone()
    build_live_coal()
    build_hand_warmer()
    build_hearth_charm()
    build_thaw_scroll()
    build_thermometer()
    print("models written to", MODELS)


if __name__ == "__main__":
    main()
