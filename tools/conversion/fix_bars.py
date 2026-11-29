# -*- coding: utf-8 -*-
"""1.21.1 里 iron_bars_* 是完整模型（没有 template_bars_*），所以把原版模型内联过来；
顺便校验所有 parent / 纹理引用在 1.21.1 里都存在。"""
import json, os, re, sys, zipfile

sys.stdout.reconfigure(encoding="utf-8", errors="replace")

MCJAR = r"D:\GAME\Minecraft 1.21.1\.minecraft\versions\1.21.1-NeoForge_21.1.250\1.21.1-NeoForge_21.1.250.jar"
RES = r"D:\dshworkshop\copper_iron_alloy_1211\src\main\resources"
ASSETS = os.path.join(RES, "assets", "copper_iron_alloy")
TEX = "copper_iron_alloy:block/iron_copper_alloy_bars"

vanilla = zipfile.ZipFile(MCJAR)
vnames = set(vanilla.namelist())

# 1) 用 1.21.1 的原版栏杆模型生成我们的版本
bars = ["post", "post_ends", "cap", "cap_alt", "side", "side_alt"]
for name in bars:
    src = f"assets/minecraft/models/block/iron_bars_{name}.json"
    dst = os.path.join(ASSETS, "models", "block", f"iron_copper_alloy_bars_{name}.json")
    if src not in vnames:
        print(f"  !! 1.21.1 没有 {src}")
        continue
    text = vanilla.read(src).decode("utf-8")
    text = text.replace('"block/iron_bars"', f'"{TEX}"')
    with open(dst, "w", encoding="utf-8", newline="\n") as f:
        f.write(text)
    print(f"  生成 {os.path.basename(dst)}")

# 2) 校验所有 parent / texture
ours = set()
for root, _, files in os.walk(RES):
    for f in files:
        ours.add(os.path.relpath(os.path.join(root, f), RES).replace(os.sep, "/"))

problems = []
for root, _, files in os.walk(os.path.join(ASSETS, "models")):
    for f in files:
        p = os.path.join(root, f)
        d = json.load(open(p, encoding="utf-8"))
        parent = d.get("parent")
        if parent and ":" not in parent:
            parent = "minecraft:" + parent
        if parent:
            if parent.startswith("minecraft:"):
                path = "assets/minecraft/models/" + parent.split(":", 1)[1] + ".json"
                if path not in vnames:
                    problems.append((os.path.basename(p), "parent 缺失", parent))
            else:
                ns, rest = parent.split(":", 1)
                path = f"assets/{ns}/models/{rest}.json"
                if path not in ours:
                    problems.append((os.path.basename(p), "parent 缺失", parent))
        for key, val in (d.get("textures") or {}).items():
            if isinstance(val, str) and ":" in val and not val.startswith("#"):
                ns, rest = val.split(":", 1)
                path = f"assets/{ns}/textures/{rest}.png"
                ok = path in vnames if ns == "minecraft" else path in ours
                if not ok:
                    problems.append((os.path.basename(p), f"纹理缺失({key})", val))

print(f"\n校验问题 {len(problems)} 条")
for x in problems[:20]:
    print("  ", x)
