# 硅岩反应堆 JEI 集成与空冷开关 Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use subagent-driven-development (recommended) or executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** 让硅岩反应堆在 JEI 里拥有专属配方页面（可查到燃料、冷却液与产出的合成方式与用途），并可通过配置项与脚本 API 禁用空冷。

**Architecture:** 模组侧新增一个 JEI/EMI recipe category（照抄 Mekanism 裂变反应堆的 `FakeRVRecipeType` 模式），其配方列表在运行时从 `ExtraReactorSettings` 生成，因此完全反映玩家的脚本配置。为此需要一个服务端→客户端的设置同步包（当前 `ExtraReactorSettings` 是纯服务端静态状态，客户端拿不到）。空冷开关是一个独立的新配置项 + 脚本 API，落到反应堆的 `transferHeat()` 空气分支上。整合包侧用两条真 Mekanism 配方（化学灌注器 + 回旋式气液转换机）产出冷却液混合物，让 JEI 自动索引它。

**Tech Stack:** Java 21、Minecraft 1.21.1、NeoForge 21.1.268、Mekanism 10.7.19（本体 + Generators）、JEI 19.76.1、Gradle 8.9、KubeJS 7.2

**Spec:** `docs/superpowers/specs/2026-12-31-naquadah-reactor-jei-and-cooling-design.md`

## Global Constraints

以下约束对本计划的所有任务生效，不要在任务里重复交代：

- **JDK 必须覆盖**：系统 `JAVA_HOME` 是 JDK 25，Gradle 8.9 不支持。每次跑 Gradle 都要先设置
  `$env:JAVA_HOME='D:\working\mc\dragonwell-21.0.5.0.5+9-GA'` 和 `$env:PATH="$env:JAVA_HOME\bin;$env:PATH"`。
- **Gradle 构建约 4.5 分钟**，必须 `run_in_background`，不要在前台等待。
- **写 `~/.gradle` 需要提权**：调用 Gradle 的 pwsh 步骤要带 `sandbox_permissions: "danger-full-access"` 和一句 justification。
- **dev server 不会自己退出**：Minecraft 服务端起来后会一直等输入，Gradle 因此永远不返回。必须用「后台 Job + 轮询日志标记 + 主动 kill java 进程」的模式。
- **测试脚本命名**：临时测试脚本统一放 `runs/server/kubejs/server_scripts/zz_test_<任务号>.js`，全局变量名必须带任务号前缀（KubeJS 的 server script 共用全局作用域，重名会报 `redeclaration of var`）。
- **测试完成标记**：脚本最后一行打印 `[TASK_DONE]`，轮询日志时匹配这个标记。
- **包名规范**：脚本 API 与客户端代码在 `com.jerry.mekextras.*`，游戏内容在 `com.jerry.genextras.*`。沿用现有结构，不要新建顶层包。
- **注释语言**：跟随所在文件的既有风格 —— `ExtraReactorSettings` 用中文 javadoc，`NaquadahReactorMultiblockData` 与 recipe viewer 类用英文。
- **提交信息用英文**，陈述式，不带前缀（参考现有提交：`Add a way to fully disable a fuel and stop wasting zero energy fuel`）。
- **提交前检查**：`local_libs/`、`runs/`、`build/` 不能进暂存区（用 `git diff --cached --name-only` 确认）。
- **客户端 GUI 无法自动验证**：JEI 页面渲染、反应堆 GUI 外观必须由用户进游戏实测。本计划里所有涉及客户端 GUI 的步骤都标注为「用户实测」。

### dev server 测试骨架（每个需要跑服务端的任务复用）

把测试脚本写到 `runs/server/kubejs/server_scripts/zz_test_<任务号>.js`（UTF-8 无 BOM），然后：

```powershell
$rs='C:\Users\31815\Desktop\MEK\Mekanism-Extras-neoforge\runs\server'
$log='C:\Users\31815\Desktop\MEK\_work\server_task<N>.log'
Remove-Item $log -Force -ErrorAction SilentlyContinue
$job = Start-Job -ScriptBlock {
  Set-Location 'C:\Users\31815\Desktop\MEK\Mekanism-Extras-neoforge'
  $env:JAVA_HOME='D:\working\mc\dragonwell-21.0.5.0.5+9-GA'
  $env:PATH="$env:JAVA_HOME\bin;$env:PATH"
  & .\gradlew.bat runServer --console=plain --no-daemon 2>&1 | Out-File 'C:\Users\31815\Desktop\MEK\_work\server_task<N>.log' -Encoding UTF8
}
$deadline=(Get-Date).AddMinutes(14); $ok=$false
while((Get-Date) -lt $deadline){
  Start-Sleep -Seconds 15
  if(Test-Path $log){
    $c2 = Get-Content $log -Raw -ErrorAction SilentlyContinue
    if($c2 -and $c2 -match '\[TASK_DONE\]'){ $ok=$true; break }
    if($c2 -and $c2 -match 'Failed to start the minecraft server'){ Write-Output '  启动失败'; break }
  }
}
Write-Output ("  捕获标记: " + $ok)
Get-Process java,javaw -ErrorAction SilentlyContinue | ForEach-Object { Stop-Process -Id $_.Id -Force -ErrorAction SilentlyContinue }
Start-Sleep -Seconds 3
Get-Job -Id $job.Id | Stop-Job -ErrorAction SilentlyContinue; Remove-Job -Id $job.Id -Force -ErrorAction SilentlyContinue
$lines = Get-Content $log -Encoding UTF8
$lines | Where-Object { $_ -match '\[T\d+\]|\[TASK_DONE\]' } | ForEach-Object { Write-Output ("  " + ($_ -replace '.*?(\[(?:T\d+|TASK_DONE)\].*)','$1').Trim()) }
```

## Review Focus

以下五种情况在 spec 里被提及或隐含，但很容易在实现时被漏掉。每条都对应一个任务的测试步骤：

1. **冷却液流体不存在时 `setCoolant` 静默失败** —— 这是整合包当前的实际故障（`setCoolant('kubejs:rich_naquadah_polonium_mixture')` 返回 false，冷却液其实还是水）。Task 6 的测试必须断言 `getCoolant()` 真的等于期望 id，而不只是「脚本没报错」。
2. **客户端拿不到脚本配置** —— JEI 页面在客户端渲染，脚本在服务端跑。Task 3 的载荷字段必须覆盖 Task 4 读取的每一个值，否则页面显示默认值。
3. **同时装 JEI 和 EMI 时 JEI 侧整体不加载** —— `MekanismJEI.shouldLoad()` 为 false 时 Mekanism 自己跳过 JEI 集成。Task 4 与 Task 5 都必须在各自入口判断这个标志，否则两套类别重复或全丢。
4. **已禁用的燃料仍出现在 JEI 页面上** —— `disableFuel` 的燃料不该出现在配方列表里。Task 4 的测试要覆盖「禁用后配方数减少」。
5. **空冷关闭后反应堆不接水时积热** —— 这是「加工设备」定位的预期行为，不是 bug，但必须让用户知道外壳温度只会靠相邻方块传导。Task 2 把它列为用户实测项。

---

### Task 1: 设置 API —— 空冷开关、失败告警、describe 补全

**Files:**
- Modify: `src/main/java/com/jerry/genextras/common/config/ExtraGeneratorsConfig.java`
- Modify: `src/main/java/com/jerry/genextras/common/config/GenExtraConfigTranslations.java`
- Modify: `src/main/java/com/jerry/genextras/common/config/GeneratorsExtraConfig.java`
- Modify: `src/main/java/com/jerry/mekextras/MekanismExtras.java`
- Modify: `src/main/java/com/jerry/mekextras/api/ExtraReactorSettings.java`

**Interfaces:**
- Consumes: 现有 `ExtraReactorSettings` 的静态字段模式（`private static volatile ...` + 静态 getter/setter）
- Produces:
  - `ExtraGeneratorsConfig.reactorAllowAirCooling` —— `CachedBooleanValue`，配置键 `allowAirCooling`，默认 `true`
  - `ExtraReactorSettings.setAirCoolingEnabled(boolean enabled) -> boolean`
  - `ExtraReactorSettings.getAirCoolingEnabled() -> boolean`
  - `ExtraReactorSettings.applyAirCoolingConfig(boolean allowAirCooling) -> void`（脚本已显式设置过则不覆盖）
  - `ExtraReactorSettings.Settings` record（Task 3 用）：字段 `double energyMultiplier, boolean airCoolingEnabled, String coolantFluid, String coolantOutput, Map<String,Double> fuelEnergy, Map<String,Double> registeredFuels, Set<String> disabledFuels`

- [ ] **Step 1: 写失败测试脚本**

  写 `runs/server/kubejs/server_scripts/zz_test_t1.js`，内容用 `ServerEvents.tick` 断言（**KubeJS server script 在 tag 绑定之前执行，标签相关查询要放到 `ServerEvents.tick` 里**）：

  ```js
  const R = Java.loadClass('com.jerry.mekextras.api.ExtraReactorSettings')
  const T1 = { done: false }
  ServerEvents.tick(e => {
      if (T1.done) return
      T1.done = true
      console.info('[T1] 默认 getAirCoolingEnabled = ' + R.getAirCoolingEnabled())
      console.info('[T2] setAirCoolingEnabled(false) 返回 = ' + R.setAirCoolingEnabled(false))
      console.info('[T3] 之后 getAirCoolingEnabled = ' + R.getAirCoolingEnabled())
      console.info('[T4] applyAirCoolingConfig(true) 之后（脚本已设置过，不应被覆盖）= ' + (R.applyAirCoolingConfig(true), R.getAirCoolingEnabled()))
      console.info('[T5] setCoolant 不存在的流体 返回 = ' + R.setCoolant('nonexistent:nope'))
      const d = R.describe()
      let hasAir = false
      for (let i = 0; i < d.size(); i++) { if (String(d.get(i)).indexOf('airCooling') >= 0) hasAir = true }
      console.info('[T6] describe 含 airCooling = ' + hasAir)
      console.info('[TASK_DONE]')
  })
  ```

  > Rhino 把 Java 的 `List` 包装成 `NativeJavaObject`，**没有** `some` / `forEach` 这类 ES 数组方法，只能用 `size()` + `get(i)` 遍历。同理 `Map` 用 `size()` / `get(key)`。

- [ ] **Step 2: 跑测试，确认失败**

  用上面的 dev server 骨架（`<N>` = `t1`）跑一次。预期：脚本在 `R.getAirCoolingEnabled` 处报 `TypeError: Cannot find function getAirCoolingEnabled`，**没有** `[TASK_DONE]` 输出。

- [ ] **Step 3: 加配置项**

  在 `GenExtraConfigTranslations` 里新增枚举项（照 `SERVER_REACTOR_REQUIRE_BURNING_FOR_STEAM` 的四参构造：key、title、tooltip、button）：

  ```java
  SERVER_REACTOR_ALLOW_AIR_COOLING("server.reactor.allow_air_cooling", "Allow Air Cooling",
          "When enabled, the naquadah reactor dissipates heat to the environment and passively generates power. Disable to make it a purely water cooled machine.");
  ```

  在 `ExtraGeneratorsConfig` 里新增字段与定义（放在 `reactorRequireBurningForSteam` 之后、`builder.pop()` 之前）：

  ```java
  public final CachedBooleanValue reactorAllowAirCooling;
  ...
  reactorAllowAirCooling = CachedBooleanValue.wrap(this, GenExtraConfigTranslations.SERVER_REACTOR_ALLOW_AIR_COOLING.applyToBuilder(builder)
          .define("allowAirCooling", true));
  ```

- [ ] **Step 4: 加 API 与配置应用**

  在 `ExtraReactorSettings` 里加静态字段与三个方法（字段名 `airCoolingEnabled` / `airCoolingOverridden`，初值 `true` / `false`）：

  ```java
  public static boolean setAirCoolingEnabled(boolean enabled)
  public static boolean getAirCoolingEnabled()
  public static void applyAirCoolingConfig(boolean allowAirCooling)
  ```

  `setAirCoolingEnabled` 必须把 `airCoolingOverridden` 置 `true`；`applyAirCoolingConfig` 只在 `airCoolingOverridden == false` 时写入。

  同时把空冷开关加进 `describe()` 的输出条目里（键名用 `airCooling`）。

  **注意**：`ExtraReactorSettings` 在 `com.jerry.mekextras.api` 包，不得直接依赖 `com.jerry.genextras.common.config` —— 配置的应用由调用方（下一步）传入 boolean。

- [ ] **Step 5: 挂上配置加载钩子**

  `GeneratorsExtraConfig.onConfigLoad` 里应用配置默认值：

  ```java
  ExtraReactorSettings.applyAirCoolingConfig(extraGenerators.reactorAllowAirCooling.get());
  ```

  `GeneratorsExtraConfig` 只在装了 Mekanism Generators 时才注册配置（`ExtraHooks.hookConstructor`），所以这一步必须放在 `mekanismGenerators.isLoaded()` 的判断之内，否则没装 Generators 时会读到一个未注册的 spec。

  同时在 `MekanismExtras` 构造器里补挂监听（当前只挂了 `ExtraConfig::onConfigLoad`，`GeneratorsExtraConfig::onConfigLoad` 从未被挂载）：

  ```java
  modEventBus.addListener(GeneratorsExtraConfig::onConfigLoad);
  ```

  这一行无条件挂载即可 —— `ExtraConfigHelper.onConfigLoad` 内部会按 config id 过滤。

- [ ] **Step 6: 加失败告警**

  在 `ExtraReactorSettings` 里，给 `setCoolant`、`setCoolantOutput`、`registerFuel`、`setFuelEnergy`、`disableFuel` 的失败分支加一条警告日志。日志用 `MekanismExtras.LOGGER`（`com.jerry.mekextras.MekanismExtras.LOGGER`），级别 WARN，内容要包含失败的 id 与原因。

  注意 `disableFuel` 当前对任何非 null 参数都返回 true，只有 null 才失败 —— 保持这个语义，不要改成「燃料不存在就失败」。

- [ ] **Step 7: 编译**

  ```powershell
  Set-Location 'C:\Users\31815\Desktop\MEK\Mekanism-Extras-neoforge'
  $env:JAVA_HOME='D:\working\mc\dragonwell-21.0.5.0.5+9-GA'; $env:PATH="$env:JAVA_HOME\bin;$env:PATH"
  & .\gradlew.bat build --console=plain --no-daemon
  ```
  预期 `BUILD SUCCESSFUL`。

- [ ] **Step 8: 跑测试，确认通过**

  重跑 dev server 骨架。预期输出：

  ```
  [T1] 默认 getAirCoolingEnabled = true
  [T2] setAirCoolingEnabled(false) 返回 = true
  [T3] 之后 getAirCoolingEnabled = false
  [T4] applyAirCoolingConfig(true) 之后（脚本已设置过，不应被覆盖）= false
  [T5] setCoolant 不存在的流体 返回 = false
  [T6] describe 含 airCooling = true
  [TASK_DONE]
  ```

  并在日志里确认有一条 WARN 提到 `nonexistent:nope`。

- [ ] **Step 9: 确认配置文件已生成**

  检查 `runs/server/config/Mekanism-Extras/generators.toml` 的 `naquadah_reactor` 段里出现 `allowAirCooling = true`。

- [ ] **Step 10: 清理并提交**

  删除 `runs/server/kubejs/server_scripts/zz_test_t1.js`。提交：

  ```bash
  git add src/main/java/com/jerry/mekextras/api/ExtraReactorSettings.java \
          src/main/java/com/jerry/genextras/common/config/ExtraGeneratorsConfig.java \
          src/main/java/com/jerry/genextras/common/config/GenExtraConfigTranslations.java \
          src/main/java/com/jerry/genextras/common/config/GeneratorsExtraConfig.java \
          src/main/java/com/jerry/mekextras/MekanismExtras.java
  git commit -m "Add a switch for disabling the naquadah reactor's air cooling"
  ```

---

### Task 2: 空冷开关在模拟与 GUI 生效

**Files:**
- Modify: `src/main/java/com/jerry/genextras/common/content/naquadah/NaquadahReactorMultiblockData.java`（`transferHeat()` 的空气分支，约 L377-382）
- Modify: `src/main/java/com/jerry/genextras/client/gui/GuiNaquadahReactorStats.java`
- Modify: `src/main/java/com/jerry/genextras/client/gui/GuiNaquadahReactorLogicAdapter.java`

**Interfaces:**
- Consumes: Task 1 的 `ExtraReactorSettings.getAirCoolingEnabled() -> boolean`
- Produces: 无新接口

- [ ] **Step 1: 给空气分支加条件**

  在 `NaquadahReactorMultiblockData.transferHeat()` 里，把被动发电那段包进 `if (ExtraReactorSettings.getAirCoolingEnabled())`：

  ```java
  if (ExtraReactorSettings.getAirCoolingEnabled()) {
      double caseAirHeat = GeneratorsExtraConfig.extraGenerators.reactorCasingThermalConductivity.get() * (lastCaseTemperature - biomeAmbientTemp);
      if (Math.abs(caseAirHeat) > HeatAPI.EPSILON) {
          heatCapacitor.handleHeat(-caseAirHeat);
          energyContainer.insert(MathUtils.clampToLong(caseAirHeat * GeneratorsExtraConfig.extraGenerators.reactorThermocoupleEfficiency.get()), Action.EXECUTE, AutomationType.INTERNAL);
      }
  }
  ```

  整段（散热 + 发电）一起关掉 —— 只关发电会让外壳继续向环境散热，热量还是会跑掉，达不到「纯水冷加工设备」的效果。

  `NaquadahReactorMultiblockData` 已经 import 了 `com.jerry.mekextras.api` 下的东西，补上 `ExtraReactorSettings` 的 import。

- [ ] **Step 2: 隐藏 GUI 的气冷段**

  `GuiNaquadahReactorStats.drawForegroundText` 里，气冷段是 y 26–76（标题 `REACTOR_PASSIVE` + 5 行数值），水冷段是 y 92–152。

  改成：空冷关闭时**只画水冷段**，并把水冷段整体上移到 y 26 开始（不要留一段空白）。

  用 `ExtraReactorSettings.getAirCoolingEnabled()` 判断。`GuiNaquadahReactorStats` 在 `com.jerry.genextras.client.gui` 包，import `com.jerry.mekextras.api.ExtraReactorSettings`。

- [ ] **Step 3: 隐藏逻辑适配器的切换按钮**

  `GuiNaquadahReactorLogicAdapter` 里有一个 ToggleButton 用于切换「主动冷却」假设（`TileEntityNaquadahReactorLogicAdapter.activeCooled`）。空冷关闭时这个切换没有意义（只剩水冷一种假设）。

  改动两处：

  1. `GuiNaquadahReactorLogicAdapter.addGuiElements()` —— 构造 ToggleButton 时，空冷关闭就不把它加进 GUI（现有的按钮创建代码包一层 `if (ExtraReactorSettings.getAirCoolingEnabled())`）。
  2. `TileEntityNaquadahReactorLogicAdapter` —— 它调 `getIgnitionTemperature(activeCooled)` / `getMaxPlasmaTemperature(activeCooled)`（`checkMode()`，约 L87-88）。把这两个调用点的 `activeCooled` 参数改成 `activeCooled || !ExtraReactorSettings.getAirCoolingEnabled()`，即空冷关闭时恒按水冷假设计算。

  这两处改完后，空冷关闭时 GUI 上看不到切换按钮，且阈值恒为水冷值。

- [ ] **Step 4: 编译**

  同 Task 1 Step 7 的命令。预期 `BUILD SUCCESSFUL`。

- [ ] **Step 5: 静态自查（客户端 GUI 无法自动验证）**

  逐条对照检查并在提交信息里说明：

  - `transferHeat()` 里空气分支被条件包住，且 `heatCapacitor.handleHeat(-caseAirHeat)` 也在条件内
  - `GuiNaquadahReactorStats` 空冷关闭时不画 `REACTOR_PASSIVE` 标题，也不画它下面 5 行（`REACTOR_MIN_INJECTION` / `REACTOR_IGNITION` / `REACTOR_MAX_PLASMA` / `REACTOR_MAX_CASING` / `REACTOR_PASSIVE_RATE` 的 false 版本）
  - `GuiNaquadahReactorLogicAdapter` 空冷关闭时不显示切换按钮

- [ ] **Step 6: 提交**

  ```bash
  git add src/main/java/com/jerry/genextras/common/content/naquadah/NaquadahReactorMultiblockData.java \
          src/main/java/com/jerry/genextras/client/gui/GuiNaquadahReactorStats.java \
          src/main/java/com/jerry/genextras/client/gui/GuiNaquadahReactorLogicAdapter.java
  git commit -m "Let the naquadah reactor run without air cooling"
  ```

---

### Task 3: 服务端 → 客户端的设置同步

**Files:**
- Create: `src/main/java/com/jerry/mekextras/common/network/to_client/ExtraPacketSyncReactorSettings.java`
- Modify: `src/main/java/com/jerry/mekextras/common/network/ExtraPacketHandler.java`
- Modify: `src/main/java/com/jerry/mekextras/api/ExtraReactorSettings.java`
- Modify: `src/main/java/com/jerry/mekextras/MekanismExtras.java`

**Interfaces:**
- Consumes: Task 1 的 `ExtraReactorSettings` 静态状态
- Produces:
  - `ExtraReactorSettings.Settings` record —— Task 3 内部使用，字段：`double energyMultiplier`、`boolean airCoolingEnabled`、`String coolantFluid`、`String coolantOutput`、`Map<String, Double> fuelEnergy`、`Map<String, Double> registeredFuels`、`Set<String> disabledFuels`
  - `ExtraReactorSettings.currentSettings() -> Settings` —— 打包当前状态
  - `ExtraReactorSettings.applyFromServer(Settings settings) -> void` —— 覆盖客户端状态
  - `ExtraPacketSyncReactorSettings.TYPE`、`ExtraPacketSyncReactorSettings.STREAM_CODEC`
  - `ExtraPacketSyncReactorSettings.sendTo(ServerPlayer player)` —— 发给单个玩家
  - `ExtraPacketSyncReactorSettings.sendToAll(ServerLevel level)` —— 发给所有在线玩家

- [ ] **Step 1: 写失败测试脚本**

  写 `runs/server/kubejs/server_scripts/zz_test_t3.js`，验证 `applyFromServer` 的合并语义（这条不需要真的发包，就能覆盖最容易写错的「客户端写入」逻辑）：

  ```js
  const R = Java.loadClass('com.jerry.mekextras.api.ExtraReactorSettings')
  const T3 = { done: false }
  ServerEvents.tick(e => {
      if (T3.done) return
      T3.done = true
      const s = R.currentSettings()
      console.info('[T1] currentSettings 冷却液 = ' + s.coolantFluid())
      console.info('[T2] currentSettings 产出 = ' + s.coolantOutput())
      console.info('[T3] currentSettings 倍率 = ' + s.energyMultiplier())
      console.info('[T4] currentSettings 空冷 = ' + s.airCoolingEnabled())
      console.info('[T5] currentSettings 燃料数 = ' + s.registeredFuels().size())
      console.info('[T6] currentSettings 禁用燃料数 = ' + s.disabledFuels().size())
      console.info('[TASK_DONE]')
  })
  ```

- [ ] **Step 2: 跑测试，确认失败**

  预期：报 `TypeError: Cannot find function currentSettings`，没有 `[TASK_DONE]`。

- [ ] **Step 3: 实现 Settings record 与读写方法**

  在 `ExtraReactorSettings` 里加：

  ```java
  public record Settings(double energyMultiplier, boolean airCoolingEnabled, String coolantFluid,
                         String coolantOutput, Map<String, Double> fuelEnergy,
                         Map<String, Double> registeredFuels, Set<String> disabledFuels) {}
  ```

  - `currentSettings()` 返回当前静态状态的不可变快照（`Map.copyOf` / `Set.copyOf`）
  - `applyFromServer(Settings)` 把每个字段写回静态字段，并把 `airCoolingOverridden` 置 `true`（这样客户端后续不会被配置默认值覆盖）

  **注意**：`applyFromServer` 会整体替换 `fuelEnergy` / `registeredFuels` / `disabledFuels` 三个集合，而不是往里 merge —— 客户端要反映服务端的真实状态。

- [ ] **Step 4: 实现同步包**

  新建 `ExtraPacketSyncReactorSettings`，照 `ExtraPacketTransmitterSync` 的写法（同一个包下的既有 to_client 包）：

  - 实现 `CustomPacketPayload`
  - `public static final CustomPacketPayload.Type<ExtraPacketSyncReactorSettings> TYPE`
  - `public static final StreamCodec<RegistryFriendlyByteBuf, ExtraPacketSyncReactorSettings> STREAM_CODEC`
  - 载荷是 Task 3 的 `Settings` record 的七个字段
  - `handle()` 里在**客户端**调用 `ExtraReactorSettings.applyFromServer(...)`

  `StreamCodec` 里 `Map<String, Double>` 用 `ByteBufCodecs.map(...)`，`Set<String>` 用 `ByteBufCodecs.collection(...)` 或 `ByteBufCodecs.stringUtf8()` 的列表形式（自己选一个能编过的写法）。

- [ ] **Step 5: 注册包**

  在 `ExtraPacketHandler.registerServerToClient(PacketRegistrar registrar)` 里加一行：

  ```java
  registrar.play(ExtraPacketSyncReactorSettings.TYPE, ExtraPacketSyncReactorSettings.STREAM_CODEC);
  ```

- [ ] **Step 6: 加发送时机**

  在 `MekanismExtras` 里加两个监听：

  - `PlayerEvent.PlayerLoggedInEvent` → `ExtraPacketSyncReactorSettings.sendTo(event.getEntity())`
  - `ServerTickEvent.Post` → 每 20 tick 比一次 `ExtraReactorSettings.currentSettings()` 与上次发送的快照；不同就 `sendToAll(serverLevel)` 并更新快照

  用一个静态字段保存「上次发送的快照」。首次比较时快照为 null，应当直接发一次。

  两个事件都注册在 `NeoForge.EVENT_BUS`（`MekanismExtras` 构造器里已有 `NeoForge.EVENT_BUS.addListener(this::registerCommands)`，照这个模式加）。

- [ ] **Step 7: 编译**

  同 Task 1 Step 7。预期 `BUILD SUCCESSFUL`。

- [ ] **Step 8: 跑测试，确认通过**

  重跑 dev server 骨架（`<N>` = `t3`）。预期：

  ```
  [T1] currentSettings 冷却液 = minecraft:water
  [T2] currentSettings 产出 = mekanism_extras:polonium_containing_steam
  [T3] currentSettings 倍率 = 1.0
  [T4] currentSettings 空冷 = true
  [T5] currentSettings 燃料数 = 0
  [T6] currentSettings 禁用燃料数 = 0
  [TASK_DONE]
  ```

  （这些是**默认值**，因为 dev server 的 `runs/server/kubejs` 里没有整合包脚本。Task 6 之后会变成脚本配置后的值。）

- [ ] **Step 9: 提交**

  ```bash
  git add src/main/java/com/jerry/mekextras/common/network/to_client/ExtraPacketSyncReactorSettings.java \
          src/main/java/com/jerry/mekextras/common/network/ExtraPacketHandler.java \
          src/main/java/com/jerry/mekextras/api/ExtraReactorSettings.java \
          src/main/java/com/jerry/mekextras/MekanismExtras.java
  git commit -m "Sync the scriptable reactor settings to the client"
  ```

---

### Task 4: JEI 配方类别

**Files:**
- Create: `src/main/java/com/jerry/mekextras/common/recipe_viewer/recipe/NaquadahReactorRecipeViewerRecipe.java`
- Create: `src/main/java/com/jerry/mekextras/client/recipe_viewer/ExtrasRVRecipeType.java`
- Create: `src/main/java/com/jerry/mekextras/client/recipe_viewer/jei/NaquadahReactorRecipeCategory.java`
- Modify: `src/main/java/com/jerry/mekextras/client/recipe_viewer/jei/ExtrasJEI.java`

**Interfaces:**
- Consumes: Task 3 的 `ExtraReactorSettings.currentSettings()`；既有 `ExtraReactorSettings.fuels()` / `isFuelDisabled(String)` / `isBuiltInFuel(ChemicalStack)`
- Produces:
  - `NaquadahReactorRecipeViewerRecipe` record —— 字段 `ResourceLocation id`、`FluidStackIngredient coolant`、`ChemicalStackIngredient fuel`、`ChemicalStack output`；静态方法 `getNaquadahReactorRecipes() -> List<NaquadahReactorRecipeViewerRecipe>`
  - `ExtrasRVRecipeType.NAQUADAH_REACTOR` —— `FakeRVRecipeType<NaquadahReactorRecipeViewerRecipe>`
  - `NaquadahReactorRecipeCategory extends BaseRecipeCategory<NaquadahReactorRecipeViewerRecipe>`

- [ ] **Step 1: 写失败测试脚本**

  写 `runs/server/kubejs/server_scripts/zz_test_t4.js`。**这一步是 Task 4 唯一能自动验证的部分**：配方生成逻辑必须放在**不依赖任何客户端类**的包里（`common`），否则服务端加载不了。

  ```js
  const R = Java.loadClass('com.jerry.mekextras.api.ExtraReactorSettings')
  const RR = Java.loadClass('com.jerry.mekextras.common.recipe_viewer.recipe.NaquadahReactorRecipeViewerRecipe')
  const T4 = { done: false }
  ServerEvents.tick(e => {
      if (T4.done) return
      T4.done = true
      const list = RR.getNaquadahReactorRecipes()
      console.info('[T1] 配方数 = ' + list.size())
      if (list.size() > 0) {
          const r = list.get(0)
          console.info('[T2] id = ' + r.id())
          console.info('[T3] 冷却液 = ' + String(r.coolant()))
          console.info('[T4] 燃料 = ' + String(r.fuel()))
          console.info('[T5] 产出 = ' + String(r.output()))
      }
      console.info('[T6] 禁用内置燃料后配方数 = ' + (R.disableFuel('mekanism_extras:naquadah_uranium_fuel'), RR.getNaquadahReactorRecipes().size()))
      console.info('[TASK_DONE]')
  })
  ```

- [ ] **Step 2: 跑测试，确认失败**

  预期：报 `TypeError: Cannot find function getNaquadahReactorRecipes`（类本身不存在时是 `Java.loadClass` 报错），没有 `[TASK_DONE]`。

- [ ] **Step 3: 实现配方 record 与生成方法**

  新建 `common/recipe_viewer/recipe/NaquadahReactorRecipeViewerRecipe.java`：

  ```java
  public record NaquadahReactorRecipeViewerRecipe(
          ResourceLocation id,
          FluidStackIngredient coolant,
          ChemicalStackIngredient fuel,
          ChemicalStack output) {}
  ```

  **不要** implements `INamedRVRecipe` —— 那个接口在 `mekanism.client.recipe_viewer.emi` 包（客户端），实现了就没法在服务端加载测试。代价是 EMI 侧要用 `Map` 重载而不是 `List` 重载（Task 5 处理）。

  静态方法：

  ```java
  public static List<NaquadahReactorRecipeViewerRecipe> getNaquadahReactorRecipes()
  ```

  逻辑：

  1. 从 `ExtraReactorSettings.currentSettings()` 取 `coolantFluid` 与 `coolantOutput`，解析成 `FluidStack` 与 `ChemicalStack`。解析不出来（id 为空或注册表里没有）就返回空列表。
  2. 燃料集合 = 内置燃料 `mekanism_extras:naquadah_uranium_fuel`（若 `!ExtraReactorSettings.isFuelDisabled(...)`）+ `ExtraReactorSettings.fuels()` 的每个 key（跳过已禁用的）。
  3. 每种燃料生成一条配方，id 用 `RecipeViewerUtils.synthetic(fuelChemicalId, "naquadah", "mekanism_extras")`。
  4. 冷却液与燃料的 ingredient 用 `IngredientCreatorAccess.fluid()` / `IngredientCreatorAccess.chemicalStack()` 创建。

  注意：`IngredientCreatorAccess` 在服务端也可用（Mekanism 的配方加载依赖它）。如果服务端调用失败，把生成逻辑挪到客户端包并放弃 Task 4 的服务端测试（但要在提交信息里说明）。

- [ ] **Step 4: 实现 recipe type 常量**

  新建 `client/recipe_viewer/ExtrasRVRecipeType.java`：

  ```java
  public static final FakeRVRecipeType<NaquadahReactorRecipeViewerRecipe> NAQUADAH_REACTOR =
          new FakeRVRecipeType<>(
                  ResourceLocation.fromNamespaceAndPath("mekanism_extras", "naquadah_reactor"),
                  GenExtraBlocks.NAQUADAH_REACTOR_CONTROLLER,
                  GenExtraLang.NAQUADAH_REACTOR,
                  NaquadahReactorRecipeViewerRecipe.class,
                  -6, -13, 182, 60,
                  false,
                  GenExtraBlocks.NAQUADAH_REACTOR_CONTROLLER,
                  GenExtraBlocks.NAQUADAH_REACTOR_CASING,
                  GenExtraBlocks.NAQUADAH_REACTOR_PORT,
                  GenExtraBlocks.NAQUADAH_REACTOR_LOGIC_ADAPTER);
  ```

  三个要点：

  - 必须用带 `boolean iconIsWorkstation` 参数的构造器重载（`FakeRVRecipeType.java:32-36`），传 `false`。默认重载会把图标物品自动并进 workstation 列表，控制器方块会被注册两次。
  - 图标用 `GenExtraBlocks.NAQUADAH_REACTOR_CONTROLLER`（控制器方块物品），不需要新贴图。
  - 名称用已有的 `GenExtraLang.NAQUADAH_REACTOR`（key 是 `reactor.naquadah_reactor`），不需要新增 lang 条目。

- [ ] **Step 5: 实现 JEI 类别**

  新建 `client/recipe_viewer/jei/NaquadahReactorRecipeCategory.java`，继承 `mekanism.client.recipe_viewer.jei.BaseRecipeCategory<NaquadahReactorRecipeViewerRecipe>`。

  参照 `mekanism.generators.client.recipe_viewer.jei.FissionReactorRecipeCategory`（在 `Mekanism` 仓库 `src/generators/java/mekanism/generators/client/recipe_viewer/jei/` 下）：

  - 构造器里加三个仪表：冷却液用 `GuiFluidGauge.getDummy(GaugeType.STANDARD, ...)`，燃料与产出用 `GuiChemicalGauge.getDummy(...)`
  - 加一个 `GuiInnerScreen` 显示状态文字（状态 / 消耗速度 / 发电量 / 温度），内容取自 `ExtraReactorSettings.currentSettings()`
  - `setRecipe` 里用基类的 `initFluid(builder, RecipeIngredientRole.INPUT, coolantGauge, recipe.coolant().getRepresentations())`、`initChemical(builder, INPUT, fuelGauge, recipe.fuel().getRepresentations())`、`initChemical(builder, OUTPUT, outputGauge, List.of(recipe.output()))`
  - 实现 `getRegistryName(recipe)` → `recipe.id()`
  - 实现 `getCodec(helper, recipeManager)` → 返回一个能编解码该 record 的 `Codec`（`FluidStackIngredient.CODEC` / `ChemicalStackIngredient.CODEC` / `ChemicalStack.CODEC` 组合）

- [ ] **Step 6: 注册到 JEI 插件**

  在 `ExtrasJEI` 里：

  - 新增 `registerCategories(IRecipeCategoryRegistration registry)`：先判 `MekanismJEI.shouldLoad()`，再 `registry.addRecipeCategories(new NaquadahReactorRecipeCategory(registry.getJeiHelpers().getGuiHelper(), ExtrasRVRecipeType.NAQUADAH_REACTOR))`
  - 在 `registerRecipes` 里加：`RecipeRegistryHelper.register(registry, ExtrasRVRecipeType.NAQUADAH_REACTOR, NaquadahReactorRecipeViewerRecipe.getNaquadahReactorRecipes())`
  - 在 `registerRecipeCatalysts` 里加：`mekanism.client.recipe_viewer.jei.CatalystRegistryHelper.register(registry, ExtrasRVRecipeType.NAQUADAH_REACTOR)`

  **必须用 Mekanism 原生的 `CatalystRegistryHelper`**，不能用模组自己的 `ExtraCatalystRegistryHelper` —— 后者把 `registry.addRecipeCatalyst(item, recipeType)` 注释掉了，只注册工厂层级，反应堆方块注册不上。

  三处都要判 `MekanismJEI.shouldLoad()`（同时装 JEI 和 EMI 时 Mekanism 会整个跳过 JEI 侧）。

- [ ] **Step 7: 编译**

  同 Task 1 Step 7。预期 `BUILD SUCCESSFUL`。

- [ ] **Step 8: 跑测试，确认通过**

  重跑 dev server 骨架（`<N>` = `t4`）。预期：

  ```
  [T1] 配方数 = 1
  [T2] id = mekanism_extras:/naquadah/mekanism_extras_naquadah_uranium_fuel
  [T3] 冷却液 = ...
  [T4] 燃料 = ...
  [T5] 产出 = ...
  [T6] 禁用内置燃料后配方数 = 0
  [TASK_DONE]
  ```

  `[T6]` 是关键：禁用内置燃料后配方数必须减少，说明已禁用的燃料不会被展示。

- [ ] **Step 9: 提交**

  ```bash
  git add src/main/java/com/jerry/mekextras/common/recipe_viewer/recipe/NaquadahReactorRecipeViewerRecipe.java \
          src/main/java/com/jerry/mekextras/client/recipe_viewer/ExtrasRVRecipeType.java \
          src/main/java/com/jerry/mekextras/client/recipe_viewer/jei/NaquadahReactorRecipeCategory.java \
          src/main/java/com/jerry/mekextras/client/recipe_viewer/jei/ExtrasJEI.java
  git commit -m "Add a recipe viewer page for the naquadah reactor"
  ```

---

### Task 5: EMI 配方

**Files:**
- Create: `src/main/java/com/jerry/mekextras/client/recipe_viewer/emi/recipe/NaquadahReactorEmiRecipe.java`
- Modify: `src/main/java/com/jerry/mekextras/client/recipe_viewer/emi/ExtrasEmi.java`

**Interfaces:**
- Consumes: Task 4 的 `NaquadahReactorRecipeViewerRecipe` 与 `ExtrasRVRecipeType.NAQUADAH_REACTOR`
- Produces: 无新接口

- [ ] **Step 1: 实现 EMI 配方**

  新建 `client/recipe_viewer/emi/recipe/NaquadahReactorEmiRecipe.java`，继承 `mekanism.client.recipe_viewer.emi.MekanismEmiRecipe<NaquadahReactorRecipeViewerRecipe>`。

  参照 `mekanism.generators.client.recipe_viewer.emi.recipe.FissionReactorEmiRecipe`（在 `Mekanism` 仓库 `src/generators/java/mekanism/generators/client/recipe_viewer/emi/recipe/` 下）：

  - 构造器：`super(category, id, recipe)`，然后 `addInputDefinition(recipe.coolant())`、`addInputDefinition(recipe.fuel())`、`addChemicalOutputDefinition(List.of(recipe.output()))`
  - 实现 `addWidgets(EmiRecipeCategory category, EmiEmiRecipeFiller filler)`

- [ ] **Step 2: 注册到 EMI 插件**

  在 `ExtrasEmi.register(EmiRegistry registry)` 里加：

  ```java
  MekanismEmi.addCategoryAndRecipes(registry, ExtrasRVRecipeType.NAQUADAH_REACTOR,
          NaquadahReactorEmiRecipe::new,
          NaquadahReactorRecipeViewerRecipe.getNaquadahReactorRecipes().stream()
                  .collect(Collectors.toMap(r -> r.id(), r -> r)));
  ```

  **必须用 `Map` 重载**：`List` 重载的签名要求 `RECIPE extends INamedRVRecipe`，而 Task 4 刻意没有实现该接口（为了能在服务端测试）。

- [ ] **Step 3: 编译**

  同 Task 1 Step 7。预期 `BUILD SUCCESSFUL`。

- [ ] **Step 4: 确认 EMI 是可选依赖**

  `build.gradle` 里 EMI 已经是 `compileOnly "dev.emi:emi-neoforge:${emi_version}:api"` —— 保持不变。EMI 的 `@EmiEntrypoint` 类在没装 EMI 时不会被加载，不要为此加 mods.toml 依赖。

- [ ] **Step 5: 提交**

  ```bash
  git add src/main/java/com/jerry/mekextras/client/recipe_viewer/emi/recipe/NaquadahReactorEmiRecipe.java \
          src/main/java/com/jerry/mekextras/client/recipe_viewer/emi/ExtrasEmi.java
  git commit -m "Show the naquadah reactor in EMI as well"
  ```

---

### Task 6: 整合包侧 —— 冷却液流体形态、真配方、脚本与语言文件

**Files:**
- Modify: `D:\working\mc\.minecraft\versions\1.21.1-NeoForge_21.1.268\kubejs\startup_scripts\mekanism.js`
- Modify: `D:\working\mc\.minecraft\versions\1.21.1-NeoForge_21.1.268\kubejs\server_scripts\mekanism_extras.js`
- Create: `D:\working\mc\.minecraft\versions\1.21.1-NeoForge_21.1.268\kubejs\data\mekextras\recipe\chemical_infusing\polonium_mixture.json`
- Create: `D:\working\mc\.minecraft\versions\1.21.1-NeoForge_21.1.268\kubejs\data\mekextras\recipe\rotary\polonium_mixture_fluid.json`
- Modify: `D:\working\mc\.minecraft\versions\1.21.1-NeoForge_21.1.268\kubejs\assets\kubejs\lang\zh_cn.json`
- Modify: `D:\working\mc\.minecraft\versions\1.21.1-NeoForge_21.1.268\resourcepacks\mekextras_zh\assets\kubejs\lang\zh_cn.json`

**Interfaces:**
- Consumes: Task 1 的 `ExtraReactorSettings.setAirCoolingEnabled(boolean)`；Task 6 自己的两条真配方
- Produces: 无新接口（整合包侧不产生代码接口）

- [ ] **Step 1: 给混合物补流体形态**

  在 `kubejs/startup_scripts/mekanism.js` 的 `StartupEvents.registry('minecraft:fluid', ...)` 里加（与已有的 `rich_naquadah_uranium_fuel` 同构）：

  ```js
  event.create('kubejs:rich_naquadah_polonium_mixture')
      .tint(0xB7D9FF)
      .stillTexture('mekanism:liquid/liquid')
      .flowingTexture('mekanism:liquid/liquid_flow')
      .type(type => {
          type.descriptionId('block.kubejs.rich_naquadah_polonium_mixture')
      })
  ```

  `descriptionId` 挂在流体类型（`type`）上，不是流体本身 —— 直接在 builder 上调用会报 `Cannot find function descriptionId`。

- [ ] **Step 2: 写两条真配方**

  `kubejs/data/mekextras/recipe/chemical_infusing/polonium_mixture.json`：

  ```json
  {
    "type": "mekanism:chemical_infusing",
    "left_input": { "amount": 1, "chemical": "mekanism_extras:rich_naquadah_fuel" },
    "right_input": { "amount": 1, "chemical": "mekanism_extras:polonium-208" },
    "output": { "amount": 1, "id": "kubejs:rich_naquadah_polonium_mixture" }
  }
  ```

  `kubejs/data/mekextras/recipe/rotary/polonium_mixture_fluid.json`：

  ```json
  {
    "type": "mekanism:rotary",
    "chemical_input": { "amount": 1, "chemical": "kubejs:rich_naquadah_polonium_mixture" },
    "fluid_output": { "amount": 1, "id": "kubejs:rich_naquadah_polonium_mixture" }
  }
  ```

  两个 id 已经核对过源码：富硅岩燃料是 `mekanism_extras:rich_naquadah_fuel`，钋-208 是 `mekanism_extras:polonium-208`（**带连字符**）。

  rotary 的两字段写法合法：`BasicRotaryRecipe` 有单向构造器 `(ChemicalStackIngredient, FluidStack)`，`RotaryRecipeSerializer` 用 `NeoForgeExtraCodecs.withAlternative` 支持。

- [ ] **Step 3: 补脚本调用**

  在 `kubejs/server_scripts/mekanism_extras.js` 里追加：

  ```js
  // 关闭空冷：反应堆不再向环境散热、不再被动发电，变成纯水冷的加工设备
  Reactor.setAirCoolingEnabled(false)
  ```

  现有的 `Reactor.setCoolant('kubejs:rich_naquadah_polonium_mixture')` 保持不变 —— Step 1 补了流体形态后它才真正生效。

- [ ] **Step 4: 补语言文件**

  两份 lang 文件都要加这三条（`kubejs/assets` 那份已有部分条目，`resourcepacks` 那份是旧版要整个同步）：

  ```json
  "chemical.kubejs.rich_naquadah_polonium_mixture": "富集硅岩-钋混合物",
  "block.kubejs.rich_naquadah_polonium_mixture": "液态富集硅岩-钋混合物",
  "item.kubejs.rich_naquadah_polonium_mixture_bucket": "液态富集硅岩-钋混合物桶"
  ```

  两份文件内容必须完全一致（把 `kubejs/assets/kubejs/lang/zh_cn.json` 的当前完整内容复制到 `resourcepacks/mekextras_zh/assets/kubejs/lang/zh_cn.json`）。

  文件必须是 **UTF-8 无 BOM**（用 `[System.IO.File]::WriteAllText(path, content, (New-Object System.Text.UTF8Encoding($false)))` 写，别用 `Set-Content`）。

- [ ] **Step 5: 同步脚本到 dev server 并跑验证**

  把实例的 `kubejs/startup_scripts/mekanism.js`、`kubejs/server_scripts/mekanism_extras.js`、以及整个 `kubejs/data` 拷到 `runs/server/kubejs/` 下（注意：`kubejs/data` 要拷 `kubejs/data/*`，用 `Copy-Item -Recurse` 拷 `kubejs/data` 会多套一层 `data/data/`）。

  再写 `runs/server/kubejs/server_scripts/zz_test_t6.js`：

  ```js
  const R = Java.loadClass('com.jerry.mekextras.api.ExtraReactorSettings')
  const T6 = { done: false }
  ServerEvents.tick(e => {
      if (T6.done) return
      T6.done = true
      console.info('[T1] getCoolant = ' + R.getCoolant())
      console.info('[T2] getCoolantOutput = ' + R.getCoolantOutput())
      console.info('[T3] getAirCoolingEnabled = ' + R.getAirCoolingEnabled())
      console.info('[T4] fuels 数量 = ' + R.fuels().size() + '  值 = ' + R.fuels().get('kubejs:rich_naquadah_uranium_fuel'))
      console.info('[TASK_DONE]')
  })
  ```

  用 dev server 骨架（`<N>` = `t6`）跑。**预期**：

  ```
  [T1] getCoolant = kubejs:rich_naquadah_polonium_mixture
  [T2] getCoolantOutput = kubejs:naquadah
  [T3] getAirCoolingEnabled = false
  [T4] fuels 数量 = 1  值 = 2.0
  [TASK_DONE]
  ```

  `[T1]` 是关键：修复前这里是 `minecraft:water`（`setCoolant` 静默失败），修复后必须等于混合物 id。

- [ ] **Step 6: 确认两条真配方加载成功**

  在 dev server 日志里搜配方加载错误。配方加载失败会有类似 `Parsing error loading recipe` 的 ERROR。**必须零条**。

  另外确认 `[mekanism:chemical] Found 37 tags, added 1 objects, removed 3 objects` 这类 tag 事件仍然正常。

- [ ] **Step 7: 清理并提交**

  删除 `runs/server/kubejs/server_scripts/zz_test_t6.js` 与 `runs/server/kubejs/` 下从实例拷来的脚本副本（`runs/` 不进 git，但保持干净避免下次跑测试时残留旧脚本）。

  整合包侧不在 git 仓库内，无需提交。模组侧本任务没有改动，只需确认 `git status` 干净。

- [ ] **Step 8: 装新 jar 到实例**

  ```powershell
  $jar='C:\Users\31815\Desktop\MEK\Mekanism-Extras-neoforge\build\libs\mekanism_extras-1.21.1-1.4.2.jar'
  $inst='D:\working\mc\.minecraft\versions\1.21.1-NeoForge_21.1.268\mods\[通用机械：扩展] mekanism_extras-1.21.1-1.4.2.jar'
  Copy-Item -LiteralPath $jar -Destination $inst -Force
  (Get-FileHash -LiteralPath $inst -Algorithm SHA256).Hash
  ```

  SHA256 必须与构建产物一致。

---

## 最终验收（用户进游戏实测）

以下全部需要用户在客户端实测，无法自动验证。逐条给用户一份清单：

1. JEI 搜索 `kubejs:rich_naquadah_polonium_mixture`：
   - 「化学灌注器」tab 显示 富硅岩燃料 + 钋-208 → 混合物
   - 「冷凝」tab 显示 混合物化学品 → 混合物流体
   - 「硅岩反应堆」tab 显示它作为冷却液被消耗
2. JEI 搜索 `kubejs:naquadah` → 「硅岩反应堆」tab 显示它是冷却液产出
3. JEI 搜索反应堆控制器方块 → 有专属页面，显示燃料 / 冷却液 / 产出
4. 反应堆 GUI 的统计页 → 只剩水冷段，没有气冷段
5. 反应堆不接水 → 不发电，外壳温度只靠相邻方块传导
6. 用化学灌注机真的做出混合物，再带回旋式气液转换机做出流体 → 冷却液罐接受该流体
