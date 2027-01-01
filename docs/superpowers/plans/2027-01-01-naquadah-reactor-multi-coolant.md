# 硅岩反应堆多冷却剂与速率调节 —— 实施计划

> **For agentic workers:** REQUIRED SUB-SKILL: Use subagent-driven-development (recommended) or executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** 让硅岩反应堆同时支持多种冷却剂，每种冷却剂有各自的配对产出，并可通过脚本 API 调节消耗速率与产出速率。

**Architecture:** 在 `ExtraReactorSettings` 里用一张有序注册表（`LinkedHashMap<冷却剂流体id, CoolantSpec>`）取代现有的「单个冷却剂 + 单个产出」字段。反应堆在 `transferHeat()` 里按罐中实际装着的冷却剂查表，取出它的两个倍率参与计算。设置同步包带上整张注册表，客户端的 JEI/EMI 页面才能显示全部冷却剂。

**Tech Stack:** Java 21、NeoForge 21.1.268、Mekanism 10.7.19.85、JEI 19.19、EMI 1.1.22、KubeJS（测试载体）

**Spec:** `docs/superpowers/specs/2027-01-01-naquadah-reactor-multi-coolant-design.md`

## Global Constraints

- 分支 `1.21.1`，基线提交 `de705359`
- JDK：必须用 `D:\working\mc\dragonwell-21.0.5.0.5+9-GA`（系统默认的 JDK 25 不被 Gradle 8.9 支持）
- 提交信息用英文、陈述式、无前缀
- 提交前确认 `local_libs/`、`runs/`、`build/`、`tools/runserver.json` 未被暂存
- 每次提交后更新 `.superpowers/sdd/2026-12-31-naquadah-reactor-jei-and-cooling/progress.md`，commit hash 用 `git log --oneline -1` 实际取值
- **测试一律用 KubeJS server script + 快速测试工具**，不要用 `gradlew runServer`（那是 9.5 分钟）：
  - 写脚本到 `runs/server/kubejs/server_scripts/zz_test_tN.js`（该目录不入 git）
  - 编译：`tools\compile-fast.ps1`
  - 运行：`tools\run-server-fast.ps1 zz_test_tN.js`
  - **一个循环约 40 秒**
- 测试脚本里**不要用数组/List 的索引访问**（Rhino 的 `arr[i]` 对 Java 数组和 List 都会返回第 0 个元素）。用 `toString()` 一次性输出，或用静态字段直接访问
- 每写完一个 `.ps1` 都要跑 `tools\fix-ps1.ps1 -Path <文件>`（Windows PowerShell 5.1 读无 BOM 的 .ps1 会按 ANSI，中文注释会破坏解析）
- Mekanism API 陷阱：`ChemicalStack.is(TagKey)` 恒为 false，要用 `ChemicalStack.is(TagKey)`；`new ChemicalStack(Chemical, long)` 已废弃，要用 `new ChemicalStack(chemical.getAsHolder(), amount)`

## Review Focus

下面五条是 spec 暗示、但最容易被实现漏掉或做错的。每一行都在某个 Task 的步骤里有对应的测试。

1. **产出倍率小于 1 必须真的减半** —— `0.5` 不能因为整型截断退化成 `1.0`（原稿就踩过这个坑）
2. **2 参 `registerCoolant` 覆盖已有冷却剂时必须保留原倍率** —— 否则整合包作者只想改产出，却把自己的速率设置被静默重置
3. **产出罐空间不足时必须按倍率反算消耗量** —— 不能多消耗冷却剂却产不出对应量的化学品
4. **冷却剂罐里是未注册流体时必须不消耗、不传热，也不刷错误日志** —— 玩家放错流体是正常玩法
5. **消耗倍率为 0 时传热量必须是 0** —— 反应堆必须真的停止降温，而不是继续靠壳体散热

---

### Task 1: 冷却剂注册表与脚本 API

**Files:**
- Modify: `src/main/java/com/jerry/mekextras/api/ExtraReactorSettings.java`

**Interfaces:**
- Consumes: 现有的私有方法 `fluid(String id)`、`chemical(String id)`（同文件内）
- Produces:
  ```java
  public record CoolantSpec(String coolant, String output,
                             double consumptionMultiplier, double outputMultiplier) {}
  public static boolean registerCoolant(String coolantId, String outputId)
  public static boolean registerCoolant(String coolantId, String outputId,
                                         double consumptionMultiplier, double outputMultiplier)
  public static Map<String, CoolantSpec> coolants()
  public static CoolantSpec getCoolantSpec(String coolantId)   // 没有则 null
  public static ChemicalStack getCoolantOutputStack(String coolantId, long amount)
  public static boolean isCoolant(FluidStack stack)
  public static boolean isCoolantOutput(ChemicalStack stack)
  ```
  `Settings` record 的新形状（供 Task 3 使用）：
  ```java
  public record Settings(double energyMultiplier, boolean airCoolingEnabled,
                         Map<String, CoolantSpec> coolants,
                         Map<String, Double> fuelEnergy, Map<String, Double> registeredFuels,
                         Set<String> disabledFuels) {}
  ```

  **注意**：现有的 `Settings` 有 7 个字段，`coolantFluid` / `coolantOutput` 两个被
  `coolants` 这一个字段取代，**`registeredFuels` 不能漏**。

- [ ] **Step 1: 写失败的测试**

  建 `runs/server/kubejs/server_scripts/zz_test_t1.js`：

  ```js
  const R = Java.loadClass('com.jerry.mekextras.api.ExtraReactorSettings')
  const T = { done: false }
  ServerEvents.tick(e => {
      if (T.done) return
      T.done = true
      // 初始状态：默认有 water 条目
      console.info('[T1] 初始注册表 = ' + R.coolants().toString())
      // 2 参注册新冷却剂：倍率默认 1.0
      console.info('[T2] 注册新冷却剂 = ' + R.registerCoolant('kubejs:rich_naquadah_polonium_mixture', 'kubejs:naquadah'))
      console.info('[T3] 注册后条数 = ' + R.coolants().size())
      // 4 参覆盖已有条目
      console.info('[T4] 4参覆盖 = ' + R.registerCoolant('kubejs:rich_naquadah_polonium_mixture', 'kubejs:naquadah', 0.5, 2.0))
      console.info('[T5] 覆盖后条数 = ' + R.coolants().size())
      console.info('[T6] 覆盖后内容 = ' + R.getCoolantSpec('kubejs:rich_naquadah_polonium_mixture').toString())
      // 2 参覆盖：应保留原倍率 0.5 / 2.0
      console.info('[T7] 2参覆盖后 = ' + R.registerCoolant('kubejs:rich_naquadah_polonium_mixture', 'kubejs:naquadah'))
      console.info('[T8] 2参覆盖后内容 = ' + R.getCoolantSpec('kubejs:rich_naquadah_polonium_mixture').toString())
      // 非法输入
      console.info('[T9] 非法流体 = ' + R.registerCoolant('kubejs:not_a_fluid', 'kubejs:naquadah'))
      console.info('[T10] 非法化学品 = ' + R.registerCoolant('minecraft:water', 'kubejs:not_a_chemical'))
      console.info('[T11] 负倍率 = ' + R.registerCoolant('minecraft:water', 'mekanism_extras:polonium_containing_steam', -1.0, 1.0))
      console.info('[T12] NaN倍率 = ' + R.registerCoolant('minecraft:water', 'mekanism_extras:polonium_containing_steam', NaN, 1.0))
      console.info('[T13] 非法后条数 = ' + R.coolants().size())
      // 过滤器：只认已注册的
      console.info('[T14] isCoolant(已注册的水) = ' + R.isCoolant(FluidStack.of(FLUIDS.WATER, 1)))
      console.info('[T15] isCoolant(未注册的岩浆) = ' + R.isCoolant(FluidStack.of(FLUIDS.LAVA, 1)))
      console.info('[T16] isCoolantOutput(已注册的产出) = ' + R.isCoolantOutput(new ChemicalStack(GenExtraChemicals.POLONIUM_CONTAINING_STEAM.get().getAsHolder(), 1)))
      console.info('[T17] isCoolantOutput(未注册的产出) = ' + R.isCoolantOutput(new ChemicalStack(MekanismChemicals.STEAM.get().getAsHolder(), 1)))
      console.info('[T18] 最终注册表 = ' + R.coolants().toString())
      console.info('[TASK_DONE]')
      e.server.stop()
  })
  ```

  脚本开头需要三个 import：
  ```js
  const FluidStack = Java.loadClass('net.neoforged.neoforge.fluids.FluidStack')
  const FLUIDS = Java.loadClass('net.minecraft.world.level.material.Fluids')
  const ChemicalStack = Java.loadClass('mekanism.api.chemical.ChemicalStack')
  const GenExtraChemicals = Java.loadClass('com.jerry.genextras.common.registries.GenExtraChemicals')
  const MekanismChemicals = Java.loadClass('mekanism.common.registries.MekanismChemicals')
  ```

  **用 `new ChemicalStack(chemical.getAsHolder(), amount)` 而不是 `ChemicalStack.of(...)`** ——
  Mekanism 的 `ChemicalStack` 有多个 `of` 重载，Rhino 会报方法歧义。
  `Fluids.WATER` / `Fluids.LAVA` 是原版常量，`FluidStack.of(Fluid, int)` 只有一个重载，可以用。

- [ ] **Step 2: 运行测试确认失败**

  Run: `tools\compile-fast.ps1` 然后 `tools\run-server-fast.ps1 zz_test_t1.js`
  Expected: 脚本报错，`R.coolants()` 找不到方法（`EvaluatorException: ... has no public instance field or method named "coolants"`）

- [ ] **Step 3: 在 `ExtraReactorSettings` 里实现注册表与 API**

  1. 新增 `CoolantSpec` record（嵌套在 `ExtraReactorSettings` 内），构造器里 `Objects.requireNonNull` 两个 id
  2. 字段 `private static volatile Map<String, CoolantSpec> COOLANTS = defaultCoolants();`
     `defaultCoolants()` 返回 `LinkedHashMap`，初始只有一条：
     key `"minecraft:water"` → `new CoolantSpec("minecraft:water", "mekanism_extras:polonium_containing_steam", 1.0D, 1.0D)`
  3. `registerCoolant(String, String)`：查已有条目，**保留已有倍率**（没有则 1.0），产出用新值
  4. `registerCoolant(String, String, double, double)`：全量覆盖
  5. 两个方法都先校验再写：流体不存在 / 化学品不存在 / 倍率为负数、NaN、Infinity → `MekanismExtras.LOGGER.warn(...)` + 返回 false
     **WARN 文案要指明是哪个参数不合法**
  6. 写入用 copy-on-write：复制成新的 `LinkedHashMap` → `put` → `Collections.unmodifiableMap` → 整体赋给 `COOLANTS`
  7. `coolants()` 返回 `COOLANTS`（已是不可变）
  8. `getCoolantSpec(String)` 返回 `COOLANTS.get(id)`，没有则 `null`
  9. `getCoolantOutputStack(String coolantId, long amount)`：查 spec → 查 `chemical(spec.output())` → 构造栈；不存在则 `ChemicalStack.EMPTY`
  10. `isCoolant(FluidStack)`：取 `stack.getFluid()` 的 id，在注册表里查
  11. `isCoolantOutput(ChemicalStack)`：注册表里**任何一条**的 `output` 等于该化学品 id 就算 true
  12. **删除** `setCoolant`、`setCoolantOutput`、`getCoolant`、`getCoolantOutput`、旧的 `getCoolantOutputStack(long)`、旧的 `resetCoolant()`；`reset()` 里改为把 `COOLANTS` 恢复成 `defaultCoolants()`
  13. `Settings` record：删掉 `coolantFluid`/`coolantOutput`，加上 `Map<String, CoolantSpec> coolants`；构造时包成 `Collections.unmodifiableMap(new LinkedHashMap<>(coolants))`
  14. `currentSettings()` 传入 `COOLANTS`；`applyFromServer(Settings)` 用 copy-on-write 整体替换客户端的 `COOLANTS`
  15. `describe()`：删掉 `coolant = ` 和 `coolantOutput = ` 两行，改成
      ```
      coolants:
        minecraft:water -> mekanism_extras:polonium_containing_steam (consumption x1.00, output x1.00)
      ```
      倍率格式用 `String.format(Locale.ROOT, "%.2f", mult)`

- [ ] **Step 4: 运行测试确认通过**

  Run: `tools\compile-fast.ps1` 然后 `tools\run-server-fast.ps1 zz_test_t1.js`
  Expected: `[TASK_DONE]`，且
  - `[T1]` 初始注册表含 water 一条
  - `[T3]` 注册后条数 = 2
  - `[T5]` 4 参覆盖后条数仍 = 2（不新增）
  - `[T6]` 覆盖后倍率是 0.5 / 2.0
  - `[T8]` 2 参覆盖后倍率**仍是** 0.5 / 2.0
  - `[T9]`~`[T12]` 全部返回 false
  - `[T13]` 非法注册后条数不变

- [ ] **Step 5: 提交**

  ```bash
  git add src/main/java/com/jerry/mekextras/api/ExtraReactorSettings.java
  git commit -m "Replace the single coolant setting with a coolant registry"
  ```

---

### Task 2: 反应堆按冷却剂种类消耗并产出

**Files:**
- Modify: `src/main/java/com/jerry/genextras/common/content/naquadah/NaquadahReactorMultiblockData.java`

**Interfaces:**
- Consumes: Task 1 的 `ExtraReactorSettings.CoolantSpec`、`getCoolantSpec(String)`、`getCoolantOutputStack(String, long)`
- Produces:
  ```java
  // 供测试直接调用的纯计算方法
  public static int computeCoolantConsumption(double caseWaterHeat, ExtraReactorSettings.CoolantSpec spec,
                                              int coolantAvailable, long outputSpace)
  public static long computeCoolantOutput(int consumed, double outputMultiplier)
  ```

  **`spec` 为 null 时 `computeCoolantConsumption` 返回 0** —— 罐里是未注册的流体时，
  反应堆不消耗、不传热。

- [ ] **Step 1: 写失败的测试**

  建 `runs/server/kubejs/server_scripts/zz_test_t2.js`：

  ```js
  const R = Java.loadClass('com.jerry.mekextras.api.ExtraReactorSettings')
  const MBD = Java.loadClass('com.jerry.genextras.common.content.naquadah.NaquadahReactorMultiblockData')
  const T = { done: false }
  ServerEvents.tick(e => {
      if (T.done) return
      T.done = true
      const OUT = 'mekanism_extras:polonium_containing_steam'
      // 倍率 1.0：消耗 = 热力学基线
      R.registerCoolant('minecraft:water', OUT, 1.0, 1.0)
      const base = MBD.computeCoolantConsumption(1000.0, R.getCoolantSpec('minecraft:water'), 10000, 100000)
      console.info('[T1] 倍率1.0 消耗 = ' + base)
      console.info('[T2] 倍率1.0 产出 = ' + MBD.computeCoolantOutput(base, 1.0))
      // 消耗倍率 0.5：消耗应约为一半
      R.registerCoolant('minecraft:water', OUT, 0.5, 1.0)
      const half = MBD.computeCoolantConsumption(1000.0, R.getCoolantSpec('minecraft:water'), 10000, 100000)
      console.info('[T3] 倍率0.5 消耗 = ' + half + '  基线 = ' + base + '  比值 = ' + (base > 0 ? (half / base).toFixed(3) : 'n/a'))
      // 消耗倍率 0：消耗为 0
      R.registerCoolant('minecraft:water', OUT, 0.0, 1.0)
      console.info('[T4] 消耗倍率0 消耗 = ' + MBD.computeCoolantConsumption(1000.0, R.getCoolantSpec('minecraft:water'), 10000, 100000))
      // 产出倍率 0.5：产出减半且不退化成 1.0；消耗量不受产出倍率影响
      R.registerCoolant('minecraft:water', OUT, 1.0, 0.5)
      console.info('[T5] 产出倍率0.5 消耗 = ' + MBD.computeCoolantConsumption(1000.0, R.getCoolantSpec('minecraft:water'), 10000, 100000))
      console.info('[T6] 产出倍率0.5 产出 = ' + MBD.computeCoolantOutput(100, 0.5))
      console.info('[T7] 产出倍率0 产出 = ' + MBD.computeCoolantOutput(100, 0.0))
      // 产出空间不足：必须按倍率反算消耗量
      R.registerCoolant('minecraft:water', OUT, 1.0, 2.0)
      console.info('[T8] 产出倍率2 空间50 可消耗 = ' + MBD.computeCoolantConsumption(1000.0, R.getCoolantSpec('minecraft:water'), 10000, 50))
      console.info('[T9] 冷却剂不足 可消耗 = ' + MBD.computeCoolantConsumption(1000.0, R.getCoolantSpec('minecraft:water'), 3, 100000))
      // 未注册的冷却剂：spec 为 null，必须完全不消耗
      console.info('[T10] 未注册冷却剂 消耗 = ' + MBD.computeCoolantConsumption(1000.0, R.getCoolantSpec('minecraft:lava'), 10000, 100000))
      console.info('[T11] null spec 消耗 = ' + MBD.computeCoolantConsumption(1000.0, null, 10000, 100000))
      console.info('[TASK_DONE]')
      e.server.stop()
  })
  ```

  **`[T3]` 的比值应约等于 0.5**（允许整数误差，比值在 0.49~0.51 之间）。
  **`[T5]` 应与 `[T1]` 相等** —— 产出倍率不影响消耗量。
  **`[T10]` / `[T11]` 必须是 0** —— 罐里是未注册流体时不消耗、不传热。

- [ ] **Step 2: 运行测试确认失败**

  Run: `tools\compile-fast.ps1` 然后 `tools\run-server-fast.ps1 zz_test_t2.js`
  Expected: 报错，`computeCoolantConsumption` 找不到方法

- [ ] **Step 3: 实现纯计算方法并接入 `transferHeat()`**

  在 `NaquadahReactorMultiblockData` 里加两个静态方法：

  ```java
  /**
   * 计算这一 tick 能消耗多少冷却剂。
   *
   * @param caseWaterHeat 壳体传给冷却剂的热量（尚未乘消耗倍率）
   * @param spec 冷却剂配置
   * @param coolantAvailable 冷却剂罐里现有的量
   * @param outputSpace 产出罐剩余空间
   * @return 消耗量（mB）；不能消耗时返回 0
   */
  public static int computeCoolantConsumption(double caseWaterHeat, CoolantSpec spec,
                                              int coolantAvailable, long outputSpace) {
      if (spec == null) {
          //The tank holds a fluid that is not registered as a coolant, so nothing is consumed
          return 0;
      }
      double effectiveHeat = caseWaterHeat * spec.consumptionMultiplier();
      if (Math.abs(effectiveHeat) <= HeatAPI.EPSILON) {
          return 0;
      }
      int amount = (int) (HeatUtils.getSteamEnergyEfficiency() * effectiveHeat / HeatUtils.getWaterThermalEnthalpy());
      double outMult = spec.outputMultiplier();
      // 产出罐装不下时按倍率反算能消耗多少；产出倍率为 0 时没有产出，不构成空间限制
      long capacity = outMult > 0 ? (long) Math.floor(outputSpace / outMult) : Long.MAX_VALUE;
      return (int) Math.min(amount, Math.min(coolantAvailable, capacity));
  }

  public static long computeCoolantOutput(int consumed, double outputMultiplier) {
      // + 1e-9 是浮点误差保护：consumed * 0.1 可能算出 29.999999999999996
      return (long) Math.floor(consumed * outputMultiplier + 1e-9);
  }
  ```

  `transferHeat()` 的水冷段改为：

  ```java
  if (canGenerateSteam()) {
      FluidStack inTank = waterTank.getStack();
      CoolantSpec spec = inTank.isEmpty() ? null
              : ExtraReactorSettings.getCoolantSpec(idOf(inTank.getFluid()));
      if (spec != null) {
          double caseWaterHeat = GeneratorsExtraConfig.extraGenerators.reactorWaterHeatingRatio.get()
                  * (lastCaseTemperature - biomeAmbientTemp);
          int amount = computeCoolantConsumption(caseWaterHeat, spec, waterTank.getFluidAmount(), steamTank.getNeeded());
          if (amount > 0) {
              MekanismUtils.logMismatchedStackSize(waterTank.shrinkStack(amount, Action.EXECUTE), amount);
              long outputAmount = computeCoolantOutput(amount, spec.outputMultiplier());
              if (outputAmount > 0) {
                  steamTank.insert(ExtraReactorSettings.getCoolantOutputStack(spec.coolant(), outputAmount), Action.EXECUTE, AutomationType.INTERNAL);
              }
              caseWaterHeat = amount * HeatUtils.getWaterThermalEnthalpy() / HeatUtils.getSteamEnergyEfficiency();
              heatCapacitor.handleHeat(-caseWaterHeat);
          }
      }
  }
  ```

  `idOf(Fluid)` 取 `BuiltInRegistries.FLUID.getKey(fluid)` 的 `toString()`。

  **同时把测试脚本的 `[T3]` 改成真正的断言**：先在倍率 1.0 下取基线，再注册倍率 0.5，比较两者之比应为 0.5（允许 ±1 的整数误差）。

- [ ] **Step 4: 运行测试确认通过**

  Run: `tools\compile-fast.ps1` 然后 `tools\run-server-fast.ps1 zz_test_t2.js`
  Expected: `[TASK_DONE]`，且
  - `[T4]` 消耗倍率 0 → 消耗 = 0
  - `[T5]` 产出倍率 0.5 时消耗量与倍率 1.0 时**相同**（产出倍率不影响消耗）
  - `[T6]` `computeCoolantOutput(100, 0.5)` = 50（不是 100）
  - `[T7]` `computeCoolantOutput(100, 0.0)` = 0
  - `[T8]` 产出倍率 2、空间 50 → 可消耗 ≤ 25
  - `[T9]` 冷却剂只剩 3 → 可消耗 ≤ 3
  - `[T3]` 消耗倍率 0.5 的消耗约为倍率 1.0 的一半（比值 0.49~0.51）
  - `[T10]` / `[T11]` 未注册流体 / null spec → 消耗 = 0

- [ ] **Step 5: 提交**

  ```bash
  git add src/main/java/com/jerry/genextras/common/content/naquadah/NaquadahReactorMultiblockData.java
  git commit -m "Consume and produce per coolant type in the naquadah reactor"
  ```

---

### Task 3: 设置同步包带上冷却剂注册表

**Files:**
- Modify: `src/main/java/com/jerry/mekextras/common/network/to_client/ExtraPacketSyncReactorSettings.java`

**Interfaces:**
- Consumes: Task 1 的 `ExtraReactorSettings.Settings.coolants()`、`ExtraReactorSettings.CoolantSpec`
- Produces: 无新增公开 API（同步包本身已注册）

- [ ] **Step 1: 写失败的测试**

  建 `runs/server/kubejs/server_scripts/zz_test_t3.js`：

  ```js
  const R = Java.loadClass('com.jerry.mekextras.api.ExtraReactorSettings')
  const PK = Java.loadClass('com.jerry.mekextras.common.network.to_client.ExtraPacketSyncReactorSettings')
  const Netty = Java.loadClass('io.netty.buffer.Unpooled')
  const RFB = Java.loadClass('net.minecraft.network.RegistryFriendlyByteBuf')
  const T = { done: false }
  ServerEvents.tick(e => {
      if (T.done) return
      T.done = true
      R.registerCoolant('minecraft:water', 'mekanism_extras:polonium_containing_steam', 0.5, 2.0)
      R.registerCoolant('kubejs:rich_naquadah_polonium_mixture', 'kubejs:naquadah', 1.0, 1.0)
      const buf = new RFB(Netty.buffer(), e.server.registryAccess())
      PK.STREAM_CODEC.encode(buf, new PK(R.currentSettings()))
      console.info('[T1] 写入后字节数 = ' + buf.readableBytes())
      const back = PK.STREAM_CODEC.decode(buf)
      console.info('[T2] 读回的冷却剂 = ' + back.settings().coolants().toString())
      console.info('[T3] 读回的条数 = ' + back.settings().coolants().size())
      console.info('[TASK_DONE]')
      e.server.stop()
  })
  ```

  **`STREAM_CODEC` 的 buf 类型是 `RegistryFriendlyByteBuf`**（不是 `FriendlyByteBuf`），
  构造器要 `RegistryAccess` —— 服务端上用 `e.server.registryAccess()` 拿。
  编解码是 `StreamCodec` 的 `encode` / `decode`，**`IMekanismPacket` 没有 write 方法**。

- [ ] **Step 2: 运行测试确认失败**

  Run: `tools\compile-fast.ps1` 然后 `tools\run-server-fast.ps1 zz_test_t3.js`
  Expected: 报错 —— `ExtraPacketSyncReactorSettings` 没有接受 `Settings` 的构造器，或读回的设置里没有冷却剂

- [ ] **Step 3: 实现 map 的编解码**

  `ExtraPacketSyncReactorSettings` 的 `StreamCodec` 增加冷却剂注册表的编解码：
  - 编码：先写条目数（varint），再逐条写 key（utf）、output（utf）、consumptionMultiplier（double）、outputMultiplier（double）
  - 解码：反向读；条目数用 `readVarInt`
  - **`coolant` / `output` 用 `readUtf` / `writeUtf`**

  `applyFromServer` 里把收到的注册表整体替换客户端的（copy-on-write，与 Task 1 一致）。

  **注意**：`ExtraPacketSyncReactorSettings` 的解码器是手写的 `StreamCodec`。读 double 用 `readDouble`，写用 `writeDouble`。

- [ ] **Step 4: 运行测试确认通过**

  Run: `tools\compile-fast.ps1` 然后 `tools\run-server-fast.ps1 zz_test_t3.js`
  Expected: `[TASK_DONE]`，`[T2]` 读回的冷却剂里两条的 id、产出和两个倍率都与写入时一致，`[T3]` 条数 = 2

- [ ] **Step 5: 提交**

  ```bash
  git add src/main/java/com/jerry/mekextras/common/network/to_client/ExtraPacketSyncReactorSettings.java
  git commit -m "Sync the coolant registry to the client"
  ```

---

### Task 4: JEI / EMI 配方条目按燃料 × 冷却剂生成

**Files:**
- Modify: `src/main/java/com/jerry/mekextras/common/recipe_viewer/recipe/NaquadahReactorRecipeViewerRecipe.java`

**Interfaces:**
- Consumes: Task 1 的 `ExtraReactorSettings.coolants()`、`getCoolantSpec(String)`
- Produces: `getNaquadahReactorRecipes()` 的返回条目集合变化（每个条目带自己的冷却剂与产出）

- [ ] **Step 1: 写失败的测试**

  建 `runs/server/kubejs/server_scripts/zz_test_t4.js`：

  ```js
  const R = Java.loadClass('com.jerry.mekextras.api.ExtraReactorSettings')
  const RR = Java.loadClass('com.jerry.mekextras.common.recipe_viewer.recipe.NaquadahReactorRecipeViewerRecipe')
  const T = { done: false }
  ServerEvents.tick(e => {
      if (T.done) return
      T.done = true
      R.registerCoolant('minecraft:water', 'mekanism_extras:polonium_containing_steam', 1.0, 1.0)
      R.registerCoolant('kubejs:rich_naquadah_polonium_mixture', 'kubejs:naquadah', 1.0, 1.0)
      const list = RR.getNaquadahReactorRecipes()
      console.info('[T1] 条目数 = ' + list.size())
      console.info('[T2] 燃料数 = ' + R.fuels().size())
      console.info('[T3] 冷却剂数 = ' + R.coolants().size())
      console.info('[T4] 全部条目 = ' + list.toString())
      console.info('[TASK_DONE]')
      e.server.stop()
  })
  ```

- [ ] **Step 2: 运行测试确认失败**

  Run: `tools\compile-fast.ps1` 然后 `tools\run-server-fast.ps1 zz_test_t4.js`
  Expected: `[T1]` 条目数 = 燃料数（只有 1 个冷却剂），不是 燃料数 × 冷却剂数

- [ ] **Step 3: 改成双重循环**

  `getNaquadahReactorRecipes()` 改为：外层遍历 `availableFuels()`，内层遍历 `ExtraReactorSettings.coolants()`，
  每个组合生成一条 `NaquadahReactorRecipeViewerRecipe(id, coolant, fuel, output)`。

  - `coolant` 用该条目的 `FluidStackIngredient`
  - `output` 用该冷却剂的产出化学品
  - 产出化学品不存在时跳过该组合（不生成条目），不要让整页挂掉
  - id 格式：`ResourceLocation.fromNamespaceAndPath("mekanism_extras", "naquadah/" + fuelId.replace(':', '_') + "_" + coolantId.replace(':', '_'))`
    例如 `mekanism_extras:naquadah/mekanism_extras_naquadah_uranium_fuel_kubejs_rich_naquadah_polonium_mixture`

  **`getMaxSteam` 那条产出罐容量的语义不变。**

- [ ] **Step 4: 运行测试确认通过**

  Run: `tools\compile-fast.ps1` 然后 `tools\run-server-fast.ps1 zz_test_t4.js`
  Expected: `[T1]` 条目数 = 燃料数 × 冷却剂数；`[T4]` 里每个条目的冷却剂和产出都对应得上

- [ ] **Step 5: 提交**

  ```bash
  git add src/main/java/com/jerry/mekextras/common/recipe_viewer/recipe/NaquadahReactorRecipeViewerRecipe.java
  git commit -m "List every coolant combination in the reactor recipe page"
  ```

---

### Task 5: JEI / EMI 面板与冷却剂流体说明

**Files:**
- Modify: `src/main/java/com/jerry/mekextras/client/recipe_viewer/jei/NaquadahReactorRecipeCategory.java`
- Modify: `src/main/java/com/jerry/mekextras/client/recipe_viewer/jei/ExtrasJEI.java`
- Modify: `src/main/java/com/jerry/mekextras/client/recipe_viewer/emi/recipe/NaquadahReactorEmiRecipe.java`
- Modify: `src/main/java/com/jerry/mekextras/client/recipe_viewer/emi/ExtrasEmi.java`
- Modify: `src/main/java/com/jerry/genextras/common/GenExtraLang.java`
- Modify: `src/main/resources/assets/mekanism_extras/lang/{en_us,es_es,es_mx,ja_jp,pt_br,ru_ru,zh_cn}.json`

**Interfaces:**
- Consumes: Task 1 的 `ExtraReactorSettings.coolants()`、`getCoolantSpec(String)`
- Produces:
  ```java
  // GenExtraLang 新增
  NAQUADAH_REACTOR_CONSUMPTION_RATE("reactor", "consumption_rate")
  NAQUADAH_REACTOR_OUTPUT_RATE("reactor", "output_rate")
  ```
  对应的翻译 key：`reactor.mekanism_extras.consumption_rate`、`reactor.mekanism_extras.output_rate`

- [ ] **Step 1: 写失败的测试**

  建 `runs/server/kubejs/server_scripts/zz_test_t5.js`：

  ```js
  const R = Java.loadClass('com.jerry.mekextras.api.ExtraReactorSettings')
  const G = Java.loadClass('com.jerry.genextras.common.GenExtraLang')
  const T = { done: false }
  ServerEvents.tick(e => {
      if (T.done) return
      T.done = true
      console.info('[T1] 消耗倍率key = ' + G.NAQUADAH_REACTOR_CONSUMPTION_RATE.getTranslationKey())
      console.info('[T2] 产出倍率key = ' + G.NAQUADAH_REACTOR_OUTPUT_RATE.getTranslationKey())
      console.info('[T3] describe = ' + R.describe().toString())
      console.info('[TASK_DONE]')
      e.server.stop()
  })
  ```

- [ ] **Step 2: 运行测试确认失败**

  Run: `tools\compile-fast.ps1` 然后 `tools\run-server-fast.ps1 zz_test_t5.js`
  Expected: 报错 —— `NAQUADAH_REACTOR_CONSUMPTION_RATE` 字段不存在

- [ ] **Step 3: 实现面板与流体说明**

  1. `GenExtraLang` 加两个枚举常量，格式与已有的 `NAQUADAH_REACTOR_COOLANT` 一致
  2. 7 个语言文件各加两条，值必须带 `%1$s` 占位符（否则参数会被丢弃，只剩标签）：
     - `reactor.mekanism_extras.consumption_rate`：中文 `"消耗倍率：x%1$s"`，英文 `"Consumption Rate: x%1$s"`
     - `reactor.mekanism_extras.output_rate`：中文 `"产出倍率：x%1$s"`，英文 `"Output Rate: x%1$s"`
     - 其余语言用对应语言写
  3. **面板**（`NaquadahReactorRecipeCategory` 与 `NaquadahReactorEmiRecipe`）：
     面板只显示全局信息 —— 空冷开关、可用燃料数、已注册冷却剂种类数。
     **冷却剂和产出由罐子显示（随条目变化），一律不进面板**（面板的 supplier 被所有条目共享）
  4. **流体说明**（`ExtrasJEI.registerRecipes` 与 `ExtrasEmi.addCategories`）：
     为每种已注册冷却剂挂一条 ingredient info，内容四行：
     ```
     冷却液：<冷却剂显示名>
     产出：<产出化学品显示名>
     消耗倍率：x1.00
     产出倍率：x1.00
     ```
     倍率用 `String.format(Locale.ROOT, "%.2f", mult)`
     JEI 用 `registration.addIngredientInfo(stack, NeoForgeTypes.FLUID_STACK, components)`
     EMI 用 `EmiInfoRecipe`

- [ ] **Step 4: 运行测试确认通过**

  Run: `tools\compile-fast.ps1` 然后 `tools\run-server-fast.ps1 zz_test_t5.js`
  Expected: `[TASK_DONE]`，两个 key 正确，`[T3]` 的 describe 里列出了所有冷却剂及其倍率

- [ ] **Step 5: 提交**

  ```bash
  git add src/main/java/com/jerry/genextras/common/GenExtraLang.java \
          src/main/java/com/jerry/mekextras/client/recipe_viewer/jei/NaquadahReactorRecipeCategory.java \
          src/main/java/com/jerry/mekextras/client/recipe_viewer/jei/ExtrasJEI.java \
          src/main/java/com/jerry/mekextras/client/recipe_viewer/emi/recipe/NaquadahReactorEmiRecipe.java \
          src/main/java/com/jerry/mekextras/client/recipe_viewer/emi/ExtrasEmi.java \
          src/main/resources/assets/mekanism_extras/lang
  git commit -m "Show the coolant rates in the recipe viewer"
  ```

---

### Task 6: 整合包脚本迁移与打包安装

**Files:**
- Modify: `D:\working\mc\.minecraft\versions\1.21.1-NeoForge_21.1.268\kubejs\server_scripts\mekanism_extras.js`（整合包侧，不在 git 内）
- Modify: `D:\working\mc\.minecraft\versions\1.21.1-NeoForge_21.1.268\runs\server\kubejs\server_scripts\` 下的同步副本

**Interfaces:**
- Consumes: Task 1 的 `registerCoolant(String, String)` 与 Task 4 的条目生成
- Produces: 无（这是集成步骤）

- [ ] **Step 1: 改整合包脚本**

  读 `kubejs/server_scripts/mekanism_extras.js`，把

  ```js
  Reactor.setCoolant('kubejs:rich_naquadah_polonium_mixture')
  Reactor.setCoolantOutput('kubejs:naquadah')
  ```

  换成

  ```js
  Reactor.registerCoolant('kubejs:rich_naquadah_polonium_mixture', 'kubejs:naquadah')
  Reactor.registerCoolant('minecraft:water', 'mekanism_extras:polonium_containing_steam')
  ```

  **改之前先读文件确认当前内容**（用户可能自己改过）。

- [ ] **Step 2: 同步脚本到 dev server 并验证开服不报错**

  把改好的脚本复制到 `Mekanism-Extras-neoforge\runs\server\kubejs\server_scripts\mekanism_extras.js`，
  然后 `tools\run-server-fast.ps1 zz_test_t1.js`（或任意一个已存在的测试脚本）启动服务端，
  确认日志里**没有** `EvaluatorException ... has no public instance field or method named "setCoolant"`。

- [ ] **Step 3: 打包并安装 jar**

  Run: `gradlew.bat build`（约 4.5 分钟，**这一步必须用 Gradle**，因为要 reobf）
  然后把 `build\libs\mekanism_extras-1.21.1-1.4.2.jar` 复制到
  `D:\working\mc\.minecraft\versions\1.21.1-NeoForge_21.1.268\mods\[通用机械：扩展] mekanism_extras-1.21.1-1.4.2.jar`
  并用 `Get-FileHash` 核对两边的 SHA256 一致。

- [ ] **Step 4: 写验收清单并提交**

  在 `docs/superpowers/plans/` 旁或 ledger 里记录用户实测清单：

  1. JEI 里搜 `kubejs:rich_naquadah_polonium_mixture` → 反应堆条目用**混合物**作冷却剂、产出 `kubejs:naquadah`
  2. JEI 里搜 `minecraft:water` → 反应堆条目用**水**作冷却剂、产出含钋蒸汽
  3. 流体的 JEI 说明里显示消耗倍率、产出倍率、产出
  4. 反应堆里灌混合物 → 产出罐收到超能硅岩
  5. 反应堆里灌水 → 产出罐收到含钋蒸汽
  6. 切冷却剂时产出罐里的旧产出能正常取出
  7. 多人服：另一台机器的 JEI 页面显示同样的冷却剂列表

  提交整合包侧的改动说明（整合包本身不在 git 里，只提交 ledger 与验收清单）。

  ```bash
  git add .superpowers/sdd/2026-12-31-naquadah-reactor-jei-and-cooling/progress.md
  git commit -m "Record the multi coolant migration checklist"
  ```

---

## 附：给执行者的注意事项

1. **不要用 `gradlew runServer` 跑测试** —— 那是 9.5 分钟。用 `tools\compile-fast.ps1` + `tools\run-server-fast.ps1`，40 秒一轮。
2. **KubeJS 测试脚本里不能用数组/List 索引** —— Rhino 的 `arr[i]` 对 Java 数组和 List 都返回第 0 个元素。用 `toString()` 一次性输出。
3. **Rhino 调 Java 方法有重载歧义的风险** —— 新 API 的两个 `registerCoolant` 重载参数个数不同（2 vs 4），不会歧义；但不要给同一方法加同参数个数的重载。
4. **`ExtraReactorSettings` 的字段是 `volatile` 静态** —— 注册表要用 copy-on-write 替换整个 map，不要原地 `put`。
5. **`isCoolantOutput` 要接受所有已注册冷却剂的产出** —— 玩家切换冷却剂后，产出罐里的旧产出不能卡死。
