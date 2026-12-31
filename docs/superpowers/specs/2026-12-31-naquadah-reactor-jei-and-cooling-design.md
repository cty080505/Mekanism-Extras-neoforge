# 硅岩反应堆 JEI 集成与空冷开关 —— 设计文档

日期：2026-12-31
状态：已批准，待实施

## 目标

让硅岩反应堆（Naquadah Reactor）成为一等公民的**加工设备**：

1. 在 JEI 里有一个像裂变反应堆那样的专属页面，直观展示「燃料 + 冷却液 → 产出」。
2. 能通过 JEI 查到 `kubejs:naquadah` 的**合成方式**（谁产出它）和 `kubejs:rich_naquadah_polonium_mixture` 的**用途**（谁消耗它）。
3. 可以禁用「空冷」，让反应堆不再向环境散热、不再被动发电，成为纯水冷的加工设备。

## 背景事实（已核实）

### Mekanism 的 JEI 集成是遍历注册表的

`MekanismJEI.registerIngredients` 遍历 `MekanismAPI.CHEMICAL_REGISTRY.holders()`，把每个化学品注册成 JEI ingredient。因此**任何第三方模组（包括 KubeJS）运行时注册的化学品都会自动出现在 JEI 里**，无需额外工作。

证据：本机日志 `logs/debug-2.log.gz` 中 `Registering ingredients: ChemicalStack`，且 `mekanism_extras:jei_plugin` 正常注册。

JEI 的 ingredient 注册发生在**进世界 + 配方同步之后**（日志时间戳 15:24:11），远晚于 KubeJS 的 `StartupEvents.registry`（mod loading 阶段），注册时序安全。

### JEI 的 tab 来自真实配方，运行时设置看不见

JEI 对每个 category 的 INPUT / OUTPUT 槽位做自动索引，这就是「合成方式」和「用途」的实现方式。但 `ExtraReactorSettings` 提供的 `setCoolant` / `setCoolantOutput` / `registerFuel` 是**运行时状态**，既不是数据包配方也不是 recipe type，JEI 完全看不到。

结论：只有把反应堆注册成一个 JEI recipe category，才能让这两个查询有结果。

### 「真配方」能解决一部分查询，但解决不了反应堆本身

数据包里的 Mekanism 配方会被 JEI 自动索引，不需要任何额外代码。所以凡是能写成真配方的产出/消耗，JEI 天然可查。

但**反应堆是运行时设备**：它的冷却液消耗与产出由脚本设定，不是数据包配方，JEI 不会自动认它。因此：

| 查询目标 | 由真配方解决？ |
|---|---|
| `kubejs:rich_naquadah_polonium_mixture`（化学品）合成方式 | ✓ 化学灌注器配方 |
| `kubejs:rich_naquadah_polonium_mixture`（化学品）用途 | ✓ 回旋式冷凝机配方（它是输入） |
| `kubejs:rich_naquadah_polonium_mixture`（流体）合成方式 | ✓ 回旋式冷凝机配方 |
| `kubejs:naquadah`（冷却液产出）合成方式 | ❌ 需反应堆的 JEI 类别 |
| 冷却液流体形态的用途 | ❌ 需反应堆的 JEI 类别 |

所以**真配方和 JEI 类别是互补的，两条都要**。

### 化学灌注机只能输出化学品

`mekanism:chemical_infusing` 的输出类型被硬编码为 `ChemicalStack`（`ChemicalChemicalToChemicalRecipe.getOutput()`，`mekanism/api/recipes/ChemicalChemicalToChemicalRecipe.java:50`），机器本身也只有三个**化学品**罐（`leftTank` / `rightTank` / `centerTank`，`TileEntityChemicalInfuser.java:71-77`），没有流体罐。

穷举 Mekanism 1.21.1 全部 26 个配方类型，输出可能是 `FluidStack` 的只有两处：

- `mekanism:rotary` —— 化学品 ⇄ 流体，单进单出
- `mekanism:evaporating` —— 流体 → 流体，单进单出

**「化学品 + 化学品 → 流体」在纯原生 Mekanism 里无解。** 因此混合物的流体形态只能靠回旋式气液转换机（化学品→流体），与化学品形态之间形成两步链条。

### 实际使用的化学品 id（已核对源码）

| 名称 | id | 来源 |
|---|---|---|
| 富硅岩燃料 | `mekanism_extras:rich_naquadah_fuel` | `ExtraChemicalConstants.RICH_NAQUADAH_FUEL` |
| 钋-208 | `mekanism_extras:polonium-208` | `ExtraChemicalConstants.POLONIUM208`（注意是**带连字符**的 `polonium-208`） |

两者都同时注册了化学品形态和流体形态（`GenExtraChemicals` / `GenExtraFluids`），化学灌注机吃的是**化学品**形态。

### 模组已具备接入 recipe viewer 的基础

- 已有 `@JeiPlugin` 类 `com.jerry.mekextras.client.recipe_viewer.jei.ExtrasJEI`
- 已有 `@EmiEntrypoint` 类 `com.jerry.mekextras.client.recipe_viewer.emi.ExtrasEmi`
- 已有 mixin `MixinRecipeViewerRecipeType`（注入 `RecipeViewerRecipeType.<clinit>`）
- 已在直接使用 Mekanism 内部的 `mekanism.client.recipe_viewer.*` 类（`RecipeViewerRecipeType`）

Mekanism 的 `mekanism.client.recipe_viewer.*` 全部是 public 类，**不需要 mixin**。但它们不在 `mekanism.api` 里，不受官方 API 稳定性承诺覆盖 —— 这个风险模组已经承担。

### 「空冷模式」在代码里不是模式

`NaquadahReactorMultiblockData` 里所有 `getMaxPlasmaTemperature(boolean active)` / `getMaxCasingTemperature(boolean active)` / `getIgnitionTemperature(boolean active)` 的 `active` 参数，**只是预测公式的假设**，不是运行模式。

运行时真正发生的事在 `transferHeat()`（`NaquadahReactorMultiblockData.java:350-383`）：

- 水冷分支（L359-371）：有水、有蒸汽空间、且 `canGenerateSteam()` 成立时执行
- 空气分支（L377-382）：**无条件执行**，与水冷并行

逻辑适配器的「主动冷却」按钮（`GuiNaquadahReactorLogicAdapter`）只切换 `TileEntityNaquadahReactorLogicAdapter.activeCooled`，影响的是适配器自己的阈值假设，**不切换反应堆的实际冷却方式**。

量级对比（默认 `thermocoupleEfficiency=0.1`、`casingThermalConductivity=0.1`、`waterHeatingRatio=0.3`，注入率 2）：气冷外壳 200M → 2,000,000 J/t；液冷外壳 50M → 500,000 J/t。**气冷发电是液冷的 4 倍**，与「当加工设备用」的诉求相反。

所以「禁用空冷」= 给空气分支加条件开关。

### `setCoolant` 要求流体，而目标化学品没有流体形态

`ExtraReactorSettings.setCoolant(String fluidId)` 内部走 `fluid(location)`，流体不存在时**返回 false 并静默放弃**（`ExtraReactorSettings.java:271-281`）。

本整合包当前状态：

| id | 化学品 | 流体 |
|---|---|---|
| `kubejs:rich_naquadah_uranium_fuel` | 有 | 有 |
| `kubejs:rich_naquadah_polonium_mixture` | 有 | **无** |
| `kubejs:naquadah` | 有 | 无 |

脚本里 `Reactor.setCoolant('kubejs:rich_naquadah_polonium_mixture')` 因此**静默失败**，冷却液实际仍是 `minecraft:water`。

反应堆的冷却罐是 `VariableCapacityFluidTank`（`NaquadahReactorMultiblockData.java:151`），**本质上就是流体罐**，所以正确的解法是给该化学品补一个流体形态，而不是改造模组的罐类型。

### `ExtraReactorSettings` 没有同步机制

它是纯静态类，状态由**服务端**的 KubeJS server script 修改。专用服务器上客户端是独立 JVM，拿到的永远是默认值。

这既挡住了 JEI 页面（拿不到燃料/冷却液/产出），也让反应堆 GUI 的温度读数不准 —— `GuiNaquadahReactorStats` 调用的 `getMaxPlasmaTemperature()` 内部走 `getEffectiveEnergyPerFuel()`，客户端算出来的是默认倍率 1.0 的结果。

> 单人游戏例外：集成服务端与客户端同 JVM，静态字段天然共享。但多人游戏必须走同步包，所以仍然要实现。

### `ExtraCatalystRegistryHelper` 不能用于本需求

模组自己的 `com.jerry.mekextras.client.recipe_viewer.jei.ExtraCatalystRegistryHelper` 把 `registry.addRecipeCatalyst(item, recipeType)` **注释掉了**，只注册各工厂层级。硅岩反应堆的方块不是工厂，用它注册不上 catalyst。

必须用 Mekanism 原生的 `mekanism.client.recipe_viewer.jei.CatalystRegistryHelper`，它会正常执行 `registry.addRecipeCatalyst(item, recipeType)`。

### 反应堆配置是 SERVER 类型，客户端读不到

`ExtraGeneratorsConfig` 的 `getConfigType()` 返回 `ModConfig.Type.SERVER`（`ExtraGeneratorsConfig.java:85-87`）。客户端没有这个配置文件，因此**空冷开关的最终值必须通过同步包送达客户端**，客户端不得直接读配置。

另外 `GeneratorsExtraConfig.onConfigLoad(ModConfigEvent)` 虽然定义了，但**当前没有被挂载**（`MekanismExtras` 构造器只挂了 `ExtraConfig::onConfigLoad`）。需要在 `MekanismExtras` 构造器里补一行 `modEventBus.addListener(GeneratorsExtraConfig::onConfigLoad);`。

## 方案选择

### 同步机制：服务端同步包（已选）

| 方案 | 做法 | 优点 | 代价 |
|---|---|---|---|
| **A. 服务端同步包** ✅ | 服务端把完整设置推给客户端，写回 `ExtraReactorSettings` 静态字段 | 单一数据源；JEI 页和 GUI 读同一套 API；`/reload` 自动生效；顺带修好 GUI 温度读数 | 约 150 行 |
| B. 脚本两端都跑 | 把设置调用挪到 startup 脚本 | 零模组改动 | 注册顺序脆弱；`/reload` 客户端不一定重跑；失去服务端权威性 |
| C. JEI 页读配置文件 | 页面从 `generators.toml` 读 | 最简单 | 脚本配置与配置文件成为两份真相 |

选 A。B 的注册顺序问题已经踩过（化学品与流体注册时机不同），C 会引入同类不一致。

### 空冷禁用形态：配置项 + 脚本 API（已选）

| 方案 | 做法 | 结论 |
|---|---|---|
| **配置项 + 脚本 API** ✅ | 新增 `reactorAllowAirCooling` 配置 + `ExtraReactorSettings.setAirCoolingEnabled()` | 可逆、其他整合包作者也能用 |
| 只关被动发电 | 把 `thermocoupleEfficiency` 配成 0 | 零代码改动，但外壳照样向环境散热 |
| 硬删空气分支 | 直接删掉 L377-382 | 不可逆 |

### 混合物的获取方式：真配方（已选）

`kubejs:rich_naquadah_polonium_mixture` 用**真配方**产出，而不是脚本直接凭空注册：

- 化学品形态：化学灌注器（`mekanism:chemical_infusing`）—— 富硅岩燃料 + 钋-208 → 混合物
- 流体形态：回旋式气液转换机（`mekanism:rotary`，冷凝方向）—— 混合物化学品 → 混合物流体

化学灌注机**做不到**流体输出（见「背景事实」一节），所以流体形态必须经由回旋式气液转换机。改造模组的罐类型（流体罐 → 化学品罐）会波及所有反应堆逻辑与 API 兼容性，代价不成比例。

好处：这两条配方让 JEI 自动索引，混合物的「合成方式」和「用途」不用额外代码就能查到。代价是配方必须用真实机器，不能靠脚本凭空造。

### 冷却液流体形态：由整合包脚本补（已选）

在 `kubejs/startup_scripts/mekanism.js` 里给 `kubejs:rich_naquadah_polonium_mixture` 注册流体形态（约 4 行）。**流体必须存在**，否则 rotary 配方的 `fluid_output` 引用不到它，配方加载会失败。

## 设计

### 1. JEI / EMI 类别

#### `com.jerry.mekextras.client.recipe_viewer.ExtrasRVRecipeType`（新增）

```java
public static final FakeRVRecipeType<NaquadahReactorRecipeViewerRecipe> NAQUADAH_REACTOR =
      new FakeRVRecipeType<>(
            ResourceLocation.fromNamespaceAndPath("mekanism_extras", "naquadah_reactor"),
            GenExtraBlocks.NAQUADAH_REACTOR_CONTROLLER,   // 图标用控制器方块，不需新贴图
            GenExtraLang.NAQUADAH_REACTOR,                  // 已有条目 "reactor"/"naquadah_reactor"
            NaquadahReactorRecipeViewerRecipe.class,
            -6, -13, 182, 60,
            false,                               // iconIsWorkstation：控制器已在下面的列表里，避免重复
            GenExtraBlocks.NAQUADAH_REACTOR_CONTROLLER,
            GenExtraBlocks.NAQUADAH_REACTOR_CASING,
            GenExtraBlocks.NAQUADAH_REACTOR_PORT,
            GenExtraBlocks.NAQUADAH_REACTOR_LOGIC_ADAPTER);
```

用 `FakeRVRecipeType`（`requiresHolder()` 返回 `false`），因为反应堆没有真实的 recipe type，配方是运行时合成的 —— 这正是裂变反应堆的做法。

注意必须用带 `iconIsWorkstation` 参数的构造器重载（`FakeRVRecipeType.java:32-36`）：默认重载会把图标物品自动并入 workstation 列表，导致控制器方块被注册两次。

#### `com.jerry.mekextras.client.recipe_viewer.recipe.NaquadahReactorRecipeViewerRecipe`（新增）

```java
public record NaquadahReactorRecipeViewerRecipe(
      ResourceLocation id,
      FluidStackIngredient coolant,
      ChemicalStackIngredient fuel,
      ChemicalStack output
) implements INamedRVRecipe
```

- `CODEC` 用 `RecordCodecBuilder` 组合 `FluidStackIngredient.CODEC`、`ChemicalStackIngredient.CODEC`、`ChemicalStack.CODEC`（三者均已核实存在）
- `getNaquadahReactorRecipes()` 生成配方列表：
  - 冷却液 = 解析 `ExtraReactorSettings.getCoolant()` 得到的流体
  - 产出 = 解析 `ExtraReactorSettings.getCoolantOutput()` 得到的化学品
  - 燃料 = 内置 `mekanism_extras:naquadah_uranium_fuel`（未禁用时）+ `ExtraReactorSettings.fuels()` 的键（跳过已禁用的）
  - **每种燃料一条配方**
  - id = `RecipeViewerUtils.synthetic(fuelChemicalId, "naquadah", "mekanism_extras")`（合成 id，不占用真实数据包命名空间）

#### `com.jerry.mekextras.client.recipe_viewer.jei.NaquadahReactorRecipeCategory`（新增）

继承 `BaseRecipeCategory<NaquadahReactorRecipeViewerRecipe>`：

- 三个仪表：冷却液（`GuiFluidGauge`）、燃料（`GuiChemicalGauge`）、产出（`GuiChemicalGauge`）
- 一个 `GuiInnerScreen` 显示状态文字（状态 / 燃料消耗 / 发电量 / 温度）
- `setRecipe` 用基类的 `initFluid` / `initChemical` 填充 INPUT / OUTPUT 槽位
- 实现 `getRegistryName(recipe)` → `recipe.id()`、`getCodec(...)` → `NaquadahReactorRecipeViewerRecipe.CODEC`（基类的抽象方法）

#### `com.jerry.mekextras.client.recipe_viewer.emi.recipe.NaquadahReactorEmiRecipe`（新增）

继承 `MekanismEmiRecipe<NaquadahReactorRecipeViewerRecipe>`，构造器里 `addInputDefinition(coolant)` / `addInputDefinition(fuel)` / `addChemicalOutputDefinition(List.of(output))`，并实现 `addWidgets`。

#### 注册（修改已有类）

`ExtrasJEI`：

- `registerCategories` → `registry.addRecipeCategories(new NaquadahReactorRecipeCategory(guiHelper, ExtrasRVRecipeType.NAQUADAH_REACTOR))`
- `registerRecipes` → `RecipeRegistryHelper.register(registry, ExtrasRVRecipeType.NAQUADAH_REACTOR, NaquadahReactorRecipeViewerRecipe.getNaquadahReactorRecipes())`
- `registerRecipeCatalysts` → `mekanism.client.recipe_viewer.jei.CatalystRegistryHelper.register(registry, ExtrasRVRecipeType.NAQUADAH_REACTOR)`

以上三处都要先判 `MekanismJEI.shouldLoad()`（同时装了 JEI 和 EMI 时 Mekanism 会跳过 JEI 侧，避免重复类别）。

`ExtrasEmi`：

- `register` → `MekanismEmi.addCategoryAndRecipes(registry, ExtrasRVRecipeType.NAQUADAH_REACTOR, NaquadahReactorEmiRecipe::new, NaquadahReactorRecipeViewerRecipe.getNaquadahReactorRecipes())`

### 2. 配置同步

#### `com.jerry.mekextras.common.network.to_client.ExtraPacketSyncReactorSettings`（新增）

`CustomPacketPayload` + `StreamCodec`。载荷：

| 字段 | 类型 |
|---|---|
| `energyMultiplier` | `double` |
| `fuelEnergy` | `Map<String, Double>` |
| `registeredFuels` | `Map<String, Double>` |
| `disabledFuels` | `List<String>` |
| `coolantFluid` | `String` |
| `coolantOutput` | `String` |
| `airCoolingEnabled` | `boolean` |

#### 发送时机

- 玩家登录时发送一次
- 服务端每 20 tick 比较一次设置快照，发生变化就推送给所有在线玩家 —— 这样 KubeJS `/reload` 之后客户端自动拿到新配置

#### 接收端

客户端把收到的值写回 `ExtraReactorSettings` 的静态字段（新增包内方法 `applyFromServer(...)`）。

这样 JEI 页面和反应堆 GUI 都直接读现有的 `ExtraReactorSettings.getCoolant()` / `getCoolantOutput()` / `fuels()` / `isFuelDisabled()` 等 API，**不需要为客户端和服务端写两套逻辑**。

服务端仍是权威方：客户端的改动会被下一次同步覆盖。单人游戏下客户端与集成服务端共享同一份静态状态，同步包写回的是同样的值，无副作用。

### 3. 空冷开关

#### 配置

在 `ExtraGeneratorsConfig`（`com.jerry.genextras.common.config`）新增：

```java
public final CachedBooleanValue reactorAllowAirCooling;
...
reactorAllowAirCooling = CachedBooleanValue.wrap(this,
        GenExtraConfigTranslations.SERVER_REACTOR_ALLOW_AIR_COOLING.applyToBuilder(builder)
                .define("allowAirCooling", true));
```

并新增翻译条目 `SERVER_REACTOR_ALLOW_AIR_COOLING`（`GenExtraConfigTranslations`）。

#### API

`ExtraReactorSettings` 新增三个静态成员：

```java
private static volatile boolean airCoolingEnabled = true;
private static volatile boolean airCoolingOverridden = false;

public static boolean setAirCoolingEnabled(boolean enabled) {
    airCoolingEnabled = enabled;
    airCoolingOverridden = true;
    return true;
}

public static boolean getAirCoolingEnabled() {
    return airCoolingEnabled;
}

/** 配置加载时调用；脚本已显式设置过则不覆盖。 */
public static void applyAirCoolingConfig(boolean allowAirCooling) {
    if (!airCoolingOverridden) {
        airCoolingEnabled = allowAirCooling;
    }
}
```

**优先级**：脚本显式设置 > 配置默认值。这样配置重载不会把脚本的设置冲掉，脚本也不会被配置抢先。

**客户端不读配置**：`ExtraGeneratorsConfig` 是 SERVER 类型，客户端没有该文件。客户端的空冷值一律来自同步包（`applyFromServer` 会同时把 `airCoolingOverridden` 置 `true`）。

#### 挂载配置加载钩子

`MekanismExtras` 构造器补一行：

```java
modEventBus.addListener(GeneratorsExtraConfig::onConfigLoad);
```

并在 `GeneratorsExtraConfig.onConfigLoad` 里调用：

```java
ExtraReactorSettings.applyAirCoolingConfig(
        extraGenerators.reactorAllowAirCooling.get());
```

（`GeneratorsExtraConfig` 只在装了 Mekanism Generators 时才注册配置，所以这段调用要放在 `mekanismGenerators.isLoaded()` 判断内。）

#### 模拟

`NaquadahReactorMultiblockData.transferHeat()` 的空气分支（L377-382）加条件：

```java
if (ExtraReactorSettings.getAirCoolingEnabled()) {
    double caseAirHeat = ...;
    if (Math.abs(caseAirHeat) > HeatAPI.EPSILON) {
        heatCapacitor.handleHeat(-caseAirHeat);
        energyContainer.insert(...);
    }
}
```

关闭后：不再向环境散热、不再被动发电。

#### GUI

- `GuiNaquadahReactorStats` —— 关闭时跳过气冷段（y 26–76 的标题与 5 行数值），只显示水冷段（y 92–152）
- `GuiNaquadahReactorLogicAdapter` —— 关闭时隐藏切换按钮，并强制按水冷假设计算

### 4. 脚本 API 的失败反馈

`setCoolant` / `setCoolantOutput` / `registerFuel` / `setFuelEnergy` / `disableFuel` 在失败时打一条警告日志（当前是完全静默）。脚本作者能立刻看出自己写错了 id 或类型。

`ExtraReactorSettings.describe()` 也要补上空冷开关这一项。

### 5. 整合包侧改动

#### 5.1 真配方（新增，让 JEI 自动索引）

**① `kubejs/data/<ns>/recipe/chemical_infusing/polonium_mixture.json`** —— 化学品形态

```json
{
  "type": "mekanism:chemical_infusing",
  "left_input":  { "amount": 1, "chemical": "mekanism_extras:rich_naquadah_fuel" },
  "right_input": { "amount": 1, "chemical": "mekanism_extras:polonium-208" },
  "output":      { "amount": 1, "id": "kubejs:rich_naquadah_polonium_mixture" }
}
```

字段名已对照 `MekanismRecipeSerializer.java:254-267` 与 datagen 产物 `data/mekanism/recipe/chemical_infusing/hydrogen_chloride.json` 核实：是 `left_input` / `right_input` / `output`，**不是** `output_right`。

**② `kubejs/data/<ns>/recipe/rotary/polonium_mixture_fluid.json`** —— 流体形态

```json
{
  "type": "mekanism:rotary",
  "chemical_input": { "amount": 1, "chemical": "kubejs:rich_naquadah_polonium_mixture" },
  "fluid_output":   { "amount": 1, "id": "kubejs:rich_naquadah_polonium_mixture" }
}
```

`BasicRotaryRecipe` 有专门的单向构造器 `(ChemicalStackIngredient, FluidStack)`，`RotaryRecipeSerializer` 用 `NeoForgeExtraCodecs.withAlternative` 支持只写两个字段的 JSON。所以**不需要**凑齐四个字段。

这一对配方让 JEI 自动出现三个 tab：混合物的「化学灌注器」（合成方式）、「冷凝」（化学品用途与流体合成方式）。

> `c:` 流体标签只有四字段写法才需要（`fluid_input`），单字段写法不需要，本次不需要额外的 `c:` 标签。

#### 5.2 脚本与语言文件

**`kubejs/startup_scripts/mekanism.js`** —— 给 `kubejs:rich_naquadah_polonium_mixture` 补流体形态（流体必须存在，rotary 配方的 `fluid_output` 才能引用它）：

```js
event.create('kubejs:rich_naquadah_polonium_mixture')
    .tint(0xB7D9FF)
    .stillTexture('mekanism:liquid/liquid')
    .flowingTexture('mekanism:liquid/liquid_flow')
    .type(type => {
        type.descriptionId('block.kubejs.rich_naquadah_polonium_mixture')
    })
```

**`kubejs/server_scripts/mekanism_extras.js`** —— 追加：

```js
Reactor.setAirCoolingEnabled(false)
```

**语言文件** —— `kubejs/assets/kubejs/lang/zh_cn.json` 与 `resourcepacks/mekextras_zh/assets/kubejs/lang/zh_cn.json` 两份都要补：

- `block.kubejs.rich_naquadah_polonium_mixture`
- `item.kubejs.rich_naquadah_polonium_mixture_bucket`

（`resourcepacks` 那份目前是旧版，缺用户后加的两个化学品条目，本次一并同步。）

## 文件清单

### 模组侧新增（5）

| 文件 | 作用 |
|---|---|
| `client/recipe_viewer/ExtrasRVRecipeType.java` | recipe type 常量 |
| `client/recipe_viewer/recipe/NaquadahReactorRecipeViewerRecipe.java` | 配方 record + 生成方法 |
| `client/recipe_viewer/jei/NaquadahReactorRecipeCategory.java` | JEI 类别 |
| `client/recipe_viewer/emi/recipe/NaquadahReactorEmiRecipe.java` | EMI 配方 |
| `common/network/to_client/ExtraPacketSyncReactorSettings.java` | 设置同步包 |

### 模组侧修改（10）

| 文件 | 改动 |
|---|---|
| `api/ExtraReactorSettings.java` | 空冷开关 API、`applyFromServer(...)`、`applyAirCoolingConfig(...)`、失败告警、`describe()` |
| `common/config/ExtraGeneratorsConfig.java` | 新增 `reactorAllowAirCooling` |
| `common/config/GenExtraConfigTranslations.java` | 新增 `SERVER_REACTOR_ALLOW_AIR_COOLING` |
| `common/config/GeneratorsExtraConfig.java` | `onConfigLoad` 里应用配置默认值 |
| `MekanismExtras.java` | 挂载 `GeneratorsExtraConfig::onConfigLoad` |
| `common/content/naquadah/NaquadahReactorMultiblockData.java` | 空气分支加条件 |
| `client/gui/GuiNaquadahReactorStats.java` | 关闭时隐藏气冷段 |
| `client/gui/GuiNaquadahReactorLogicAdapter.java` | 关闭时隐藏切换按钮 |
| `client/recipe_viewer/jei/ExtrasJEI.java` | 注册类别 / 配方 / catalyst |
| `client/recipe_viewer/emi/ExtrasEmi.java` | 注册类别与配方 |

### 整合包侧修改（6）

| 文件 | 改动 |
|---|---|
| `kubejs/data/<ns>/recipe/chemical_infusing/polonium_mixture.json` | **新增**：混合物化学品形态的真配方 |
| `kubejs/data/<ns>/recipe/rotary/polonium_mixture_fluid.json` | **新增**：混合物流体形态的真配方 |
| `kubejs/startup_scripts/mekanism.js` | 补冷却液的流体形态 |
| `kubejs/server_scripts/mekanism_extras.js` | 补 `setAirCoolingEnabled(false)` |
| `kubejs/assets/kubejs/lang/zh_cn.json` | 补流体与桶的条目 |
| `resourcepacks/mekextras_zh/assets/kubejs/lang/zh_cn.json` | 同上（当前是旧版，一并同步） |

## 风险与取舍

| 风险 | 影响 | 缓解 |
|---|---|---|
| 依赖 Mekanism 内部类 `mekanism.client.recipe_viewer.*`（非官方 API） | Mekanism 升级可能破坏编译 | 模组已经在用（`RecipeViewerRecipeType`），风险已存在；锁定 Mekanism 版本 |
| `GeneratorsExtraConfig` 只在装了 Mekanism Generators 时注册 | 没装 Generators 时反应堆功能本就不存在 | 配置钩子放在 `isLoaded()` 判断内 |
| 关闭空冷后反应堆若不接水，热量只能靠相邻方块传导 | 可能积热 | 这是「加工设备」定位的预期行为；`kill()` 仍会伤害死亡区实体 |
| 同步包每秒比较一次快照 | 极小的性能开销 | 比较的是已解析的不可变快照，不触碰注册表 |

## 验证方式

1. `gradlew build` 编译通过
2. dev server 启动无异常，KubeJS 脚本无报错，且数据包里的两条配方**加载成功**（配方加载失败会在服务端日志里报错）
3. **需用户进游戏实测**（客户端 GUI 无法自动验证）：
   - JEI 搜索 `kubejs:naquadah` → 应出现「硅岩反应堆」tab，显示产出方式
   - JEI 搜索 `kubejs:rich_naquadah_polonium_mixture`（化学品）→ 应出现「化学灌注器」tab（合成方式）、「冷凝」tab（用途）、「硅岩反应堆」tab（作为冷却液）
   - JEI 搜索 `kubejs:rich_naquadah_polonium_mixture`（流体）→ 应出现「冷凝」tab（合成方式）、「硅岩反应堆」tab（用途）
   - JEI 搜索反应堆控制器方块 → 应能看到专属页面
   - 反应堆 GUI 的统计页应只剩水冷段
   - 反应堆不接水时应不发电、外壳温度只靠相邻方块传导
