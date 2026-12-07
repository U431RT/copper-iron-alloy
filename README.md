# 铜铁合金 / Copper-Iron Alloy — Minecraft 1.21.1 / NeoForge 21.1

这是 [copper-iron-alloy](https://github.com/U431RT/copper-iron-alloy) 的 **1.21.1 移植分支**。
`main` 分支对应原始的 Minecraft 26.1.2 / NeoForge 26.1.2.78；本分支只维护 1.21.1。

模组内容与 main 一致：铜铁合金属、工具、护甲、桶、合金方块族、钢金系列、改性白钻系列、钢金砧。

## 1.0.9 修复

- **补上「铁铜合金块 → 9 铁铜合金锭」的逆向配方**（`iron_copper_alloy_ingot_from_block`）。
  之前只有钢金块、改性白钻块有逆向配方，铁铜合金块漏了。

## 1.0.8 更新

### 材料替代（可选配置）

`config/copper_iron_alloy-common.toml` 新增 `[substitution]` 段，把本模组的锭注入通用材料标签，
让别的模组（沉浸式工程的钢、Create 的黄铜、青铜等）能把它当对应材料用：

| 配置项 | 默认 | 效果 |
|---|---|---|
| `alloy_as_copper_alloy` | **开** | 铁铜合金锭 → `c:ingots/brass`、`c:ingots/bronze` |
| `alloy_as_iron` | 关 | 铁铜合金锭 → `c:ingots/iron` |
| `steel_gold_as_steel` | **开** | 钢金合金锭 → `c:ingots/steel` |
| `steel_gold_as_gold` | 关 | 钢金合金锭 → `c:ingots/gold` |

实现方式：NeoForge 21.1 的**标签文件不支持 `neoforge:conditions`**（条件只对配方 / 战利品表 / 进度 /
注册表数据生效），所以 jar 内随带四个迷你数据包 `packs/{copper_alloy,iron,steel,gold}`，
由 `OptionalTags` 监听 `AddPackFindersEvent` 按配置决定挂哪几个。**改配置需要重启游戏**才生效。

### 构建

`build.ps1` 需要 PowerShell 7（用了 `-Encoding utf8NoBOM`）。只有 PowerShell 5.1 的机器用：

```bash
bash build-bash.sh
```

两者流程完全一致（先编译 `tools/CompileAccess.java` 生成 `compile-access.jar` 补足编译期访问标志，
再用 `javac --release 21` 直接编译，最后打包资源），版本号从 `neoforge.mods.toml` 读取。


## 版本对应

| 项 | 版本 |
|---|---|
| Minecraft | 1.21.1 |
| NeoForge | 21.1.250（`mods.toml` 只要求 `[21.1.0,)`，21.1.x 全系可跑） |
| Java | 21 |
| 构建产物 | `build/copper_iron_alloy-1.0.0+mc1.21.1.jar` |

## 构建

不依赖 Gradle，直接 `javac` 对着实例里的 `libraries` 和客户端 jar 编译：

```bash
bash build.sh
```

脚本里的 `MC` 变量指向本地整合包目录，按需改；它会把 classpath 从
`<MC>/libraries/**/*.jar` + 版本 jar 收齐，用 `--release 21` 编译后打包，
最后把 jar 复制到 `<MC>/mods/`。

## 与 26.1.2 版的 API 差异（移植时踩过的坑）

| 26.x | 1.21.1 |
|---|---|
| `net.minecraft.resources.Identifier` | `ResourceLocation` |
| `ToolMaterial` | `Tier` 接口（本模组内 `SimpleTier` record 实现） |
| `Properties.sword()/pickaxe()/humanoidArmor()` | 构造对应 `Item` 子类 + `p.attributes(createAttributes(...))` |
| `equipment.ArmorMaterial` / `EquipmentAsset` | 注册进 `ARMOR_MATERIAL` 注册表 + `ArmorMaterial.Layer` + `ArmorItem` |
| `Consumables.MILK_BUCKET` | 自写 `AlloyMilkBucketItem`（喝 / 清效果 / 还空桶） |
| `InteractionResult.heldItemTransformedTo` | `setItemInHand` + `sidedSuccess` |
| `CauldronInteractions.EMPTY.put` | `CauldronInteraction.EMPTY.map().put`，返回 `ItemInteractionResult` |
| `BlockBehaviour.Properties.noCollision()` | `noCollission()` |
| `CreativeModeTab.builder()` | `builder(CreativeModeTab.Row.TOP, 0)` |
| `SoundType.IRON` | `SoundType.METAL` |
| `assets/<ns>/items/*.json`（物品模型定义） | 不需要，删掉；1.21.1 只认 `models/item/*.json` |
| `assets/<ns>/equipment/*.json` + `textures/entity/equipment/*` | `textures/models/armor/<name>_layer_1.png` / `_layer_2.png` |
| `minecraft:block/template_bars_*`、`template_chain`、`template_lightning_rod` | 1.21.1 没有这些模板，改成内联原版完整模型 |

为了让 `new` 能调用这些 1.21.1 里 `protected` 的构造器，额外加了几个空壳子类：
`AlloyStairBlock`、`AlloyGrateBlock`、`AlloyBarsBlock`、`AlloyDoorBlock`、
`AlloyTrapdoorBlock`、`WhiteTorchBlock`、`WhiteWallTorchBlock`。没有改动任何行为。

## 两处与 main 不同的实现细节

1. **没有注册自己的 MenuType**。1.21.1 的 `MenuScreens.ScreenConstructor` 是包私有接口，
   而纯 javac 编译时用到的是未打补丁的原版类，`RegisterMenuScreensEvent.register` 过不了编译。
   现在服务端仍然是 `SteelGoldAnvilMenu`（半价 / 免费改名 / 额外 10% 修理都保留），
   客户端界面复用原版铁砧的 `ANVIL` 菜单类型——铁砧逻辑本来就跑在服务端。
2. `SteelGoldArmorItem.makesPiglinsNeutral` 保留实现但去掉了 `@Override`
   （编译期 `Item` 还没被 NeoForge 织入 `IItemExtension`，运行期正常生效）。

## 必须带 `pack.mcmeta`

`src/main/resources/pack.mcmeta` 不能删。1.21.1 的 NeoForge 会为每个模组建一个资源包，
读不到根目录的 `pack.mcmeta` 时会走 `ResourcePackLoader` 的「坏资源包」警告分支，
而那条分支用的翻译键是 `fml.modloading.brokenresources`，`ModLoadingIssue` 只接受
`fml.modloadingissue.` 前缀，于是直接抛 `IllegalArgumentException`：

```
CreateWorldScreen.openFresh -> WorldLoader.load -> PackRepository.reload -> ResourcePackLoader.packFinder
java.lang.IllegalArgumentException: When using FML translation keys, only use fml.modloadingissue. keys ...
```

表现就是**一点「创建新的世界」就崩**。21.1.139 / 186 / 219 / 244 / 250 / 267 全都有这个键，
所以升级 NeoForge 修不了，只能保证模组自带 `pack.mcmeta`。

## 铜桶行为

耐久 64 点，**只有倒出岩浆**才扣 1 点；舀入（水/岩浆/细雪）、倒水、倒细雪、挤奶都不扣。
耐久耗尽时播 `ITEM_BREAK` 并整只桶消失。想调手感改 `AlloyBucketItem.MAX_DAMAGE`
并同步 `CopperIronAlloy` 里四条注册线的 `durability(...)`。

## 许可

MIT，见 `LICENSE`。
