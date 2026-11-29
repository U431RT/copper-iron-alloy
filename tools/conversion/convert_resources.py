# -*- coding: utf-8 -*-
"""Convert the 26.1.2 resource pack layout to the 1.21.1 layout."""
import json, os, shutil, sys

sys.stdout.reconfigure(encoding="utf-8", errors="replace")

SRC = r"D:\dshworkshop\copper_iron_alloy\src\main\resources"
DST = r"D:\dshworkshop\copper_iron_alloy_1211\src\main\resources"
NS = "copper_iron_alloy"

if os.path.isdir(DST):
    shutil.rmtree(DST)
shutil.copytree(SRC, DST)

assets = os.path.join(DST, "assets", NS)

# 1) items/ -> 已经没有意义（models/item 才是 1.21.1 的实体） 
items_dir = os.path.join(assets, "items")
if os.path.isdir(items_dir):
    n = len(os.listdir(items_dir))
    shutil.rmtree(items_dir)
    print(f"删除 assets/{NS}/items/  ({n} 个，26.x 的物品模型定义)")

# 2) equipment/ -> 1.21.1 用 ArmorMaterial.Layer，纹理放 textures/models/armor
equip_dir = os.path.join(assets, "equipment")
if os.path.isdir(equip_dir):
    n = len(os.listdir(equip_dir))
    shutil.rmtree(equip_dir)
    print(f"删除 assets/{NS}/equipment/  ({n} 个)")

ent = os.path.join(assets, "textures", "entity")
armor = os.path.join(assets, "textures", "models", "armor")
os.makedirs(armor, exist_ok=True)
for sub, suffix in (("humanoid", "_layer_1"), ("humanoid_leggings", "_layer_2")):
    d = os.path.join(ent, "equipment", sub)
    if not os.path.isdir(d):
        continue
    for f in sorted(os.listdir(d)):
        if not f.endswith(".png"):
            continue
        target = os.path.join(armor, f[:-4] + suffix + ".png")
        shutil.copy2(os.path.join(d, f), target)
        print(f"护甲纹理 {sub}/{f} -> textures/models/armor/{os.path.basename(target)}")
if os.path.isdir(ent):
    shutil.rmtree(ent)
    print("删除 assets/copper_iron_alloy/textures/entity/")

# 3) mods.toml 改成 1.21.1 / NeoForge 21.1 的依赖范围
toml_path = os.path.join(DST, "META-INF", "neoforge.mods.toml")
with open(toml_path, "r", encoding="utf-8") as f:
    toml = f.read()
toml = toml.replace('versionRange = "[26.1.0.1-beta,)"', 'versionRange = "[21.1.0,)"')
toml = toml.replace('versionRange = "[26.1, 26.2)"', 'versionRange = "[1.21.1, 1.22)"')
with open(toml_path, "w", encoding="utf-8", newline="\n") as f:
    f.write(toml)
print("mods.toml 依赖范围已改为 NeoForge [21.1.0,) / Minecraft [1.21.1, 1.22)")

# 4) 报告剩下的目录
print("\n最终资源树:")
for root, dirs, files in os.walk(DST):
    rel = os.path.relpath(root, DST)
    if rel.count(os.sep) <= 3:
        print(f"  {rel}: {len(files)} 文件")
