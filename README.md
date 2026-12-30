# MasterForge

MasterForge 是一个受 [Tinkers’ Construct](https://github.com/SlimeKnights/TinkersConstruct) 启发的 Minecraft 模组。工具、武器和盔甲都由部件组装而成，每个部件可以选用不同的材料。你可以在部件加工台上做出木柄、石镐头和绑定结，拿到装配台上拼成一把镐。等有了冶炼炉，再给它换个金属镐头。工具用坏了可以修，想要精准采集也可以直接在锻造台上强化。

## 文档

初次进入世界时会收到一本《工坊指南》。点书里的物品就能查配方。仓库里的[图文指南](docs/workshop.md)介绍了工具装配、浇铸和强化。

有关自定义材料、冶炼配方和资源包的说明，见[开发与配置](docs/workshop.md#开发与配置)。

## 工坊界面、护甲试穿和装备栏

工具锻造台、工具装配台、模板台和部件加工台共用[可按键导航的选择网格](docs/workshop.md#复用选择网格)。工具列表最多显示四行，模板列表最多显示八行。选项较多时可用滚轮或拖动滚动条浏览。方向键逐格移动焦点，在顶行按 ↑ 或底行按 ↓ 可切换到相邻页。Page Up 和 Page Down 可直接翻页。按 Enter 或空格确认配方。编辑工具名称时，方向键不会翻页。右侧属性栏按实际组成展示工具和护甲的部件图标，悬停可查看部件的物品提示。在工具列表、试穿模型和右侧属性栏上滚动时，只操作鼠标所在的区域。空槽中的部件虚影直接使用 `textures/item/parts/` 下对应的基础贴图，按 50% 不透明度显示。

选择头盔、胸甲、护腿或靴子的装配页后，左侧会按当前皮肤显示试穿模型。在模型上滚动鼠标滚轮可以旋转视角。尚未放入的部件暂用铁材质显示，配齐后切换为实际产物。试穿不会替换玩家身上的装备。

维修和强化时，放入护甲即可查看原件。配方有效时，左侧并排显示原件和成品，鼠标滚轮会同时旋转两个模型。撤下材料后恢复单件预览，取走护甲后关闭预览。只有改变穿戴模型的强化才会改变外观。

模板台、部件加工台、模板箱、部件箱、合成站、工具锻造台和装配台与冶炼炉共用 `textures/gui/widgets.png` 的九宫格面板、按钮和物品槽。工坊专用精灵的源文件为 [forge_widgets.aseprite](art/forge_widgets.aseprite)，导出至 `textures/gui/forge_widgets.png`。

带玩家背包的工坊、储物和冶炼界面在快捷栏下方提供头盔、胸甲、护腿、靴子和副手槽。可直接拖放物品，也可按住 Shift 点击背包中的护甲或盾牌装备到对应的空槽，或点击装备槽将物品收回背包。要把护甲送到维修槽，可以直接拖入。

## 工具和护甲定义

19 种工具和 4 件护甲的定义位于 [tool_definition](src/main/resources/data/masterforge/masterforge/tool_definition)。把 [pickaxe.json](src/main/resources/data/masterforge/masterforge/tool_definition/pickaxe.json) 复制到数据包的 `data/masterforge/masterforge/tool_definition/pickaxe.json`，修改后重新打开世界或重启服务器。服务器会把定义同步给客户端。数据包能修改已有工具和护甲，新增物品类型和专用操作仍需代码注册。

- 工具的 `parts` 定义 2～4 个输入。顺序对应手柄、工作头、附加件、第四部件，重复的部件按放入的槽位顺序分配材料。`item` 填部件 ID，`x`、`y` 为工位坐标。
- `primary` 决定材料的主部件特性，第二个输入必须是主部件。`repair` 指定可用于维修的材料来源。`scale` 是工作头数值的相对权重，例如[锤](src/main/resources/data/masterforge/masterforge/tool_definition/hammer.json)的锤头与两块大板为 2∶1∶1。`attack: false` 可让某个加权部件不参与攻击伤害计算。
- `base_stats` 控制攻击加值和攻速，`multipliers` 控制伤害、耐久和采掘速度倍率。`modifier_slots` 指定强化槽和能力槽。可选的 `traits` 将特性 ID 映射到初始等级，例如[劈刀](src/main/resources/data/masterforge/masterforge/tool_definition/cleaver.json)自带斩首 II。
- `requires_forge` 限制锻造台组装。`mineable` 列出有效方块标签，`mining_depth` 为 0 时默认单方块采掘，正值启用 3×3 范围并指定深度。`melee` 控制近战掠夺效果。弓弩、弹药等仍有专用计算规则。

## 护甲组装

以 [头盔定义](src/main/resources/data/masterforge/masterforge/tool_definition/forged_helmet.json) 为例，数据包应覆盖 `data/masterforge/masterforge/tool_definition/forged_helmet.json`。胸甲、护腿和靴子的文件名分别为 `forged_chestplate.json`、`forged_leggings.json` 和 `forged_boots.json`。

- `parts` 必须包含该部位的基底、镶板和夹板各一个。基底必须为主部件，至少一个部件要允许维修。列表顺序决定工位和详情中的部件顺序，调整顺序不会改变已保存的材料。
- `scale` 分别缩放部件的数值贡献。护甲的 `base_stats` 和 `multipliers` 包含耐久 `durability`、护甲值 `armor`、韧性 `toughness` 和击退抗性 `knockback_resistance`。先将材料贡献与基础值相加，再应用倍率和强化。默认基础值为 0，倍率为 1。
- `requires_forge`、`modifier_slots`、`traits` 与工具通用。默认可在装配台组装，有 3 个强化槽和 1 个能力槽。
- 普通提示显示材料特性。按住 Shift 查看着色的完整部件名和槽位，启用高级提示时也会显示部件。

每件护甲用对应部位的基底、护甲镶板（`armor_plating`，3 份）和护甲夹板（`armor_trim`，1 份）各一个。三个部件可选不同材料。重铸时再放入同部位的旧护甲，保留磨损比例和强化。

| 部位 | 基底 ID | 基底用量 | 整件用量 |
| --- | --- | ---: | ---: |
| 头盔 | `helmet_core` | 4 | 8 |
| 胸甲 | `chestplate_core` | 6 | 10 |
| 护腿 | `leggings_core` | 5 | 9 |
| 靴子 | `boots_core` | 4 | 8 |

**升级提示**　旧通用基底、对应模板和铸模不迁移。原护板和衬层分别对应镶板和夹板，已组装的护甲保留原部位。旧数据包需将材料白名单和特性中的 `masterforge:armor_core` 改为所支持的具体基底 ID。

## 部件与材料

材料图鉴中，材料名右侧的箭头可循环切换近战、远程和盔甲，切换材料时保留当前分类。

弓和弩的弓臂要求材料能弯曲并回弹。石头、燧石、黑曜石、海晶石、下界岩、末地石、生铁、纸和海绵不能制作弓臂，仍可用于弓把。材料 JSON 顶层的 `parts` 包含 `masterforge:bow_limb` 时才可制作弓臂。旧弓仍可使用，旧版不合适的散件不能再装配或替换。

普通弓在工具装配台用两个弓臂、一根弓弦和一个弓把（`bow_grip`）组装。两个弓臂可以用不同材料，耐久度、拉弓速度、初速度和精确度取平均，再应用弓把的耐久和精确度加成。弓把决定基础近战伤害。旧弓的第三槽仍是弓弦，缺少第四槽时没有弓把加成。弩的装配方式保持不变。

数据包的 `tool_material` 可添加以下 `part_stats` 对象。示例采用铁的数值，比例字段用小数表示，盔甲数组依次对应头盔、胸甲、护腿和靴子。

```json
{
  "part_stats": {
    "handle_damage": 0, "handle_attack_speed": 0, "handle_mining_speed": 0,
    "limb_durability": 250, "draw_speed": -0.2, "velocity": 0.1,
    "limb_accuracy": 0, "limb_damage": 0,
    "grip_durability": 0.1, "grip_accuracy": 0, "grip_damage": 2,
    "core_durability": [120, 195, 180, 150], "core_armor": [1, 4, 3, 1],
    "core_toughness": 0, "core_resistance": 0, "trim_durability": 0.05
  },
  "armor": {
    "plating_durability": 30, "plating_armor": 1, "plating_toughness": 0,
    "trim_durability": 15, "trim_knockback_resistance": 0
  }
}
```

顶端沿用材料根字段，手柄耐久倍率 `handle_multiplier` 填 1.1 表示增加 10%。基底耐久加上 `armor.plating_durability` 和 `armor.trim_durability`，再乘以 `armor.core_multiplier`（默认 1）和 `1 + part_stats.trim_durability`。例如全铁胸甲的耐久为 (195 + 30 + 15) × 1.05 = 252，护甲值为 4 + 1 = 5。韧性由三个部件相加，击退抗性来自基底和夹板。缺少基底数组的旧材料仍使用旧版计算。

### 材料可制作的部件

材料 JSON 顶层的 `parts` 是可制作部件的完整列表，只接受具体部件 ID。下面的材料只可制作斧头和护甲镶板。磁性只在斧头上生效。

```json
{
  "ingredient": "minecraft:clay_ball",
  "color": 9868950,
  "head_durability": 50,
  "speed": 2,
  "attack": 1,
  "parts": ["masterforge:axe_head", "masterforge:armor_plating"],
  "traits": [
    { "id": "masterforge:magnetic", "parts": ["masterforge:axe_head"] }
  ]
}
```

`base` 可省略。填写内置材料名（例如 `"iron"`）时，未指定的采掘等级、弓臂的拉弓速度、射速和伤害，以及缺省的 `projectile` 会沿用该材料的值。没有 `base` 时，默认采掘等级为木级。旧数据包未写顶层 `parts` 时仍可沿用基础材料的部件范围和旧的 `bow_limb` 开关。写了 `parts` 后只按列表判断，空列表禁止制作所有部件。需要修补套件或碎片时也要列出 `masterforge:repair_kit` 或 `masterforge:shard`。`legacy_parts` 仅为内置材料保留旧物品 ID，不授予制作资格。

### 材料特性的生效部位

材料特性的 `traits[].parts` 使用带命名空间的部位 ID。可指定通用位置 `masterforge:head`、`masterforge:handle`、`masterforge:binding`、`masterforge:fourth`、`masterforge:extra` 和 `masterforge:all`，也可指定具体部件，如 `masterforge:axe_head`、`masterforge:arrow_shaft`、`masterforge:bow_limb`、`masterforge:bowstring`、`masterforge:bow_grip`、`masterforge:helmet_core`、`masterforge:armor_plating` 或 `masterforge:armor_trim`。旧数据中省略命名空间的部位仍按 `masterforge` 读取。

`masterforge:primary` 匹配工具的所有工作头和护甲基底，包括同一工具上的多个工作头。`masterforge:non_head` 匹配其余部件。下面的示例让每个部件默认提供 3 级磁性，但箭杆只提供 1 级。

```json
{
  "traits": [
    { "id": "masterforge:magnetic", "parts": ["masterforge:all"], "level": 3 },
    { "id": "masterforge:magnetic", "parts": ["masterforge:arrow_shaft"], "level": 1 }
  ]
}
```

内置材料和扩展材料共用 [tool_material 数据包注册表](src/main/resources/data/masterforge/masterforge/tool_material)。要调整铁的属性，可复制 [iron.json](src/main/resources/data/masterforge/masterforge/tool_material/iron.json) 到数据包同路径，保留原 ID。重新打开世界或重启服务器后生效。原有物品 ID 保持不变。材料自带的特性由 `traits` 指定，`base` 不再隐式赋予特性。顶层 `harvest_level` 支持 `wood`、`stone`、`iron`、`diamond`、`netherite`。箭杆和箭羽可在 `projectile` 中设置 `shaft_multiplier`、`bonus_rounds`、`accuracy`、`fletching_multiplier`。

## 工坊指南和强化

客户端和服务端都需要安装 DiversityCore 0.3.6 或更高的兼容版本。玩家首次进入时会收到工坊指南（masterforge:workshop_guide），也可以用书和水泥合成。右键打开，搜索、收藏、内嵌配方和阅读记录由 DiversityCore 提供。修改静态书页后运行 `node development/guide.cjs` 更新手册。强化配方由服务器同步，无需重新生成书页。

手册的「强化一览」自动列出已加载配方的强化。左侧选中强化，右侧直接显示效果和配方。将鼠标悬停在配方上可暂停轮播并查看物品提示。

数据包可覆盖 [强化配方](src/main/resources/data/masterforge/recipe/modifiers)。例如将 [急速](src/main/resources/data/masterforge/recipe/modifiers/haste.json) 放入数据包的 `data/masterforge/recipe/modifiers/haste.json`，修改后执行 `/reload`。每种强化使用一份 `masterforge:modifier` 配方，替代材料写在同一份文件中。手册按强化轮播装备、材料和成品。JEI 按材料组合分条显示，每条只轮播适用装备和对应成品。压印的部件随工具同步变化，其他材料保持固定。

| 字段 | 含义 |
| --- | --- |
| `result` | 已注册的强化特性 ID，或特殊操作 `masterforge:embossment`、`masterforge:fortify` |
| `targets` | 装备物品标签列表，匹配任一标签即可。例如 `["#masterforge:modifiable/mining"]`。工具和护甲的分类见 [modifiable](src/main/resources/data/masterforge/tags/item/modifiable) |
| `variants` | 每组 `inputs` 是无序材料列表，每格消耗一件。内置配方优先直接引用 `c:` 和 `minecraft:` 物品标签，其余使用 [MSF 材料标签](src/main/resources/data/masterforge/tags/item/modifier_materials)，也可使用原版配方接受的物品 ID 或候选列表。整组提供 `points` 点进度 |
| `max_level`、`per_level` | 等级上限、首级进度。默认每级所需进度相同，开始投入即计入该级 |
| `increment`、`require_full` | 每级比上一级多需的进度，默认 0。后者为 true 时填满才升级，见 [幸运](src/main/resources/data/masterforge/recipe/modifiers/luck.json) |
| `slot`、`slot_count`、`once` | 槽位类型为 `upgrade`、`ability` 或 `none`。默认每级扣 1 个，`once` 为 true 时仅首次扣除 |

[压印](src/main/resources/data/masterforge/recipe/modifiers/embossment.json)和[采掘等级强化](src/main/resources/data/masterforge/recipe/modifiers/fortify.json)额外需要匹配的工具部件或修补套件。`part` 指定可用部件的物品标签，`inputs` 列出其余材料。工位还会检查工具结构和实际部件材料。这两种操作使用单个部件记录，等级、每级进度和每次进度均为 1。

例如急速直接使用 `#c:dusts/redstone`。在数据包的 `data/c/tags/item/dusts/redstone.json` 中写入 `{"replace":false,"values":["example:charged_dust"]}`，所有使用该标签的配方都会接受此物品。若只想扩展急速，可新建 `data/example/tags/item/haste_dusts.json`，写入 `{"values":["#c:dusts/redstone","example:charged_dust"]}`，再将急速配方中的红石粉改为 `#example:haste_dusts`。修改共享的装备标签会影响所有引用它的配方。如果只想改一种强化，可给它的 `targets` 指定独立标签。装备仍需支持 MSF 的模块化工具或护甲组件。

选择锻造台左上角的修理与强化模式，把装备放在金框中央，材料放在周围。强化槽和能力槽分别计数，扩槽时无需空槽。

| 每次使用 | 效果 | 每件装备上限 |
| --- | --- | --- |
| 回响碎片 ×1 | 强化槽 +1 | 2 次 |
| 龙息 ×1 | 能力槽 +1 | 1 次 |
| 海洋之心 ×1 | 主手持有工具或穿戴盔甲时在水下呼吸，占一个能力槽 | 1 次 |

## 装备图标与材料配色

编辑 `art/parts.aseprite`，用 `art/parts_mapping.csv` 指定每个 16×16 格的输出路径。左上角对应 CSV 的第一行第一列，空单元格保留原位置。路径相对于 `src/main/resources/assets/masterforge/textures/item/`，例如 `sword/blade` 或 `parts/small_blade`。在项目根目录运行以下命令。

```powershell
./generate-textures.ps1
```

脚本自动查找 Aseprite，按 CSV 导出图集，跳过空单元格和全透明图块。若已安装 Node.js，还会校验物品模型。默认执行 Gradle 的 `processResources`，已启动的客户端按 F3+T 重载即可。仅导出和校验时传入 `-SkipRefresh`。若未找到 Aseprite，可传入 `-AsepritePath "D:\Apps\Aseprite.exe"` 或设置环境变量 `ASEPRITE_PATH`。

直接运行 `aseprite -b art/parts.aseprite --script art/export.lua` 时，可在 `--script` 前加 `--script-param output=build/preview` 试导出，或加 `--script-param empty=write` 用透明图块清空已有 PNG。

工具、护甲和部件以灰度选择五档颜色。依次用 `#000000`、`#404040`、`#808080`、`#BFBFBF`、`#FFFFFF` 表示深阴影、浅阴影、本色、高光和亮边，透明处不绘制。资源包可以覆盖 `assets/masterforge/armory/materials/*.json`。设置 `"hue_shift": true` 后，暖色阴影向红偏移，冷色阴影向蓝偏移，高光略偏暖。

工具的背包和手持视图共用同一套图层，保留原版物品厚度。内置材料和数据包材料共用 `textures/item/parts/` 的灰度部件。只有新增图层或改变部件对应关系才需要编辑 `art/models.cjs` 并执行 `node art/models.cjs`。用 `node art/models.cjs --check` 和 `node development/armory/check.cjs` 校验模型与贴图。

护甲图标的分层源文件在 `art/armor/<部位>.aseprite`。用 Aseprite MCP 的 `export_layers` 导出到 `textures/item/{helmet,chestplate,leggings,boots}/`，开启 `include_hidden` 以包含损坏图层。完整图标叠加 `core.png`、`plate.png` 和 `trim.png`，损坏时仅把基底替换成 `broken_core.png`。保留本地 `art/output` 原图时可运行 `node development/armory/check.cjs --compare-armor` 逐像素校验。

穿戴贴图改编自 Emendatus Enigmatica 的两组五阶明暗蒙版。在项目根目录运行 `aseprite -b --script development/armory/worn.lua`，可从 `development/armory/emendatusenigmatica/` 重新生成成人、护腿（64×32）和幼体（64×64）贴图以及 `equipment/forged_armor.json`。贴图路径 `forged/<部件>/<色阶>` 标识材料和明暗，跳过空蒙版。编号 0 到 4 对应原图的 04 到 00。护甲物品和穿戴模型共用工具的五阶调色板，基底、镶板和夹板分别读取对应材料的阴影、本色、高光和亮边。材料的 `hue_shift` 设置和动态高光对两种视图都生效。

旧的固定材质部件、手持几何模型和 `item/overlays` 不随新版 JAR 分发。

### 切换外观

把 `MasterForge-Classic-32x.zip` 和 `MasterForge-Bright-16x.zip` 放入客户端的 `resourcepacks` 目录，保留 ZIP 格式。在「选项 → 资源包」中启用其中一份并点击「完成」。若同时启用，两包中位置较高的生效。关闭两份后使用内置明亮版。需要配套支持切换的 MasterForge 客户端。两套外观共用装备、配方与存档数据。

| 资源包 | 特点 |
| --- | --- |
| Classic 32x | 保留返工前的灰度细纹、深色材质、立体背包视角和穿戴展开图 |
| Bright 16x | 物品图标正面显示，采用高亮材料色和最多 16 色的调色板 |

使用 JDK 25 和 Node.js 24，在项目根目录运行 `node development/armory/packs.cjs`，生成两份 `build/distributions/MasterForge-*.zip`。经典版在临时目录生成，使用 `development/armory/classic/` 保存的原始单品及共用图集，不覆盖主资源目录。

在准备好 Armory-Lab 测试世界后，将两份 ZIP 复制到 `build/foundry-smoke/client/resourcepacks/`，执行 `./gradlew -I tests/foundry/smoke.gradle -ParmoryGallery -PpackGallery -PtestJade runClient`。测试依次加载经典版、明亮版并恢复原选择，核对着色、缓存重载与远距离模型。最后运行 `node development/armory/check-gallery.cjs` 检查默认明亮版实机截图色数。

## 运行与开发环境

| 项目 | 版本 |
| --- | --- |
| MasterForge | 0.56.0 |
| Minecraft | 26.3 |
| NeoForge | 26.3.0.103 或更高的兼容版本 |
| Java | 25 |
| 模组 ID | `masterforge` |

## 构建

在仓库根目录运行以下命令。Windows 上可用 `gradlew.bat`。

```sh
./gradlew build
```

构建产物位于 build/libs/。开发时使用 libs/diversitycore-0.3.6.jar，发布包不内嵌依赖。

- `src/main/java/` 包含模组逻辑。
- `src/main/resources/` 包含贴图、模型、语言文件和游戏数据。
- `development/` 包含部件和盔甲的贴图生成脚本。

## 冶炼与浇铸自动化

- 浇铸口基础流速为 12 mB/t。相邻水平面放铜块可升至 24 mB/t，放金块可升至 48 mB/t。
- 浇铸台或浇铸盆的相邻水平面放浮冰或蓝冰，每块分别额外推进 2 或 4 个冷却刻。冷却完成后，下方漏斗可取走成品，留在台上的可复用铸模可继续浇铸。
- Shift 左键点击背包物品可填充整座冶炼炉的空槽，包括当前界面未显示的格子。槽边的红色进度条提示缺少可用燃料或温度不足。烈焰血的冶炼速度为岩浆的 1.5 倍，默认优先使用更高温的燃料。
- 冶炼配方通过 `c:dusts/<金属>`、`c:ores/<金属>`、`c:raw_materials/<金属>` 等通用标签兼容其他模组。新增锇、铅、银、镍、锌和钢的熔液，可用锭铸模浇铸。锇与钢分别需要至少 1500 K 和 1450 K。
- 手持流体容器右击排液口或焦黑储罐可存取流体。带液容器优先注入，空容器取液，单次转移量取决于实际容量。Jade 可在排液口显示所连冶炼炉的流体和容量。
- 可重复使用的铸模可堆叠 64 个，黏土铸模可堆叠 16 个。浇铸台一次使用一个铸模，熔液只在型腔里上升。
- 自动化每格放入一件。旧世界中已排队的物品会保留。存档按已占用格子写入索引，首次加载旧格式时自动扫描。
- 左键选中排液金属，右键在排液顺序、数量、名称和液面视图间循环。滚轮浏览列表，双击返回液面。悬停时按 Shift 查看金属块、锭、粒和剩余毫桶数。手持未满容器时，按住 Shift 右击排液口可继续取液。

### 熔点数据包

每条定义放在 `data/<namespace>/masterforge/melting_point/<name>.json`，温度范围为 1–10000 K。修改后重新打开世界或重启服务器。要替换内置铁的熔点，请在数据包中覆盖 `data/masterforge/masterforge/melting_point/iron.json`。

```json
{ "fluid": "masterforge:molten_iron", "temperature": 769 }
```

流体标签可写为 `{"tag":"c:molten_iron","temperature":769}`，也支持燃料定义使用的 `"fluid": "#c:molten_iron"` 写法。标签必须存在。

熔化配方显式指定的 `temperature` 优先，其次依次使用具体流体、流体标签、流体注册温度。同级按定义 ID 字典序取第一条。显式设为 0 时沿用固定 `time`，省略温度则按熔点和产量计算时间。默认浇铸冷却也使用材料熔点。燃料供热温度由燃料定义独立控制。

### 燃料与跨模组配置

点击控制器的循环按钮可切换当前可用的燃料或电力。相同流体的储罐合并显示。每座炉子单独保存选择和各燃料的剩余加热时间。所选燃料温度不足时，高温配方暂停；所选燃料耗尽后自动使用其他可用热源。

流体燃料由数据包定义，每个文件放在 `data/<namespace>/masterforge/fuel/<name>.json`。旧配置 `extraFuels` 已移除，请将自定义燃料逐条迁移。修改燃料定义后重新打开世界或重启服务器。

```json
{
  "fluid": "#c:blazing_blood",
  "temperature": 1800,
  "amount": 50,
  "duration": 400
}
```

- `fluid` 可写具体流体 ID（如 `minecraft:lava`）或带 `#` 的流体标签。具体流体优先于标签，同类匹配按定义 ID 的字典序取第一项。覆盖内置燃料可使用相同路径的 `masterforge/fuel/lava.json` 或 `masterforge/fuel/blazing_blood.json`。
- `temperature` 为温度（1–10000 K），决定可熔炼材料和速度。`amount` 为单罐每次消耗量（1–4000 mB，默认 50）。`duration` 为每次供热的有效游戏刻数（1–1000000，默认 400）。焦黑熔炉每 4 刻加热一次，按周期向上取整。
- 在 JEI 中查看流体或桶的用途，或查看冶炼炉控制器的“冶炼炉燃料”分类。相同定义的源流体和流动形态合并显示。

浇铸配置 `preferredMetalNamespaces` 按逗号分隔的模组 ID 顺序从通用锭标签选择浇铸产物，未匹配时保留原产物。

### 配方与回归测试

编辑 [金属及形态定义](gradle/foundry.json) 后运行 `./gradlew generateFoundryRecipes`。每种金属依次指定温度和形态列表，每种形态依次指定标签模板和毫桶数。删除定义时同步移除对应的旧配方文件。`./gradlew build` 会检查文件是否一致。新增熔液仍需在 Java 中注册。

- `./gradlew -I tests/part-production.init.gradle runProductionChecks` 检查工具装配、强化、浇铸和大型冶炼炉。
- `./gradlew -I tests/foundry/smoke.gradle runFoundrySmoke` 运行隔离的服务端测试，加 `-PwithoutJei` 可测试无 JEI 环境。
- `./gradlew -I tests/foundry/smoke.gradle -PtestJade runClient` 启动测试客户端，检查铸模贴图和流体译名后自动退出。
- 将一次性测试世界放入 `build/armor-jei/client/saves/ArmorJeiCheck/`，执行 `./gradlew -I tests/foundry/smoke.gradle -ParmorJei runClient`，逐件检查 JEI 护甲列表、组装配方、部件用途、五阶着色和穿戴时各图层的附魔闪光。
- 把 `-ParmorJei` 换为 `-ParmorPreview`，测试客户端会在 `build/armor-jei/client/` 保存实机截图。`armor-preview.png` 中每列顶部依次显示基底、镶板、夹板的材料与配色，下方三行依次为完整护甲、损坏护甲和同材料工具。`armor-glint.png` 并排对比同一套护甲附魔「保护 I」前后的效果。`armor-station.png` 展示锻造台的试穿区和装备槽。`armor-repair.png` 和 `armor-upgrade.png` 分别展示胸甲维修及强化前后的对比。`workshop-*.png` 展示工具装配虚影、模板台、部件加工台、模板箱、部件箱和连接箱子的合成站。`workshop-katana.png` 和 `workshop-part-tooltip.png` 展示武士刀的四个部件及悬停提示。预览使用独立的玩家渲染状态和临时物品，不更改测试角色的装备。
- 测试脚本会加入模拟物品和标签，仅用于测试。正式构建时省略 `-I`。


## 命名空间

模组注册项统一使用 `masterforge` 命名空间。自定义工具材料放在 `data/<pack>/masterforge/tool_material/` 目录下。旧命名空间不再受支持。

## 报告问题

请在 [Issues](https://github.com/WEI-zetao/diversity-MasterForge/issues) 中说明如何复现问题，并附上 Minecraft、NeoForge、MasterForge、DiversityCore 和其他相关模组的版本。

遇到崩溃时，请附上 `logs/latest.log` 和对应的崩溃报告。如果是贴图或界面问题，请附一张截图。

## 许可

项目采用 [MIT 许可证](LICENSE)。第三方素材的许可声明随对应资源保留。

## 金属与数据包材料

每锭金属为 90 mB，每粒 10 mB，每块 810 mB。红石粉单独按 100 mB 计。三锭熔融钴与一锭熔融残骸合成四锭玛玉灵。远古残骸和下界合金碎片各熔出 90 mB 残骸。

充能琥珀金可用一锭金、一锭银与一份红石粉合成，也可用两锭琥珀金与一份红石粉合成。两条配方均产出两锭，分别依赖公共物品标签 `c:ingots/silver` 和 `c:ingots/electrum`。

工具材料的 `traits` 列表使用以下格式。旧版内嵌效果和文本不再支持。

```json
"traits": [
  { "id": "masterforge:energy_capacity", "parts": ["masterforge:head", "masterforge:handle"], "level": 1 }
]
```

`parts` 按部件 ID 或通用位置匹配。等级默认为 1。同一部件上相同 ID 的特性按 JSON 数组顺序匹配，最后一条匹配记录覆盖前面的等级，即使等级更低。设为 0 可在该部位取消特性。不同部件、压印与手动强化的贡献合并后受特性等级上限约束。可在 `traits` 中引用 `TraitRegistry` 注册的强化，例如 `masterforge:haste`。材料自带强化不占槽位，只有手动强化的进度写入 `modifiers` 组件。

工具和护甲每级电容储存 10,000 FE，每点耐久优先扣除 50 FE。可通过 NeoForge 能量接口充电，也可手持装备潜行右键供能方块。重铸后保留的电量不超过新容量。
