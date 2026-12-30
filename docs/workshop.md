# 工坊指南

![雪山下的夜间工坊](images/masterforge.webp)

## 第一把镐，手柄用木头

石镐头和石绑定结配上石柄，整把镐有 **465 点耐久**。换成木柄，耐久就到了 **520**。石柄能提高 5% 的挖掘速度，但会降低 10% 的基础耐久。材料目录里可以比较每种手柄的取舍。

把下面三张台子摆成一排，点界面上方的标签就能来回切换。

1. 在**模板台**放入空白模板，分别刻出镐头模板、手柄模板和绑定结模板。
2. 到**部件加工台**，用圆石做镐头和绑定结，用木板做手柄。镐头多做一个，等会儿开炉要用。
3. 在**工具装配台**左侧选镐，照着格子里的半透明图标放好三个部件，取走成品。模板收好，以后还能用。

工具装配台和工具锻造台左侧一次最多显示四行。用方向键逐格选择，按 Enter 或空格确认。在顶行按 ↑ 或底行按 ↓ 才会翻页，也可以直接按 Page Up 或 Page Down，或用滚轮和滚动条浏览。把鼠标移到右侧的部件图标上，可以查看材料、部件名称和特性。

## 多做的那个镐头，用来翻模

![浇铸示意图，熔融金沿着石镐头四周铺开](images/casting.webp)

用焦黑砖块铺满炉底，四周砌墙，中间留空。把控制器、焦黑储罐和排液口装进炉墙，给储罐加岩浆。站到炉子外面，在排液口上装个浇铸口，正下方摆浇铸台。

把备用的石镐头放到台上，熔几块金锭，在控制器里选中熔融金，再右击浇铸口。金水会沿着镐头四周铺开。等它冷却，石镐头就消耗掉了，台上留下一副**镐头金铸模**。

这回把铁熔了，往同一副铸模里再浇一次。冷却后取出铁镐头，拿到装配台给旧镐换上。铸模留在台上，下次还能接着浇。

### 钴和玛玉灵怎么搭配

两种镐头的基础挖掘速度都是 6.5。钴柄增加 5% 挖掘速度，玛玉灵柄降低 10% 挖掘速度，但能提高 20% 的近战伤害。想兼顾速度和耐久，可以把钴柄装在玛玉灵镐头上。

| 镐头 | 手柄 | 未强化成品耐久 | 基础挖掘速度 |
|---|---|---:|---:|
| 钴 | 钴 | 4200 | 6.825 |
| 玛玉灵 | 钴 | 6565 | 6.825 |
| 玛玉灵 | 玛玉灵 | 6875 | 5.85 |

表中均使用钴绑定结，耐久已计入 MSF 的五倍倍率，速度未计入连续挖掘触发的特性。

<details>
<summary>冶炼炉操作速查 · 批量进料、选液、加速和自动收取</summary>

- **翻页前先试试 Shift + 左击。** 背包里的原料会填进整座炉子的空槽，屏幕外的格子也算。
- **槽边冒出感叹号**，先看燃料还有多少，再查温度。熔钢至少要 1450 K，熔锇要 1500 K。
- **炉里混了几种金属**，左击选出要浇的那种。按住 Shift 悬停，可以看这点余料还能凑出多少块、锭和粒。
- **想把余料装走**，拿空容器右击排液口。容器里已有同种流体时，按住 Shift 右击继续装。
- **浇得慢**，在浇铸口旁边同一高度放铜块或金块，流速会从 12 mB/t 提到 24 或 48 mB/t。**冷得慢**，在浇铸台或浇铸盆旁放浮冰或蓝冰，底下接个漏斗收成品。

</details>

## 史莱姆岛

![史莱姆岛概念图，天空史莱姆跳过蓝绿色的草地，远处的瀑布落入云层](images/island.webp)

上岛碰见天空史莱姆，攒够 **10 个天空史莱姆球**就能做双靴子。先拿 8 个合出两块凝固天空史莱姆，摆在工作台底行的左右两角，再在上面各放一个球，中间一列留空。

末地的史莱姆也值得跑一趟。把 **250 mB 熔融黑曜石、250 mB 末影史莱姆液和 90 mB 熔融钴**倒进同一座炉子，能合出 180 mB 熔融骑士史莱姆，可浇铸两锭。

## 组装护甲

先选部位制作基底。头盔需要 4 份材料，胸甲 6 份，护腿 5 份，靴子 4 份。另做一块护甲镶板（3 份）和一块护甲夹板（1 份）。在装配台选择对应护甲，放入这三个部件。重铸时在维修模式放入原护甲和三个新部件，基底必须与原护甲部位一致。

例如，铁胸甲基底配玛玉灵镶板和生铁夹板能提供 5 点护甲、1.5 点韧性和 10% 击退抗性。打开材料图鉴的盔甲分类，可以分别查看四种基底和两个通用部件的属性。

## 强化与扩槽

打开手册的「强化 → 强化一览」，滚动左侧列表并点选强化，右侧会显示效果、工位和强化配方。装备、材料和成品同步轮播，鼠标悬停在配方上时暂停。安装 JEI 后，点「在 JEI 中查看配方」可查看该强化适用的工具、盔甲和所需材料。

下海挖矿，海洋之心装在哪件装备上更合适？装在镐上，主手拿着它就能在水下呼吸。要是经常切到火把、方块或武器，装在盔甲上更省心，穿着就有效。

在工具锻造台左上角选「修理与强化」，装备放中央金框，材料放周围。缺哪种槽看右边的提示，槽用完了也能扩。

| 材料 | 用途 | 每件装备 |
| --- | --- | --- |
| 回响碎片 | 加 1 个强化槽 | 最多 2 次 |
| 龙息 | 加 1 个能力槽 | 最多 1 次 |
| 海洋之心 | 获得深海呼吸，占 1 个能力槽 | 最多 1 次 |

---

## 开发与配置

用 JDK 25 在仓库根目录执行 `./gradlew build`，Windows 可用 `.\gradlew.bat build`。构建产物位于 `build/libs/`。开发环境从 `libs/` 加载 DiversityCore，发布的模组 JAR 需要单独配齐该依赖。

材料的 `traits` 可以直接引用强化 ID。例如，在材料定义中加入 `"traits": [{"id": "masterforge:haste", "parts": ["head"], "level": 1}]`，用它制作镐头即可获得一级急速。部件和压印提供的等级与手动强化合并，只有手动强化占用槽位。更换部件会重新计算特性，保留手动进度。强化一览和 JEI 都从 `TraitRegistry.upgrades()` 读取强化，无需为每项强化单独写书页。

修改[手册章节](../src/main/resources/assets/masterforge/books/workshop/)或合成配方后，执行 `node development/guide.cjs` 重新生成书页。自定义工具材料放在 `data/<pack>/masterforge/tool_material/`，注册命名空间为 `masterforge`。

<details>
<summary>冶炼炉参数、跨模组金属与回归测试</summary>

冶炼炉通过 `c:dusts/<金属>`、`c:ores/<金属>` 和 `c:raw_materials/<金属>` 等标签识别兼容原料。Jade 可在排液口显示炉内流体和容量。

- 烈焰血的冶炼速度为岩浆的 1.5 倍。右击流体显示区可切换排液顺序、数量、名称和液面视图，双击返回液面。
- 可复用铸模每组 64 个，黏土铸模每组 16 个。每块相邻的浮冰或蓝冰每刻分别额外推进 2 或 4 个冷却刻。
- 自动化进料每格放入一件。旧世界中已排队的物品会保留，首次加载旧格式时自动扫描已占用的格子。

点击控制器燃料条可在跟随配置、高速、经济和指定燃料之间切换。每座炉子单独保存选择。

| 配置项 | 作用 |
| --- | --- |
| `fuelMode` | `FAST` 优先最高温度，`ECONOMY` 优先满足当前批次的最低温度，`FIXED` 限制新消耗的燃料 |
| `fixedFuel` | 指定流体注册名，默认 `minecraft:lava` |
| `extraFuels` | 逗号分隔的 `modid:fluid=2000` 条目，支持 1301 至 10000 K，速度随温度升高逐渐接近 3 倍 |
| `preferredMetalNamespaces` | 按逗号分隔的模组 ID 顺序从通用锭标签选择浇铸产物，未匹配时保留原产物 |

### 复用选择网格

`ChoiceGrid<T>` 是 DiversityCore 0.3.6 提供的客户端控件，位于 `net.aquiferic.diversitycore.client.screen.widgets` 包。每个选项有一个唯一的值，筛选和翻页不会改变确认时传给界面的值。物品图标可用 `ChoiceGrid.Entry.item` 创建，自定义精灵可传入绘制函数。下面是一个两列、每页三行的示例，`selected` 为界面里的字符串字段。

```java
var entries = List.of(
    ChoiceGrid.Entry.item("iron", Items.IRON_INGOT.getDefaultInstance()),
    ChoiceGrid.Entry.item("copper", Items.COPPER_INGOT.getDefaultInstance())
);
grid = addRenderableWidget(new ChoiceGrid<>(leftPos - 56, topPos, 56, 2, 3,
    entries, () -> selected, value -> selected = value));
```

在界面初始化时注册一次。尚无选中项时，选择值可以返回 `null`。容器界面在父类处理前调用 `grid.startNavigation(this, event)` 和 `grid.mouseScrolled(x, y, sx, sy)`，返回 true 就结束事件处理。点击、拖动和确认键由控件处理。可用 `grid.filter(predicate, enabled)` 更新可见选项和启用状态。MSF 通过 `MsfWidgets.GRID_SKIN` 自定义面板和按钮，省略皮肤参数即可使用 Core 的默认外观。菜单同步由确认回调负责，具体接入见 [PartTableScreen](../src/main/java/community/masterforge/client/screen/PartTableScreen.java) 和 [ToolSelector](../src/main/java/community/masterforge/client/screen/ToolSelector.java)。

### 配方与回归测试

编辑 [金属及形态定义](../gradle/foundry.json) 后运行 `./gradlew generateFoundryRecipes`。每种金属依次指定温度和形态列表，每种形态依次指定标签模板和毫桶数。删除定义时同步移除对应的旧配方文件。`./gradlew build` 会检查文件是否一致。新增熔液仍需在 Java 中注册。

- `./gradlew -I tests/foundry/smoke.gradle runFoundrySmoke` 运行隔离的服务端测试，加 `-PwithoutJei` 可测试无 JEI 环境。
- `./gradlew -I tests/foundry/smoke.gradle -PtestJade runClient` 启动测试客户端，检查铸模贴图和流体译名后自动退出。
- 测试脚本会加入模拟物品和标签，仅用于测试。正式构建时省略 `-I`。

</details>

<details>
<summary>切换资源包、制作部件贴图与校验模型</summary>

编辑 `art/parts.aseprite`，用 `art/parts_mapping.csv` 指定每个 16×16 格的输出路径。左上角对应 CSV 的第一行第一列，空单元格保留原位置。路径相对于 `src/main/resources/assets/masterforge/textures/item/`，例如 `sword/blade` 或 `parts/small_blade`。在项目根目录运行以下命令。

```powershell
./generate-textures.ps1
```

脚本自动查找 Aseprite，按 CSV 导出图集，跳过空单元格和全透明图块。若已安装 Node.js，还会校验物品模型。默认执行 Gradle 的 `processResources`，已启动的客户端按 F3+T 重载即可。仅导出和校验时传入 `-SkipRefresh`。若未找到 Aseprite，可传入 `-AsepritePath "D:\Apps\Aseprite.exe"` 或设置环境变量 `ASEPRITE_PATH`。

直接运行 `aseprite -b art/parts.aseprite --script art/export.lua` 时，可在 `--script` 前加 `--script-param output=build/preview` 试导出，或加 `--script-param empty=write` 用透明图块清空已有 PNG。

工具和部件以灰度选择五档颜色。依次用 `#000000`、`#404040`、`#808080`、`#BFBFBF`、`#FFFFFF` 表示深阴影、浅阴影、本色、高光和亮边，透明处不绘制。资源包可以覆盖 `assets/masterforge/armory/materials/*.json`。设置 `"hue_shift": true` 后，暖色阴影向红偏移，冷色阴影向蓝偏移，高光略偏暖。

工具的背包和手持视图共用同一套图层，保留原版物品厚度。内置材料和数据包材料共用 `textures/item/parts/` 的灰度部件。只有新增图层或改变部件对应关系才需要编辑 `art/models.cjs` 并执行 `node art/models.cjs`。用 `node art/models.cjs --check` 和 `node development/armory/check.cjs` 校验模型与贴图。

穿戴模型使用独立的 64×32 UV 展开图。盔甲和旧外观包的生成素材仍保留在源码中。旧的固定材质部件、手持几何模型和 `item/overlays` 不随新版 JAR 分发。

### 切换外观

把 `MasterForge-Classic-32x.zip` 和 `MasterForge-Bright-16x.zip` 放入客户端的 `resourcepacks` 目录，保留 ZIP 格式。在「选项 → 资源包」中启用其中一份并点击「完成」。若同时启用，两包中位置较高的生效。关闭两份后使用内置明亮版。需要配套支持切换的 MasterForge 客户端。两套外观共用装备、配方与存档数据。

| 资源包 | 特点 |
| --- | --- |
| Classic 32x | 保留返工前的灰度细纹、深色材质、立体背包视角和穿戴展开图 |
| Bright 16x | 物品图标正面显示，采用高亮材料色和最多 16 色的调色板 |

使用 JDK 25 和 Node.js 24，在项目根目录运行 `node development/armory/packs.cjs`，生成两份 `build/distributions/MasterForge-*.zip`。经典版在临时目录生成，使用 `development/armory/classic/` 保存的原始单品及共用图集，不覆盖主资源目录。

在准备好 Armory-Lab 测试世界后，将两份 ZIP 复制到 `build/foundry-smoke/client/resourcepacks/`，执行 `./gradlew -I tests/foundry/smoke.gradle -ParmoryGallery -PpackGallery -PtestJade runClient`。测试依次加载经典版、明亮版并恢复原选择，核对着色、缓存重载与远距离模型。最后运行 `node development/armory/check-gallery.cjs` 检查默认明亮版实机截图色数。

</details>
