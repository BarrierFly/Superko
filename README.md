# Superko (禁全同)

**English** | [中文](#中文)

~1000 words, 5~7 min to read.

A server-side Fabric mod that stops instantaneous block-update loops ("global sameness" loops) instead of letting them enter an infinite loop. Works on **1.16.5, 1.17.1, 1.18.2, 1.19.4, 1.20.1, 1.21.11 and 26.3**; no Fabric API or carpet dependency.

## What this mod does

Named after the *superko* (禁全同, "forbidden to repeat the whole board position") rule of Go. During an instantaneous update chain, whenever a block tries to change state, the mod computes the post-change configuration of **every block the chain has touched so far**. The change is rejected if and only if:

1. that configuration is **exactly identical** to an earlier moment of the same chain (same set of touched blocks and same states — never compared on the intersection), **and**
2. the very **same action** (same block, same update context — self / neighbor / shape-face — same flags, same resulting state) produced both configurations.

After a rejection, further identical attempts from that block in the same chain are rejected outright. Other blocks and other actions of the same block keep working. Everything is forgotten when the chain ends.

**One chain each:** per block-changing player packet (dig/place/use/interact, movement, container clicks/buttons, action states such as sleeping, jigsaw generation, chat commands, command-block mode switch) · per executed scheduled tick (`tickBlock`/`tickFluid`; 1.16.5–1.17.1 use `tickBlock`/`tickLiquid` with the tick-entry argument) · per executed block event · per block entity per tick · per entity per tick (passenger ticks nest inside their vehicle's chain) · per chunk tick (random ticks, precipitation, lightning) · per outermost command execution (console, RCON, chat commands, command blocks and `/function`; commands nested in an existing chain keep that chain). Function bodies started by the scheduler or the `#tick`/`#load` tags run outside a command and are not judged — see limitations.

**Not touched:** anything with a delay — scheduled tick queues, block event queues (pistons, observers), clocks spread over multiple ticks. Delayed loops are normal redstone behavior and stay exactly vanilla.

## How it works (internals)

- **Judgment** happens at the HEAD of `Level.setBlock(BlockPos, BlockState, int, int)` and cancels the call there — a rejected change is written to no chunk and therefore emits no updates at all.
- **Recording** happens at the `getBlockState(pos)` call vanilla performs right after the chunk write on the success path, using a plain composable `@Inject` — no redirects, no conflicts with other mods' `setBlock` hooks. Rejected calls never reach it. `LevelChunk.setBlockState` runs `onRemove`/`onPlace` *before* this point, and those can synchronously nest further `setBlock` calls (redstone wire, tripwire hooks, sponges, TNT, ...); the judge therefore hands the record hook a **per-call mark on a LIFO stack** (with position validation that discards stale marks), so every change — outer and nested — is recorded exactly once and the snapshot stays faithful to the world.
- **Update contexts** (self / neighbor / shape-face) are version-specific: on 1.19.4–26.3 they are tagged on the vanilla updater classes — both the manual stack (`CollectingNeighborUpdater`) and the instant/recursive one (`InstantNeighborUpdater`, unused by vanilla but swapped in wholesale by TIS-Addition's `instantBlockUpdaterReintroduced`). 1.21.11 and 26.3 pass an `Orientation` to the instant updater's neighbor callback; that signature is handled separately. 1.16.5–1.18.2 have no queued updater, so neighbor callbacks are tagged on `Level.neighborChanged` (plus the comparator output-signal path), and shape updates on `BlockStateBase.updateNeighbourShapes` / `updateIndirectNeighbourShapes` with the applied change tagged at `Block.updateOrDestroy`; the face is the `Direction` passed to `updateShape`, numerically identical to the queued shape direction on modern versions.
- **Snapshots** are compared via a Zobrist-style rolling hash first, and every recorded moment is indexed by its hash, so a candidate is matched in O(1) rather than by scanning the chain history. Within a hash bucket the **producing action is checked before the full configuration comparison**, so a configuration that keeps recurring under a never-matching action costs nothing extra. A moment's configuration is reconstructed on demand from per-position write histories, so recording a change costs a few words instead of a full configuration copy. Moments store the action that produced them, which is what makes "same configuration, same action" decidable.

## Known limitations

- **Strict rule.** Like in Go, a chain that *ever* revisits a configuration gets clipped, even if it would have diverged one beat later. In rare cases this can stop a contraption that vanilla would have let converge.
- **Performance caps.** 65536 touched blocks and 65536 recorded moments per chain, plus a budget for full configuration comparisons; beyond any of them the rest of the chain is passed through unjudged (with a console warning, and `/superko status` counts "chains given up"). Very large loop structures may still not be protected, and update-storm-scale chains are beyond this mod.
- A rejected `setBlock` returns `false`, exactly like a failed placement.
- Only block states are compared; entity changes are not part of the snapshot.
- `setBlock` calls with no update flags (e.g. structure placement, flags `2|16`) are recorded but never rejected — they cannot cascade.
- **Unjudged entry points.** Block changes during chunk generation / structure placement, and any mod-driven `setBlock` outside the hooked entries, run outside a chain and are never judged; their cascades fall back to vanilla behavior (silent 512-update skip on 1.19+, `StackOverflowError`/crash on 1.16.5–1.18.2). Console/RCON commands, chat commands, command-block commands and `/function` invocations *are* judged (command/packet chains; a function called by a command keeps that chain). Function bodies started by the scheduler or by the `#tick`/`#load` tags run outside any command chain and are not judged. Random ticks and precipitation are judged through the per-chunk chain. Command-block mode switching and the commands a command block runs are judged.
- **Mid-chain exceptions.** If Vanilla or another mod catches an exception inside a chain, the rest of that chain may run with stale update-context tags. That can delay a rejection by a few loop rounds — it does not disable the rule, and the per-chain caps bound the cost.

## Commands & config

`/superko` (permission level 2):

| Command | Effect |
| --- | --- |
| `/superko on` / `off` | enable / disable |
| `/superko status` | current state, plus counters: chains started / judged / recorded / rejected setBlocks, and the last ended chain's touched/snapshot counts (they grow while a chain records) |
| `/superko log <none\|console\|broadcast\|debug>` | rejected actions go to the server log (default `console`); `broadcast` also sends them to online operators; `debug` additionally traces every judged and recorded `setBlock` |
| `/superko exempt add\|remove <block>` / `list` | blocks whose changes are recorded but never rejected (exemption suppresses rejection only, so the snapshot stays global) |

Settings persist in `config/superko.json`. Default: **enabled**, console logging, no exempt blocks.

### Reading the log

A rejection looks like this:

```text
[Superko] Rejected setBlock at (-88, 56, 213) [minecraft:overworld] during player packet chain:
ctx=self, flags=11, newStateId=4272 — would recreate the configuration of moment #37 (same action);
superko (global sameness) detected.
```

At the `debug` level every judged change is traced (`setBlock (x,y,z) old->new ctx=... flags=... during ... chain: judge: pass / judge: reject (superko, moment #N) / judge: record-only (no update flags)`) together with the corresponding `record (x,y,z) -> stateId ...` line. Quick check that the mod sees your contraption at all: `/superko status` and watch `judged/recorded` grow while it runs.

## Compatibility

- Server-side only. Clients do not need it; single player (integrated server) works.
- **Carpet-TIS-Addition**: on 1.19.4–26.3, fully compatible with `instantBlockUpdaterReintroduced` — enabling it is *recommended* on versions where the rule exists, since superko judges at `Level.setBlock` (which both the vanilla manual stack and the instant updater use) and tags update contexts on both generations of updater. On 1.16.5–1.18.2 vanilla already recurses and that rule does not exist, so there is nothing to enable. `yeetUpdateSuppressionCrash` and similar update-suppression fixes are orthogonal and can be combined freely.
- **carpet**: coexists with carpet's own `Level.setBlock` mixins (e.g. `fillUpdates`) — superko only uses injectable hook points, never redirects.
- No dependency on Fabric API or carpet.

## Building

Requires Gradle 9+ and a JDK 17 or newer for Gradle (the wrapper is included; its distribution URL points at the Tencent mirror — switch `gradle/wrapper/gradle-wrapper.properties` back to `services.gradle.org` if you build elsewhere). The mod targets **Java 8** on 1.16.5, **Java 16** on 1.17.1, **Java 17** on 1.18.2/1.19.4/1.20.1, **Java 21** on 1.21.11 and **Java 25** on 26.3; the unit tests compile at 17 and run on the Gradle JVM (so build 26.3 and the tests with a JDK 25).

Stonecutter keeps the shared source in the active version's state, so select the node before building it:

```shell
gradlew "Set active project to 1.18.2"
gradlew :1.18.2:build      # jar: versions/1.18.2/build/libs/superko-mc1.18.2-<version>.jar
gradlew :1.18.2:test       # pure-JVM unit tests of the judgment core
```

Repeat with `1.16.5`, `1.17.1`, `1.19.4`, `1.20.1`, `1.21.11` or `26.3` for the other jars. To build every version (unit tests included) and collect all release jars in `dist/` (gitignored), run `gradlew dist`; the files are named `superko-mc<Minecraft version>-<mod version>.jar` (e.g. `dist/superko-mc1.19.4-0.5.0.jar`). 1.16.5–1.21.11 are remapped builds using Loom's official Mojang mappings; 26.3 is an unobfuscated distribution built by `unobfuscated.gradle.kts` with the no-remap Loom plugin and therefore has no refmap. In every remapped jar both `superko.mixins.json` and `superko.extra.mixins.json` reference the generated `superko-refmap.json`. Version management is set up with [Stonecutter](https://stonecutter.kikugie.dev/); the core is version-independent and only the mixins/hook points are version-specific (the 1.19.4+ updater mixins live in `src/main/java-modern`, the 1.16.5–1.18.2 context mixins in `src/main/java-legacy`).

## License

[WTFPL](LICENSE) — do what the fuck you want to.

---

# 中文

约 1400 字，阅读需 6~8 分钟。

一个服务端 Fabric Mod：不再让瞬时方块更新中的"全局同型"（全同）形成死循环，而是直接掐断。支持 **1.16.5、1.17.1、1.18.2、1.19.4、1.20.1、1.21.11、26.3**，不依赖 Fabric API 或 carpet。

## 工作原理

名字来自围棋的"禁全同"规则。在一个瞬时更新链内，每当某方块尝试改变状态，Mod 计算**改动后链内已触及的所有方块**的配置；当且仅当满足以下两条时拒绝执行：

1. 该配置与链中**先前某一时刻完全相同**（触及方块集合与各状态都一致——绝不在交集上比较），**且**
2. 两次得到相同配置的是**同一个动作**（同一个方块、同样的更新上下文——自身逻辑/邻居更新/形状更新（含面）——同样的 flags、同样的目标状态）。

拒绝之后，链内该方块的相同动作直接拒绝；其他方块、该方块的其他动作照常执行。链结束即丢弃全部记录。

**链的划分（每类各一条链）：** 每个会改方块的玩家包（挖掘/放置/使用/交互、移动、容器点击/按钮、睡觉等动作状态、拼图生成、聊天命令、命令方块模式切换）· 每条计划刻执行（1.18.2+ 为 `tickBlock`/`tickFluid`，1.16.5–1.17.1 为带 tick 条目的 `tickBlock`/`tickLiquid`）· 每条方块事件执行 · 每个方块实体每刻 tick · 每个实体每刻 tick（乘客实体嵌套在载具链内）· 每次区块刻（随机刻、降水积雪/结冰、闪电）· 每次最外层命令执行（控制台、RCON、聊天命令、命令方块与 `/function`；嵌套在已有链内的命令沿用该链）。由调度器或 `#tick`/`#load` 标签启动的函数体不在命令链内，不判定——见已知限制。

**不干预：** 一切跨刻的延迟行为——计划刻队列、方块事件队列（活塞、观察者）、跨多个游戏刻的红石钟。有延时的循环是正常现象，与原版完全一致。

## 内部实现

- **判定**挂在 `Level.setBlock(BlockPos, BlockState, int, int)` 的 HEAD 并在此取消——被拒绝的改动不会写入任何区块，因此其更新天然不会放出。
- **记录**挂在原版在区块写入成功之后的那次 `getBlockState(pos)` 调用上，用的是可叠加的普通 `@Inject`——不用 @Redirect，不会和其它 mod 的 setBlock 钩子冲突；被拒绝的调用根本走不到这里。注意 `LevelChunk.setBlockState` 在返回前会先执行 `onRemove`/`onPlace`，二者可能同步嵌套更多 `setBlock`（红石线、绊线钩、海绵、TNT……），因此判定侧用**按调用压栈的 LIFO 标记**（带位置校验、自动丢弃失效标记）把记录信息传给记录点——外层与嵌套的每一次改动都恰好落盘一次，快照始终忠实于世界。
- **更新上下文**（自身逻辑/邻居更新/形状更新含面）按版本打标：1.19.4–26.3 打在原版更新器类上——手工栈（`CollectingNeighborUpdater`）与即时递归更新器（`InstantNeighborUpdater`，原版并未使用，但 TIS-Addition 的 `instantBlockUpdaterReintroduced` 会整体替换为它）两代全覆盖；1.21.11 与 26.3 的即时更新器邻居回调改为传入 `Orientation`，该签名单独适配。1.16.5–1.18.2 没有排队更新器，邻居回调打在 `Level.neighborChanged`（以及比较器输出信号路径）上，形状更新打在 `BlockStateBase.updateNeighbourShapes` / `updateIndirectNeighbourShapes` 的遍历边界上，实际改动在 `Block.updateOrDestroy` 处带上面；这个面取自传给 `updateShape` 的 `Direction`，与现代版本排队形状更新的方向（及编号）一致。
- **快照比较**先用 Zobrist 风格滚动哈希排除，且每个时刻都按哈希建索引——候选构型 O(1) 命中，不再线性扫描链内历史；哈希桶内**先比对产生该时刻的动作，再做全量构型比对**，因此"构型反复重现但动作从不匹配"不再产生额外开销。命中后用**每方块写入历史**按需重建该时刻的构型，因此记录一次改动只需几个字，而不是整份构型拷贝。每个时刻都记录产生它的动作，"同构型 + 同动作"因此可判定。

## 已知限制

- **严格判定。** 与围棋规则一样：链内只要出现过全同即拒绝该次动作，即使之后本可发散。极端情况下可能干预原版本可正常收敛的装置。
- **性能上限。** 每条链最多记录 65536 个触及方块与 65536 个时刻，另有全量构型比对的预算；任一超限后本链放行不再判定（控制台警告一次，`/superko status` 里的 "chains given up" 计数可见）。超大死循环结构仍可能防不住，更新量极大时本 Mod 自身也可能先出问题。
- 被拒绝的 `setBlock` 返回 `false`，与放置失败的表现一致。
- 只比较方块状态；实体的创建/移除/更改不进快照。
- 不带更新 flag 的 `setBlock`（如结构放置，flags `2|16`）只记录、不拒绝——它们无法形成瞬时循环。
- **未判定的入口。** 区块生成 / 结构放置期间的改方块，以及任何在所挂钩入口之外由 mod 驱动的 `setBlock`，不在链内运行、不会被判定，其更新级联回落原版行为（1.19+ 为 512 深度静默跳略，1.16.5–1.18.2 为 `StackOverflowError`/崩服）。控制台 / RCON 命令、聊天命令、命令方块的命令与 `/function` 调用**会**判定（命令链 / 玩家包链；由命令调用的函数沿用该链）。由调度器或 `#tick`/`#load` 标签启动的函数体不在任何命令链内，不会判定。随机刻与降水通过区块刻链判定。命令方块的模式切换及其执行的命令同样会判定。
- **链内异常。** 若原版或其它 mod 捕获了链内异常，该链剩余部分可能在失真的更新上下文标签下继续判定——表现为拦截可能推迟数轮循环，规则不会因此失效，且单链性能上限会兜住开销。

## 命令与配置

`/superko`（权限等级 2）：

| 命令 | 作用 |
| --- | --- |
| `/superko on` / `off` | 开启 / 关闭 |
| `/superko status` | 当前状态与计数：链数 / 判定数 / 落盘数 / 拒绝数，以及上一条链的触及方块与快照数（链在记录时它们会增长） |
| `/superko log <none\|console\|broadcast\|debug>` | 拦截记录写入服务器日志（默认 `console` 仅控制台）；`broadcast` 同时发给在线 OP；`debug` 会把每个判定与落盘的 `setBlock` 逐条跟踪 |
| `/superko exempt add\|remove <方块>` / `list` | 改动会被记录、但永不拒绝的方块白名单（豁免只抑制拒绝，快照仍保持全局完整） |

配置保存在 `config/superko.json`。默认：**开启**、仅控制台日志、白名单为空。

### 怎么读日志

一次拦截长这样：

```text
[Superko] Rejected setBlock at (-88, 56, 213) [minecraft:overworld] during player packet chain:
ctx=self, flags=11, newStateId=4272 — would recreate the configuration of moment #37 (same action);
superko (global sameness) detected.
```

`debug` 级别下，每个判定的改动都会逐条跟踪（`setBlock (x,y,z) old->new ctx=... flags=... during ... chain: judge: pass / judge: reject (superko, moment #N) / judge: record-only (no update flags)`），并伴随对应的 `record (x,y,z) -> stateId ...` 行。想快速确认 mod 是否"看见"了你的装置：跑 `/superko status`，看 `judged/recorded` 是否随装置运行增长。

## 兼容性

- 仅服务端逻辑，客户端无需安装；单机（集成服务器）同样生效。
- **Carpet-TIS-Addition**：在 1.19.4–26.3 上与 `instantBlockUpdaterReintroduced` 完全兼容，有该 rule 的版本上**推荐配合开启**——本 Mod 在 `Level.setBlock`（两代更新器的共同汇点）判定，并为两代更新器都打更新上下文标记。1.16.5–1.18.2 原版本来就是递归更新，也没有该 rule，无需开启。`yeetUpdateSuppressionCrash` 等更新抑制修复与本 Mod 目标正交，可随意叠加。
- **carpet**：与 carpet 自身对 `Level.setBlock` 的 mixin（如 `fillUpdates`）共存——本 Mod 只用可叠加的注入点，从不用 @Redirect。
- 不依赖 Fabric API 与 carpet。

## 构建

需要 Gradle 9+ 与 JDK 17+ 来运行 Gradle（已带 wrapper；发行包地址用的是腾讯镜像——在其它网络环境构建时把 `gradle/wrapper/gradle-wrapper.properties` 换回 `services.gradle.org` 即可）。mod 在 1.16.5 上目标为 **Java 8**，1.17.1 为 **Java 16**，1.18.2/1.19.4/1.20.1 为 **Java 17**，1.21.11 为 **Java 21**，26.3 为 **Java 25**；单元测试按 17 编译，在 Gradle JVM 上运行（因此构建 26.3 与运行测试请使用 JDK 25）。

Stonecutter 会把共享源码保持为"当前激活版本"的状态，所以构建某个版本前先切换节点：

```shell
gradlew "Set active project to 1.18.2"
gradlew :1.18.2:build      # 产物：versions/1.18.2/build/libs/superko-mc1.18.2-<version>.jar
gradlew :1.18.2:test       # 判定核心的纯 JVM 单元测试
```

其余版本把 `1.18.2` 换成 `1.16.5`、`1.17.1`、`1.19.4`、`1.20.1`、`1.21.11` 或 `26.3` 即可。要一次构建全部版本（含单元测试）并把发布 jar 集中到 `dist/`（已加入 `.gitignore`），运行 `gradlew dist`；文件名为 `superko-mc<Minecraft 版本>-<mod 版本>.jar`（例如 `dist/superko-mc1.19.4-0.5.0.jar`）。1.16.5–1.21.11 使用 Loom 的官方 Mojang 映射重映射构建；26.3 是无混淆发行版，由 `unobfuscated.gradle.kts` 使用无重映射的 Loom 插件构建，因此不带 refmap。所有重映射版本的 jar 中 `superko.mixins.json` 与 `superko.extra.mixins.json` 都引用生成的 `superko-refmap.json`。多版本管理基于 [Stonecutter](https://stonecutter.kikugie.dev/)：core 与版本无关，只有 mixin 与注入点是版本相关的（1.19.4+ 的更新器 mixin 在 `src/main/java-modern`，1.16.5–1.18.2 的上下文 mixin 在 `src/main/java-legacy`）。

## 许可证

[WTFPL](LICENSE)——想怎么用就怎么用。
