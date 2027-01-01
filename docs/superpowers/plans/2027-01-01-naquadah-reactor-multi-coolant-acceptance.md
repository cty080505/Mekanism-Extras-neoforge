# 硅岩反应堆多冷却剂 —— 用户验收清单

jar：`mekanism_extras-1.21.1-1.4.2.jar`
SHA256：`3AE69443192F8B9AC6E96F0A4719736CB3BCAF153E120A5A92599F520B562DF0`
脚本：`kubejs/server_scripts/mekanism_extras.js`

## 脚本改动

```js
Reactor.registerCoolant('kubejs:rich_naquadah_polonium_mixture', 'kubejs:naquadah')
Reactor.registerCoolant('minecraft:water', 'mekanism_extras:polonium_containing_steam')
```

**旧 API `setCoolant` / `setCoolantOutput` 已删除**，还在用它们会导致 server script 加载失败。

想调速率就传后两个参数：

```js
// 消耗减半、产出翻倍
Reactor.registerCoolant('minecraft:water', 'mekanism_extras:polonium_containing_steam', 0.5, 2.0)
```

- **消耗倍率同时影响传热** —— 调小它，冷却剂带走的热量也变少，反应堆更容易过热
- **产出倍率只影响产出量**，不影响消耗和传热
- 两参数版本覆盖已有冷却剂时**保留原倍率**；四参数版本全量覆盖

## 验收项

### JEI

1. 搜 `kubejs:rich_naquadah_polonium_mixture` → 反应堆条目用**混合物**作冷却剂，产出 `kubejs:naquadah`（超能硅岩）
2. 搜 `minecraft:water` → 反应堆条目用**水**作冷却剂，产出含钋蒸汽
3. 点开冷却剂流体的说明 → 显示「消耗倍率」「产出倍率」「产出」四行
4. 反应堆控制器方块 → 专属页面，状态面板显示**空冷 / 可用燃料 / 冷却剂种类数**三行
   - 冷却液和产出由**罐子**显示（每行配方不同），不在面板上

### 反应堆行为

5. 灌混合物 → 产出罐收到超能硅岩
6. 灌水 → 产出罐收到含钋蒸汽
7. 切换冷却剂时，产出罐里的旧产出能正常取出（不会卡死）
8. 罐里放没注册过的流体（如岩浆）→ 反应堆不消耗它，也不向环境散热（空冷已关，所以会逐渐过热）

### 多人服

9. 另一台机器连进来，JEI 页面应显示**同样的两条冷却剂**（验证同步包）

### 回归

10. 空冷仍然关闭（反应堆 GUI 统计页只剩水冷段，不接水不发电）
11. 燃料设置正常（内置硅铀燃料被禁用，自定义燃料 2 倍发电）

## 已知限制

- **关闭空冷 ≠ 完全绝热**：外壳不再向环境散热、也停止被动发电，但端口与外壳之间的通用热传导（Mekanism 的 `IHeatHandler` 默认路径）仍然存在
- **JEI 页面是进世界时的快照**：改脚本后需要**重进世界**才能看到新页面。JEI 没有公开的重新注册配方 API
- **温度/注入率预测不带消耗倍率**：反应堆 GUI 和逻辑适配器显示的「最高温度」「最小注入率」按倍率 1.0 计算。消耗倍率 ≠ 1 时这些数字与实际会有偏差（倍率影响的是实际传热，预测公式没跟着改）
- **静态注册表不会自动 reset**：`/reload` 后脚本里删掉的冷却剂仍会留在注册表里，直到重启游戏或换一个世界。注册表里也没有「删除某条冷却剂」的 API
