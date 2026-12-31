# 快速测试工具

这套脚本把「改代码 → 编译 → 跑 dev server 测试」从 **约 9.5 分钟**压到 **约 40 秒**。

## 为什么原来的测试这么慢

实测（这台机器，2027-01-01）：

| 步骤 | 耗时 |
|---|---|
| `gradlew --version`（只启动 daemon） | 1 秒 |
| `gradlew help`（配置项目，不执行任务） | **132 秒** |
| `gradlew help --offline` | **2 秒** |
| Minecraft 服务端启动到就绪 | **15 秒** |
| `gradlew runServer` 整体 | **约 555 秒** |

**131 秒全在 Gradle 的配置阶段**，而且几乎全是网络访问和 jar 的字节码 instrumentation
（`--info` 日志里能看到 `Transforming httpclient-4.5.13.jar with InstrumentationAnalysisTransform`）。
`--offline` 时这些全部命中缓存，所以只剩 2 秒。

你平时开游戏快，是因为正式实例直接跑 jar，**完全不经过 Gradle**。

试过的标准手段与结论：

| 手段 | 结果 |
|---|---|
| `org.gradle.configuration-cache=true` | **不可用**。NeoGradle 的 run task 序列化失败：<br>`Could not load the value of field 'provider' of 'ProviderBackedFileCollection' ... 'classpath' of 'DefaultJavaExecSpec'` |
| `--offline` | **不可用**。NeoGradle 的 `cacheVersionExecutableClient1.21.1` 需要网络来取 Minecraft jar |
| `org.gradle.daemon=true` | 官方推荐。空任务从 398 秒降到 140 秒，但 `compileJava` 实测无明显差异 |
| `org.gradle.caching=true` / `parallel=true` | 官方推荐，无副作用，实测无明显差异 |
| 把 `curse.maven` 依赖换成本地文件 | **实测无收益**（262 秒 vs 263 秒）。已回滚 |

**结论：这个项目上 Gradle 的固定开销消不掉，只能绕开。**

## 用法

首次准备（需要跑一次 Gradle，约 2 分钟）：

```powershell
tools\bootstrap.ps1
```

它做两件事：

1. 问 Gradle 要 `runServer` 任务实际使用的 java 命令行，写进 `tools/runserver.json`
2. 编译一个 `lombok.Generated` 的替身 jar

> `tools/runserver.json` 含本机绝对路径，不入 git。lombok 是 `compileOnly` 依赖而且 jar 不在
> 本地 Gradle 缓存里，所以直接调 javac 时要用替身 —— 这个注解是 source retention，
> 运行时不需要真的 lombok。

日常循环：

```powershell
tools\compile-fast.ps1                    # 编译，约 12 秒
tools\run-server-fast.ps1 zz_test_t11.js # 跑测试，约 27 秒
```

`run-server-fast.ps1` 会在 `runs/server/kubejs/server_scripts/` 里找脚本，
等它打印 `[TASK_DONE]`，然后把日志里的 `[T...]` 行打出来。

## 注意事项

- **Windows PowerShell 5.1 在没有 BOM 的 .ps1 上按 ANSI 读**，中文注释会让解析器报错。
  改完任何 `.ps1` 都要跑 `tools\fix-ps1.ps1 -Path <文件>` 加 BOM 并检查语法。
- 服务端的 `runs/server/server.properties` 里要有 `enableConsole=false`，
  否则服务端读到 stdin 的 EOF 会自己停服。
- `compile-fast.ps1` 用的是 **runtime classpath**，所以 `compileOnly` 的依赖要单独补：
  lombok（用替身）和 emi api（从本地 maven 仓库找）。
- 这些脚本只做**编译和跑测试**。**打包 jar 仍然要用 Gradle**，
  因为 reobf 只有 Gradle 会做。
