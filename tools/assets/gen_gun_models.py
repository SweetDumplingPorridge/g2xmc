import json, os

ROOT = r"D:/G2_Depart_Minecraft_Version/src/main/resources/assets/g2xmc"
GUNS = ["pistol_heavy", "shotgun", "smg", "ar", "rf", "lmg", "camera", "revolve"]

MODEL = {
    "parent": "minecraft:item/generated",
    "textures": {"layer0": "g2xmc:item/{id}"},
}
DEFINITION = {
    "model": {"type": "minecraft:model", "model": "g2xmc:item/{id}"},
}

for gun in GUNS:
    model_path = os.path.join(ROOT, "models", "item", gun + ".json")
    def_path = os.path.join(ROOT, "items", gun + ".json")
    with open(model_path, "w", encoding="utf-8", newline="\n") as f:
        json.dump({k: (v.format(id=gun) if isinstance(v, str) else {kk: vv.format(id=gun) for kk, vv in v.items()})
                   for k, v in MODEL.items()}, f, indent=2)
        f.write("\n")
    with open(def_path, "w", encoding="utf-8", newline="\n") as f:
        f.write("{\n  \"model\": {\n    \"type\": \"minecraft:model\",\n    \"model\": \"g2xmc:item/" + gun + "\"\n  }\n}\n")
print("wrote", len(GUNS), "gun models + definitions")
