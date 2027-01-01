# 硅岩反应堆多冷却剂与速率调节 —— 设计文档

日期：2027-01-01
状态：已批准，待实施

## 目标

让硅岩反应堆支持**多种冷却剂并存**，并让每种冷却剂的消耗速率与产出速率可调：

1. 同时支持 `kubejs:rich_naquadah_polonium_mixture`（→ `kubejs:naquadah`）和 `minecraft:water`（→ `mekanism_extras:polonium_containing_steam`）两种冷却剂。
2. 冷却剂罐装哪一种，就按那一种的配对产出化学品。
3. 提供脚本 API，让整合包作者为每种冷却剂分别设置「消耗速率倍率」和「产出速率倍率」。
4. JEI / EMI 页面能查到每种冷却剂及其配对产出。

## 背景事实（已核实）

### 现有机制

`NaquadahReactorMultiblockData.transferHeat()` 里现有的水冷段：

```java
double caseWaterHeat = reactorWaterHeatingRatio * (lastCaseTemperature - biomeAmbientTemp);
int waterToVaporize = (int) (HeatUtils.getSteamEnergyEfficiency() * caseWaterHeat / HeatUtils.getWaterThermalEnthalpy());
waterToVaporize = Math.min(waterToVaporize, Math.min(waterTank.getFluidAmount(), MathUtils.clampToInt(steamTank.getNeeded())));
if (waterToVaporize > 0) {
    waterTank.shrinkStack(waterToVaporize, Action.EXECUTE, AutomationType.INTERNAL);
    steamTank.insert(ExtraReactorSettings.getCoolantOutputStack(waterToVaporize), Action.EXECUTE, AutomationType.INTERNAL);
    caseWaterHeat = waterToVaporize * HeatUtils.getWaterThermalEnthalpy() / HeatUtils.getSteamEnergyEfficiency();
    heatCapacitor.handleHeat(-caseWaterHeat);
}
```

要点：

- **消耗量不是固定速率，而是由热量反推**：壳体传给冷却剂的热量越多，消耗的冷却剂越多。
- **消耗与产出是固定 1:1**：消耗多少 mB，就产出多少 mB 的化学品。
- **热量按实际消耗量重算**，所以能量守恒成立：冷却剂吸收的热量恰好等于它被汽化带走的热量。
- `canGenerateSteam()` 要求反应堆正在燃烧（可由 `reactorRequireBurningForSteam` 配置关闭）。

### 现有 API 是一对一绑定

`ExtraReactorSettings` 里只有单个 `coolantFluid` 和单个 `coolantOutput`：

```java
private static volatile String coolantFluid = "minecraft:water";
private static volatile String coolantOutput = "mekanism_extras:polonium_containing_steam";
```

罐子过滤器 `isCoolant` / `isCoolantOutput` 做精确 id 匹配。

### Mekanism 的罐子只存单一栈

`BasicFluidTank` 的字段是 `protected FluidStack stored = FluidStack.EMPTY;`，化学品罐同理。

**结论：冷却剂罐一次只能装一种冷却剂。** 这排除了「两种冷却剂混装时如何分摊消耗」的设计问题 —— 罐子里只有一种，用哪种配置是确定的。

### JEI 的 recipe category 是单例

一个 category 实例被该类别下的所有配方共用，所以**条目相关的信息不能放在 category 级别的面板上**（面板的 supplier 在构造时创建，所有条目共享）。条目相关信息必须放在罐子上（`setRecipe` 里通过 `initTank` 按条目填充）或放在 ingredient info 里（按流体注册，全局）。

这正是上一轮「面板写着新冷却液、罐子里却画着旧冷却液」问题的根因，本次设计要避免重犯。

## 方案取舍

### 速率语义：倍率叠加在热力学基线上

候选方案与选择理由：

| 方案 | 结果 |
|---|---|
| **消耗倍率 = 相对水的效率** ← 选定（2027-01-01 修订） | 消耗 = 热力学基线 × 消耗倍率；**带走的热 = 热力学基线（与倍率无关）**；产出 = 消耗 × 产出倍率 |
| 消耗倍率同时缩放传热（2027-01-01 之前的方案） | 消耗 = 基线 × 倍率；带走的热 = 基线 × 倍率 → 稳态温升被牵连，倍率变成温度旋钮而不是用量旋钮 |
| 完全独立的每 tick 速率 | 脱离热量计算，但反应堆降温不再由消耗量决定，能量平衡要另外处理 |
| 只有产出比例可调 | 改动最小，但没法做「慢速消耗」这类玩法 |

**消耗倍率的语义（2027-01-01 修订）**：数值是「**传走 1 mB 水等量的热，需要多少 mB 该种冷却剂**」。
1.0 = 与水等价；2.0 = 每 mB 只有水一半的带热能力（用量翻倍）；0.5 = 每 mB 带热能力是水的两倍（用量减半）。

因为一 mB 该冷却剂带走的热是「水的当量热 ÷ 倍率」，稳态下：

```
带走的热 = ratio × ΔT          ← 与倍率无关
消耗量   = 0.02 × 带走的热 × 倍率  ← 随倍率线性变化
→ ΔT = E / ratio                ← 稳态温升不受倍率影响
```

于是消耗倍率是一个**纯用量旋钮**：换一种更"高效"的冷却剂，反应堆的温度和散热量完全不变，只是用量变了。

**传热与消耗不再同步缩放，但能量仍然守恒** —— 守恒体现在「冷却剂实际带走的热 = 消耗量 × 水的当量热 ÷ 倍率」，而这个值恰好等于热力学基线（或在冷却剂断料时小于基线）。倍率只决定「用多少冷却剂达到这个散热量」。

**产出倍率不影响传热**，它只影响化学品的产出量。倍率 > 1 意味着凭空多产出化学品，这是留给整合包作者的平衡空间。

### API 粒度：统一注册表，每种冷却剂一条

```js
Reactor.registerCoolant('kubejs:rich_naquadah_polonium_mixture', 'kubejs:naquadah', 1.0, 1.0)
Reactor.registerCoolant('minecraft:water', 'mekanism_extras:polonium_containing_steam', 0.5, 2.0)
```

每种冷却剂一条完整配置（流体 + 产出 + 两个倍率），脚本里一眼能看懂配的是什么。

**倍率按冷却剂分别设置**，而不是全局统一 —— 因为「让水慢速消耗而混合物正常消耗」是合理的玩法需求。

### 覆盖语义：upsert

`registerCoolant` 对已注册的冷却剂**整条覆盖**（产出和两个倍率全换成新值），**不新增第二条**。

用 `LinkedHashMap` 实现：`put` 一个已存在的 key 会替换值并**保留它在注册表里的原有位置**（不会被移到末尾）。这样「覆盖」在 JEI 面板的列表顺序上看就是「就地修改」。

### 旧 API 废弃

`setCoolant` / `setCoolantOutput` / `getCoolant` / `getCoolantOutput` 全部删除，只留 `registerCoolant`。

理由：两套 API 并存容易让人用错；一个入口一种行为最干净。代价是整合包脚本要改一行（见「迁移」一节）。

### 初始注册表

保留默认条目 `{ minecraft:water → mekanism_extras:polonium_containing_steam, 1.0, 1.0 }`。

这样脚本没写任何冷却剂配置时，反应堆行为与改动前**完全一致**；脚本注册了其它冷却剂之后，默认的水冷条目依然可用。

## 数据模型

`ExtraReactorSettings` 内新增：

```java
public record CoolantSpec(String coolant, String output,
                           double consumptionMultiplier, double outputMultiplier) {}

private static final Map<String, CoolantSpec> COOLANTS = new LinkedHashMap<>();
```

- key 是冷却剂流体 id，value 是完整的冷却剂配置
- `LinkedHashMap` 保证插入顺序 = 脚本注册顺序，JEI 面板按这个顺序显示
- **写入用 copy-on-write**：`COOLANTS` 是 `volatile` 字段，写入时先复制成新的 `LinkedHashMap`、
  `put` 完再整体替换成 `Collections.unmodifiableMap` 替身。这样读者永远看到一致的快照，
  不会看到「正在写入」的中间状态。

`Settings` record 改为携带冷却剂注册表（`coolantFluid` / `coolantOutput` 两个单值字段移除）：

```java
public record Settings(double energyMultiplier, boolean airCoolingEnabled,
                       Map<String, CoolantSpec> coolants,
                       Map<String, Double> fuelEnergy, Set<String> disabledFuels, ...)
```

`coolants` 字段在 record 构造时包成不可变 map，避免外部拿到可修改的引用。

## 脚本 API

### 主 API

```java
// 两个参数：倍率默认 1.0
public static boolean registerCoolant(String coolantId, String outputId)

// 四个参数
public static boolean registerCoolant(String coolantId, String outputId,
                                       double consumptionMultiplier, double outputMultiplier)
```

**两个重载的覆盖语义不同，这是有意为之：**

| 重载 | 覆盖已有冷却剂时 |
|---|---|
| 2 参 `registerCoolant(id, output)` | 只更新流体 id 和产出，**保留原有的两个倍率**（未注册过时为 1.0） |
| 4 参 `registerCoolant(id, output, cons, out)` | **全量覆盖**，产出和两个倍率全部换成新值 |

理由：2 参版本是「只想改产出」这个常见用法的入口，如果它把倍率静默重置为 1.0，
整合包作者会很难察觉自己的速率设置被冲掉了。4 参版本是「完整重写」，语义明确。

行为：

1. 校验冷却剂流体存在（不存在 → WARN + 返回 false，不改注册表）
2. 校验产出化学品存在（不存在 → WARN + 返回 false，不改注册表）
3. 校验倍率：负数、NaN、Infinity → WARN + 返回 false。**0 允许**（含义是「不消耗也不传热」，反应堆将无法冷却）
4. 通过 → 写入注册表（upsert），返回 true

**注册表不会因为某次注册失败而进入半更新状态** —— 校验全部通过后才写。

### 查询 API

```java
public static Map<String, CoolantSpec> coolants()                    // 只读视图
public static CoolantSpec getCoolantSpec(String coolantId)          // 单条查询，没有则 null
public static ChemicalStack getCoolantOutputStack(String coolantId, long amount)
```

`isCoolant(FluidStack)` 和 `isCoolantOutput(ChemicalStack)` 保留为 `public`，内部改成查注册表：

- `isCoolant(stack)`：注册表里有没有这个流体 id
- `isCoolantOutput(stack)`：注册表里**任何一条**的 output 是否等于这个化学品 id

产出罐接受所有已注册冷却剂的产出化学品，这样玩家切换冷却剂后罐子里的旧产出不会卡死（能正常取出，也不会阻止新产出进入）。

### 删除的 API

```java
public static boolean setCoolant(String fluidId)          // 删除
public static boolean setCoolantOutput(String chemicalId) // 删除
public static String getCoolant()                         // 删除
public static String getCoolantOutput()                   // 删除
```

### `describe()`

改为列出所有冷却剂：

```
coolants:
  minecraft:water -> mekanism_extras:polonium_containing_steam (consumption x1.00, output x1.00)
  kubejs:rich_naquadah_polonium_mixture -> kubejs:naquadah (consumption x1.00, output x1.00)
```

## 运行时行为

### 罐子过滤器

```java
chemicalTanks.add(steamTank = VariableCapacityChemicalTank.output(this, this::getMaxSteam, ExtraReactorSettings::isCoolantOutput, this));
fluidTanks.add(waterTank = VariableCapacityFluidTank.input(this, this::getMaxWater, ExtraReactorSettings::isCoolant, this));
```

过滤器签名不变，只是实现改成查注册表。

### 消耗计算

`transferHeat()` 的水冷段改为：

```java
if (canGenerateSteam()) {
    FluidStack inTank = waterTank.getStack();
    CoolantSpec spec = inTank.isEmpty() ? null : ExtraReactorSettings.getCoolantSpec(idOf(inTank.getFluid()));
    if (spec != null) {
        double caseWaterHeat = GeneratorsExtraConfig.extraGenerators.reactorWaterHeatingRatio.get()
                * (lastCaseTemperature - biomeAmbientTemp)
                * spec.consumptionMultiplier();
        if (Math.abs(caseWaterHeat) > HeatAPI.EPSILON) {
            int amount = (int) (HeatUtils.getSteamEnergyEfficiency() * caseWaterHeat / HeatUtils.getWaterThermalEnthalpy());
            double outMult = spec.outputMultiplier();
            // 产出罐装不下时，按倍率反算能消耗多少，保证「消耗多少就产出多少」不被打破。
            // 产出倍率为 0 时没有产出，不构成空间限制。
            long capacityInConsumptionUnits = outMult > 0
                    ? (long) Math.floor(steamTank.getNeeded() / outMult)
                    : Long.MAX_VALUE;
            amount = (int) Math.min(amount, Math.min(waterTank.getFluidAmount(), capacityInConsumptionUnits));
            if (amount > 0) {
                waterTank.shrinkStack(amount, Action.EXECUTE, AutomationType.INTERNAL);
                long outputAmount = (long) Math.floor(amount * outMult + 1e-9);
                if (outputAmount > 0) {
                    steamTank.insert(ExtraReactorSettings.getCoolantOutputStack(spec.coolant(), outputAmount), Action.EXECUTE, AutomationType.INTERNAL);
                }
                double caseWaterHeat = GeneratorsExtraConfig.extraGenerators.reactorWaterHeatingRatio.get()
                        * (lastCaseTemperature - biomeAmbientTemp);
        if (caseWaterHeat > HeatAPI.EPSILON) {
            // 基线：用水的话要多少。倍率说的是「多少 mB 该冷却剂能顶这么多水」。
            int amount = (int) (HeatUtils.getSteamEnergyEfficiency() * caseWaterHeat / HeatUtils.getWaterThermalEnthalpy()
                    * spec.consumptionMultiplier());
            double outMult = spec.outputMultiplier();
            // 产出罐装不下时，按倍率反算能消耗多少，保证「消耗多少就产出多少」不被打破。
            // 产出倍率为 0 时没有产出，不构成空间限制。
            long capacityInConsumptionUnits = outMult > 0
                    ? (long) Math.floor(steamTank.getNeeded() / outMult)
                    : Long.MAX_VALUE;
            amount = (int) Math.min(amount, Math.min(waterTank.getFluidAmount(), capacityInConsumptionUnits));
            if (amount > 0) {
                waterTank.shrinkStack(amount, Action.EXECUTE, AutomationType.INTERNAL);
                long outputAmount = (long) Math.floor(amount * outMult + 1e-9);
                if (outputAmount > 0) {
                    steamTank.insert(ExtraReactorSettings.getCoolantOutputStack(spec.coolant(), outputAmount), Action.EXECUTE, AutomationType.INTERNAL);
                }
                // 实际带走的热 = 消耗量 × 水的当量热 ÷ 倍率，且不超过壳体给出的热。
                // 冷却剂断料时带走的热更少 —— 这正是「断料 → 过热」的机制。
                double carried = amount * HeatUtils.getWaterThermalEnthalpy() / HeatUtils.getSteamEnergyEfficiency()
                        / spec.consumptionMultiplier();
                caseWaterHeat = Math.min(caseWaterHeat, carried);
                heatCapacitor.handleHeat(-caseWaterHeat);
            }
        }
    }
}
```

要点：

- **消耗倍率只放大消耗量**，带走的热按「消耗量 × 水的当量热 ÷ 倍率」算 —— 稳态下等于热力学基线，与倍率无关
- **冷却剂断料时带走的热小于基线**，反应堆升温
- **产出罐的空间要按倍率反算可消耗量**：`amount = min(amount, floor(getNeeded() / outMult))`。
  否则罐子装不下时会多消耗冷却剂却产不出对应量的化学品
- **产出倍率允许小于 1**（例如 0.5 表示半量产出），产出量 `floor(amount * outMult)`。
  倍率为 0 时不产出任何化学品，且不构成空间限制（`capacityInConsumptionUnits` 取 `Long.MAX_VALUE`）
- **`+ 1e-9` 是浮点误差保护**：`amount * 0.1` 在二进制下可能算出 29.999999999999996，
  不加这个 epsilon 会平白少产出 1 个单位
- 罐子里是未注册的流体，或罐子空 → **不消耗、不传热**（与改动前「空罐不降温」的行为一致）
- `canGenerateSteam()` 的语义不变

### 温度与发电量预测

`getMaxPlasmaTemperature` / `getMaxCasingTemperature` / `getMinInjectionRate` / `getIgnitionTemperature` 用的是 `reactorWaterHeatingRatio` 和 `reactorCasingThermalConductivity`，**与冷却剂种类无关**（冷却剂种类只影响实际消耗与产出，不影响热力学模型）。

这一点保持现状：预测公式描述的是「水冷模式下」的理论极限，与用哪种冷却剂无关。

### 燃料与空冷

不受本次改动影响。

## JEI / EMI 展示

### 配方条目 = 燃料 × 冷却剂

每种可用燃料与每种已注册冷却剂的组合各出一条配方条目。

条目 id 形如 `mekanism_extras:naquadah/<fuelId>_<coolantId>`，例如：

```
mekanism_extras:naquadah/mekanism_extras_naquadah_uranium_fuel_kubejs_rich_naquadah_polonium_mixture
```

### 罐子（随条目变化）

- 冷却剂罐显示该条目的冷却剂
- 燃料罐显示该条目的燃料
- 产出罐显示该条目的产出化学品

### 面板（全局，category 级别）

只显示全局信息，不显示条目相关的内容：

- 空冷开关
- 可用燃料数
- 已注册冷却剂种类数

**面板的 supplier 在 category 构造时创建，所有条目共享**，所以条目相关的信息一律不进面板。

### 流体说明（全局）

每种已注册冷却剂的流体挂一条 ingredient info：

```
冷却液：液态富集硅岩-钋混合物
产出：超能硅岩
消耗倍率：x1.00
产出倍率：x1.00
```

JEI 用 `registration.addIngredientInfo(stack, NeoForgeTypes.FLUID_STACK, components)`，EMI 用 `EmiInfoRecipe`。

## 同步

客户端的 JEI/EMI 页面需要知道全部冷却剂，所以设置同步包要带上注册表。

- `Settings` record 加 `Map<String, CoolantSpec> coolants`
- `ExtraPacketSyncReactorSettings` 手写的 `StreamCodec` 增加 map 的编解码：先写条目数，再逐条写 key、output、两个 double
- `applyFromServer` 整体替换客户端的冷却剂注册表（与现有的 `clear()` + `putAll()` 风格一致）

**注意 `Settings` record 的 equals**：map 字段用内容比较，`LinkedHashMap.equals` 与 `HashMap.equals` 一样按内容比较，与顺序无关，所以 `lastSynced` 的比较逻辑仍然可靠。

## 错误处理

| 情况 | 处理 |
|---|---|
| 冷却剂流体 id 不存在 | WARN + 返回 false，注册表不变 |
| 产出化学品 id 不存在 | WARN + 返回 false，注册表不变 |
| 倍率为负数 / NaN / Infinity | WARN + 返回 false，注册表不变 |
| 消耗倍率为 0 | 允许。含义是「不消耗冷却剂也不传热」，反应堆将无法冷却。在 `describe()` 和 JEI 流体说明里显示为 x0.00 |
| 产出倍率为 0 | 允许。含义是「消耗冷却剂但不产出化学品」。在 `describe()` 和 JEI 流体说明里显示为 x0.00 |
| 罐子里是未注册的流体 | 不消耗、不传热，不产生错误日志（正常玩法：玩家放了别的流体） |
| 产出罐已满 | 按倍率反算后少消耗冷却剂（现有行为） |

**WARN 日志必须说清楚是哪个参数不合法**，参考现有 `setCoolant` 的写法。

## 迁移

整合包脚本要改：

```js
// 改动前
Reactor.setCoolant('kubejs:rich_naquadah_polonium_mixture')
Reactor.setCoolantOutput('kubejs:naquadah')

// 改动后
Reactor.registerCoolant('kubejs:rich_naquadah_polonium_mixture', 'kubejs:naquadah')
Reactor.registerCoolant('minecraft:water', 'mekanism_extras:polonium_containing_steam')
```

倍率默认 1.0，要调就传四个参数。

**不改的后果**：脚本调用不存在的方法，Rhino 会抛 `EvaluatorException: Java class "com.jerry.mekextras.api.ExtraReactorSettings" has no public instance field or method named "setCoolant"`，server script 加载失败。

## 测试方案

### 单元级（KubeJS server script，dev server）

1. 注册表初始状态：默认有 water 条目
2. `registerCoolant` 覆盖已有冷却剂 → 条目数不变，值全换新
3. `registerCoolant` 注册新冷却剂 → 条目数 +1，追加到末尾
4. 非法流体 / 非法化学品 / 负倍率 → 返回 false，注册表不变
5. `coolants()` 返回的 map 与注册表一致
6. `isCoolant` / `isCoolantOutput` 对已注册 / 未注册的 id 判断正确

### 行为级（KubeJS server script）

7. 冷却剂罐装已注册冷却剂 A → 消耗 A，产出 A 的产出化学品
8. 冷却剂罐装已注册冷却剂 B → 消耗 B，产出 B 的产出化学品
9. 冷却剂罐装未注册流体 → 不消耗、不产出
10. 消耗倍率 0.5 → 消耗量是倍率 1.0 时的一半
11. 产出倍率 2.0 → 产出量是倍率 1.0 时的两倍
12. 产出倍率 0.5 → 产出量约为一半（向下取整），且**不会**因为倍率小于 1 而退化成 1.0
13. 消耗倍率 0 → 不消耗冷却剂、不传热，反应堆温度上升
14. 产出倍率 0 → 消耗冷却剂但产出罐不增加
15. 2 参 `registerCoolant` 覆盖已有冷却剂时**保留原倍率**；4 参版本全量覆盖

### 集成级（用户实测）

16. JEI 页面：条目数 = 燃料数 × 冷却剂数，每条的罐子显示正确的冷却剂和产出
17. JEI 流体说明：显示消耗倍率、产出倍率、产出
18. 反应堆 GUI：冷却剂罐能装两种冷却剂，产出罐能收到两种产出
19. 多人服：客户端 JEI 页面显示与脚本一致的冷却剂列表（验证同步包）

### 回归

20. 改动前的行为：脚本不注册任何冷却剂时，反应堆的消耗与产出与改动前完全一致
21. 空冷开关、燃料设置、多方块结构不受影响

## 不做的事

- **不加配置文件项**。速率调节走脚本 API，配置项是额外范围。
- **不改热力学模型**。`reactorWaterHeatingRatio` 等配置项的语义不变。
- **不做冷却剂混装**。Mekanism 的罐子物理上做不到。
- **不改燃料系统**。燃料注册与禁用逻辑不受影响。
