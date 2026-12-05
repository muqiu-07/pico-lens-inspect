# TRAE 施工总纲 — AI 镜头验收台（PICO 空间应用创作赛道）

> 版本：2026-11-24 · 目标：把技术深度、视觉质感、实用效果同时拉到当前条件下的上限
> 项目根：`c:/Users/hopeautumn/Documents/Trae-CN/default/pico-lens-inspect`
> 提交死线：**2026-12-19 09:00**（今天距死线 25 天）
> 本文档是所有历史评测的收敛版。旧文档 `EVAL-spatialsdk.md`（视觉评测）、`HANDOFF.md`（工程现状）继续有效，冲突时**以本文档为准**。

---

## 0. 这份文档怎么用（Trae 先读这段）

### 0.1 执行纪律

1. **按 P0 → P6 顺序执行，不要跳批。** 每批是独立可交付单元，做完必须过验收再进下一批。
2. **每批一个 git commit**，commit message 用 `P{n}: <一句话>`。中途不许 `git add .` 混提。
3. **每批结束必须贴三样证据**：编译退出码、截图路径、验收清单逐条勾选结果。没有截图的"完成"不算完成。
4. **不许改的数据结构与交互闭环**见 §6.1。违反即回滚。
5. 遇到本文档没写的判断，先按 §4 的设计标准推，再记到 `HANDOFF.md` 的决策记录里。

### 0.2 第一条命令（现在就跑，确认环境活着）

```powershell
cd "c:\Users\hopeautumn\Documents\Trae-CN\default\pico-lens-inspect"
$env:JAVA_HOME="D:\JDK"
.\gradlew.bat :app:assembleDebug --offline -q; echo "EXIT=$LASTEXITCODE"
& "C:\Users\hopeautumn\.cache\android-sdk\platform-tools\adb.exe" devices
& "C:\Users\hopeautumn\AppData\Roaming\npm\pico-cli.cmd" capture camera reset
```

三条都要成功。若 `adb devices` 显示 `offline`，先 `adb -s emulator-5554 wait-for-device`，再确认 `getprop sys.boot_completed` 为 `1`。

### 0.3 三条不可协商的事实（先接受，再动手）

| 事实 | 影响 |
|---|---|
| 无 PICO 真机，只能模拟器验证 | 触觉、真实 passthrough、手柄抓取体感**无法验收**。这三项只做"代码路径正确 + 可降级"，不做效果承诺 |
| 参考片 `spatialsdk.mp4` 是官方演示，高级感一半来自内容量（缩略图网格/讲座视频） | 换配色只能救"廉价"，救不了"空"。**"丰富"必须靠真实数据单元撑，不靠装饰线** |
| 视觉改造 1.5 天只值约 3 分，而 git+README 值 4 分、持久化+导出值 4 分、路演值 3 分 | P0/P1 优先级高于 P4。视觉做到 A+B 就停手 |

### 0.4 需求点总表（唯一需求清单）

> 本轮范围 = R01–R35。**未列入本表的需求不进入本轮**。标注"可选"的条目（R10/R11/R20/R21/R25）必须过 Gate 才开工，未过即砍，不得留半成品代码。

| ID | 需求点 | 批次 | 范围边界（只做这些） | 预期输出（验收证据） |
|---|---|---|---|---|
| R01 | 建 git 仓库 / `.gitignore` / Apache-2.0 / 首提交 | P0 | 只建仓库、挪脚本；不改业务代码 | `git log` ≥1 条、`git status` 干净 |
| R02 | `toDesign` 提为纯函数，修正双 pivot + `÷zoom` | P0 | 只改坐标数学；不动绘制与刮擦闭环 | 往返误差 <0.5px 单测；锁定后同区续刮仍计数 |
| R03 | 单测：变换 / 分区 / 触觉 / 覆盖率 / flagged | P0 | 只测纯函数，不测 UI | `testDebugUnitTest` 全绿 |
| R04 | 记录 schema v2（时间戳/分区明细/结论/verdict） | P1 | 只扩字段；不改 `LensModel` 几何 | 数据类 + `verdict` 纯函数 + 单测 |
| R05 | `history.json` 落盘、损坏降级、50 条上限 | P1 | 零新依赖，仅 `org.json` + `filesDir` | `force-stop` 重启后历史仍在 |
| R06 | 取消同机型覆盖，按机型分组 + 变化标记 | P1 | 只改历史区展示，不改生成入口 | 同机型两条显示 `较上次 +N%` |
| R07 | 右栏结论卡 + 最多 5 行分区明细 | P1 | 只加展示，不改 `READ_THRESHOLD` | 截图可见结论句 + 5 行明细 |
| R08 | 导出 txt + json（FileProvider，含降级路径） | P1 | 不改报告内容本身 | 分享面板或 Toast 路径 + 文件真实存在 |
| R09 | 四机型四种结论形态 + 新增 PASS 绿 | P1 | 唯一数据改动：50mm OIS 62→68 | 四机型四种 `verdict` 截图 |
| R10 | 磨损外推（5k / 20k 快门） | P1.7 可选 | 纯函数 + 三档文案，不画图表 | 报告底部三档数字 + 单测 |
| R11 | 拆修时间轴叙事 | P1.8 可选 | 复用 `repaired`；零资产、零 3D | 右栏维修史条 + 报告追加句 |
| R12 | 单一节拍时钟（绝对时间，非 delay 累加） | P2 | 只做时钟，不改音频 DSP | 触觉 20 次间隔 σ<5ms（logcat） |
| R13 | 节奏柱绑脉冲：高度=磨损、颜色=三态 | P2 | 只改柱，不动布局坐标 | 录屏：5 柱同拍不同高 |
| R14 | 剖面孔洞 per-pulse 波纹 | P2 | 必须画在 `clipPath` 外；静止不画 | 录屏可见扩散环 |
| R15 | 音频三段包络 + ringing 尾音 | P2 | 只改包络常数，不动音色表 | 松手尾音 ≥200ms |
| R16 | 五分区双共振峰音色（手写 biquad） | P2 | 零依赖、零资产 | 五段录音盲听可区分（记录自评结果） |
| R17 | ×4 映射文档化 + 报告内对照表 | P2 | **不改代码常数** | README 与报告底部对照表 |
| R18 | 面板位姿状态化 + 拖拽条 + 双击复位 + 钳制 | P3 | 不改面板内部布局 | 拖动/复位/边界三张截图 |
| R19 | `stage_dock` 第四面板（进度+圆点+CTA） | P3 | 新增面板，不改三窗内容 | `shots/p3-dock.png` 四层纵深可见 |
| R20 | 手柄射线抓取 | P3.4 可选 | 模拟器不可模拟则跳过 | 抓取-移动-松手录屏 |
| R21 | 表面命中：射线 → 面板局部坐标 | P3.5 可选 | **只换输入源**；渲染与刮擦核心不变 | 命中镜筒起刮、命中空白不刮 |
| R22 | 设计令牌 + 12 处白字 + 8 处底 + `SidePanel` | P4.A | 不动镜筒冷色、不删镀膜反光 | `shots/p4-a.png`，面板亮度 >90% |
| R23 | 中窗方形 + `CONTENT_ZOOM` + 巨号数字 + 五分区带 | P4.B | 两处 `scale` 同乘；不改几何字段 | `shots/p4-b.png`，信息单元 ≥8 |
| R24 | 复查证据视觉（特写圆 / 引出线 / ×3） | P4.C | 全 Canvas，禁止图片资源 | 复查行左侧特写可见 |
| R25 | AO 落影 + 侧栏透明度 | P4.D 可选 | 不支持透明度则跳过，不硬改 | 截图对比 |
| R26 | `strokes` 上限/合并 + `traces` 上限 | P5 | 不改 `mark/addScrape` 语义 | 长刮 10s 不掉帧 |
| R27 | 静态层缓存，draw op ≤60/帧 | P5 | 只优化绘制路径 | FrameStats 计数 |
| R28 | 帧时间埋点 p50/p95 | P5 | 仅 debug 生效 | 日志 p95 降 ≥25% |
| R29 | 3 分钟脚本 + 6 段分镜录屏 | P6 | 画面内不得出现 IDE/文件管理器 | `docs/pitch.md` + mp4 ≤3:00 |
| R30 | README / LICENSE / architecture / 封面 | P6 | 已知限制必须诚实列出 | GitHub 链接 + 提交物清单全勾 |
| R31 | 冒烟脚本移 `tools/` 并写进 README | P0 + P6 | 只移动，不删除 | README 有"自动化压测"小节 |
| R32 | 品牌层：几何符号 + 产品名 + 版本号 | P4.E | 纯代码绘制，不用图片 | 任意截图角落可识别产品符号 |
| R33 | 动效：`zoom` 换 spring + 三窗入场 stagger | P4.F | 只改曲线与入场，不改布局 | 录屏可见弹性与错峰入场 |
| R34 | 强调色收敛到 ≤5 处 | P4.F | 只删/降级强调色，不新增 | 全屏清点 ≤5 |
| R35 | 三种空态文案（无历史 / 无已读 / 无复查） | P4.B | 只改文案与空态块 | 三种空态截图各一张 |

### 0.5 文档冲突裁决（三份文档不一致时照此执行）

| 冲突点 | 分歧 | 裁决 |
|---|---|---|
| 中窗尺寸 | `EVAL` v10 用 1560，v11 与本文用 1650 | **1650×1650**；1560 作废 |
| 侧栏 z | `EVAL` 建议 -1.40，本文 -1.30 | **-1.30**（已验证完整入画；-1.40 未验证且会让侧栏显小） |
| dock z / 高度 | `EVAL` -1.02 / 180，本文 -1.06 / 240 | **-1.06 / 240**（180 放不下 44dp CTA + 内边距） |
| 强调色上限 | 早期评估 ≤3 处，本文 ≤5 处 | **≤5 处**（3 处无法同时覆盖选中/已读/复查） |
| 24mm 处理 | 评估建议把 OIS 调到 68；本文不改 24mm | **不改 24mm**，补 PASS 绿；改 **50mm OIS 62→68** |
| 音频基频 | 评估建议改成同频；本文保留 ×4 | **保留 ×4** + 文档化对照表 |
| `toDesign` 影响 | 评估称落点外偏 26%；本文称 ≤1 格 | **≤1 格**（锁定 pivot 本就是分区中心）；属卫生项 |
| 行号 | 三份文档行号互不一致，且已漂移 | **只作索引**，一律 `grep` 定位（见 §2.1） |
| 投影色 | 6 位 / 8 位混用 | 统一 `0x24000000 / 0x1C000000 / 0x30000000` |
| 三窗 yaw | 当前 22°，本文 25° | **25°**，P4 生效 |

---

## 1. 任务目标

### 1.1 产品一句话

**一支二手镜头，手指刮过镜身，表面让开、剖面发光、指尖和耳朵同时读到这段磨损——最后给出一张能带走的验收报告。**

三个不可替代的动词：**刮开（reveal）· 读到（read）· 判定（verdict）**。

### 1.2 评分目标

| 评分项 | 分值 | 现状 | 目标 | 主责批次 |
|---|---|---|---|---|
| 创新 | 25 | 17 | **22** | P2 三感同拍 + P3 空间交互 |
| 界面视觉 | 15 | 10 | **13.5** | P4 材质与密度 |
| 交互体验 | 15 | 9 | **12.5** | P3 面板可操作 + P4 dock |
| 功能设计 | 25 | 16 | **22** | P1 证据链 |
| 完成度 | 10 | 5 | **9.5** | P0 仓库 + P5 性能 + P6 提交物 |
| 路演 | 10 | 5 | **8** | P6 脚本与录屏 |
| **合计** | 100 | **62** | **87.5** | — |

> 87.5 是当前约束下的现实上限。剩下的 12.5 分要靠真 3D 主体（方案 B）+ 真机验证，25 天内不动。
> **可选条目（R10/R11/R20/R21/R25）不计入本表的达标条件**：它们只在主干完成、缓冲充足时才做；被砍不影响 87.5 的判定口径，但会削弱"差异化深度"（见 §7.6 第①问）。

### 1.3 三条主线（所有改动必须能归到其中一条）

1. **可信**：三感同一拍点、落点数学自洽、状态持久化、报告可导出。
2. **可看**：暖白卡片体系、单一强调色、巨号数字、零装饰噪音、证据类视觉。
3. **可演**：3 分钟讲得完、录得下来、评委能用自己的话复述。

### 1.4 明确不做（做了是负收益）

- ❌ 真 3D 镜筒（`ModelComponent` + GLTF）——需要重做刮擦命中层，等于换方案。HANDOFF §9 已定方案 A。
- ❌ 老化时间轴 / 逆向拆解动画——需要 shader 参数或贴图序列，SDK 未验证运行时可改材质。
- ❌ 触觉仿真（摸到像金属/像玻璃）——裸手无马达，物理上不成立。
- ❌ 新增依赖（Room / kotlinx.serialization / Retrofit）——只用 Android 内置 `org.json`。
- ❌ 引入图片资产做装饰——所有视觉必须是代码生成（Canvas / 渐变 / 程序化纹理）。
- ❌ 引入 3D 模型 / GLTF 资产。**P3.5 不在此列**：它只把输入源从平面指针换成射线命中平面，渲染仍是现有 2D Canvas。

---

## 2. 当前基线（已取证，别重复查）

### 2.1 代码地图（行号仅作索引）

> **行号会随每次改动漂移，禁止按行号定位编辑。** 一律用函数名或唯一字符串 `grep -n`。下表是 2026-11-24 的基线快照，仅供快速对照；与代码不一致时以代码为准。

| 文件 | 行数 | 关键位置 |
|---|---|---|
| `content/HomeStage.kt` | 1544 | 见下表 |
| `content/LensSpec.kt` | 225 | `RegionId` / `LensRegion` / `LensModel` / `LensSpec.models` / `hapticPattern()` |
| `platform/LaunchActivity.kt` | 5 | 入口 |

`HomeStage.kt` 锚点：

| 行 | 内容 |
|---|---|
| 87–89 | `Accent = #56D6FF` / `Warn = #FF9A5C` / `TextDim = #93A6BE` |
| 90 | `READ_THRESHOLD = 0.22f` |
| 92–97 | `InspectionRecord(modelKey, modelName, readCount, flaggedCount)` ← 只有 4 字段 |
| 100 | `HomeStage()` |
| 105 | `history = remember { mutableStateListOf<InspectionRecord>() }` ← 不落盘 |
| 118–131 | `generateReport()`；**122 行 `history.removeAll { it.modelKey == model.key }`** |
| 134–182 | `SpatialView`；`initial` 设位姿并 `addEntity`，`update` 每次重组再设一遍 |
| 163/170/173 | `AttachmentPanel` 尺寸 `680×1650` / `1650×1210` / `680×1650` |
| 186 | `InspectionBench()`（全部交互状态） |
| 203–204 | `strokes` / `traces`，**无上限** |
| 306–328 | 触觉 while 循环（`delay(intervalMs)`） |
| 331–340 | 音频 `LaunchedEffect` |
| 343–352 | 背景呼吸 `LaunchedEffect` |
| 358 / 933 | 镜筒 `scale` **两处独立计算** |
| 379–392 | `toDesign` 逆变换 |
| 567–639 | `SidePanel` 深蓝渐变壳 |
| 642–758 | `ModelLibraryPanel` |
| 761–919 | `InspectionReportPanel` |
| 921–1304 | `drawScene()` 镜筒绘制 |
| 1095 | `for (gx in 612..700 step 6)` 写死坐标的竖线 |
| 1306–1403 | `drawHoloWorkshop()` 170+ 条装饰线 |
| 1406–1544 | `SpatialScrapeAudio` 实时 PCM |
| 1518 | `envelope += (target - envelope) * 0.0012f` ← τ≈17ms |
| 1523 | `phase += freqHz * 4.0 / SAMPLE_RATE` |

### 2.2 已确认缺陷清单（按批次归口）

| # | 位置 | 现状 | 后果 | 批次 |
|---|---|---|---|---|
| D01 | 无 `.git` | `git status` 报 not a repository | **提交阻断**，直接失格 | P0 |
| D02 | `:379-392` | 逆变换漏 `÷zoom`，pivot 固定 `bodyCenterPx`（正向锁定用分区中心） | 锁定 1.35× 后同区续刮落点外偏（≤1 格）；**属卫生项，不是主要失分点** | P0 |
| D03 | `:92-97` | 记录仅 4 字段，无时间戳/分区明细/结论文字 | 不叫报告，叫计数器 | P1 |
| D04 | `:105` | 内存态，无落盘 | 杀进程即丢全部历史 | P1 |
| D05 | `:122` | 同机型只留最新一条 | 无法做"这次比上次多磨了什么" | P1 |
| D06 | 全文件 | 无导出/分享 | 评委问"报告能带走吗"答不上 | P1 |
| D07 | `LensSpec:156` | 24mm `wearProfile=34,10,26,18,30` 无 flagged | 首屏"0 复查"像功能没写完 | P1 |
| D08 | `:306/331/343` | 三个独立 loop，相位互不相干 | "三感同步"实际各播各的 | P2 |
| D09 | `~1293` | 节奏柱高度写死，不随脉冲 | 唯一能编码磨损的可视化是静止的 | P2 |
| D10 | `:1518` | release 常数 0.0012 → τ≈17ms | 松手 50ms 内干净，无尾音，"金属感"无从谈起 | P2 |
| D11 | `:1523` | 音频基频 = 触觉 ×4 | 标尺不一致（**不硬改**，见 P2.4） | P2 |
| D12 | 面板位姿 | `update{}` 每帧覆盖硬编码位姿 | 面板不可拖/不可复位 | P3 |
| D13 | 全场景 | 无 passthrough 落点、无托盘锚点 | "运用 MR"无落点 | P3 |
| D14 | `:567-639` | 深蓝渐变 + 32% 白高光 | 与参考片路线相反，发灰 | P4 |
| D15 | `:1306-1403` | 170+ 装饰线（网格/光环/刻度/四角/扫描/暗角） | 2026 年最"廉价"的视觉符号 | P4 |
| D16 | `:170` | 中窗 `1650×1210`，比侧栏矮 27% | 中间矮一截 | P4 |
| D17 | `LensSpec:151-199` | 镜筒设计区 600×180 → 占中窗宽 47% / 高 22.5% | 中窗空 | P4 |
| D18 | 全局 | 强调色出现 13 处 | 强调色泛滥即不强调 | P4 |
| D19 | `:203` | `strokes` 无上限，每帧全量重绘 | 长刮掉帧 | P5 |
| D20 | `:1306` | 静态背景每帧重画 | 170 draw op/帧，真机 90Hz 生死线 | P5 |
| D21 | 无路演物料 | 无脚本、无录屏、无 README/LICENSE | 路演 10 分空转 | P6 |

### 2.3 SDK 能力实测（反编译 `6.2.8` AAR 确认，别再猜）

| 类 | 结论 | 用法 |
|---|---|---|
| `ModelViewInteractableComponent` | ❌ `final class` 无 `public` —— package-private | **应用层调不到，这条路死了** |
| `AttachmentPanelBuilder` | ⚠️ 仅 `AttachmentPanel(id, IntSize, Alignment, content)` | **SDK 不提供面板拖拽，必须手写** |
| `ControllerTrackingProvider` | ✅ public：`start()` / `stop()` / `addListener` / `getDataFlow(): SharedFlow<ControllerTrackingData>` / `getLatestData()` / `addControllerActionListener` | 手柄位姿可读，**不需要 spike** |
| `ControllerTrackingData` | ✅ public：`getLeft()` / `getRight(): ControllerPose` | 左右手各一份位姿 |
| `ControllerPose` | ✅ public：`getPosition(): Vector3` / `getRotation(): Quat` | 射线起点与朝向 |
| `HandTrackingProvider` | ✅ public，含 `HandJoint` / `HandPinch` / `AimPose` | 裸手捏合可读 |
| ECS 可用组件 | ✅ `PostProcessingConfig` / `DynamicShadowComponent` / `ImageBasedLightComponent` / `ModelComponent`(GLTF) / `ParticleComponent` / `GroundShadowComponent` / `OpacityControllerComponent` / `PhysicsWorldComponent` / `RigidBodyComponent` / `CollisionComponent` / `AnimationResourceLibraryComponent` | 是未来冲 90+ 的杠杆，25 天内只用 `OpacityControllerComponent`（若需要） |

> `ControllerActionData` 的按键字段（trigger/grip 具体名）未逐字段确认，Trae 用 P3 首条命令自行 `javap` 核对。

### 2.4 环境与命令（唯一有效写法）

```powershell
# 构建
cd "c:\Users\hopeautumn\Documents\Trae-CN\default\pico-lens-inspect"
$env:JAVA_HOME="D:\JDK"
.\gradlew.bat :app:assembleDebug --offline

# adb
$adb = "C:\Users\hopeautumn\.cache\android-sdk\platform-tools\adb.exe"
& $adb devices
& $adb -s emulator-5554 install -r app\build\outputs\apk\debug\app-debug.apk
& $adb -s emulator-5554 shell am force-stop com.example.lensinspect
& $adb -s emulator-5554 shell am start -n com.example.lensinspect/.platform.LaunchActivity

# pico-cli（截图唯一有效方式）
$pico = "C:\Users\hopeautumn\AppData\Roaming\npm\pico-cli.cmd"
& $pico capture camera reset
& $pico capture camera get
& $pico capture screenshot --spatial --size 1920x1080 --out shots\p4-a.png
& $pico interact query --package com.example.lensinspect --format json
& $pico interact act --package com.example.lensinspect --text "50mm 标准" --action click --format json

# 日志
& $adb -s emulator-5554 logcat -d --pid=<pid> | Select-String "FATAL|Exception|ANR|LensAudio"
```

**环境五坑**（每一坑都真实踩过）：

1. `adb screencap` 对 Spatial 层返回黑屏 —— 只有 `pico-cli capture --spatial` 有效。
2. 模拟器相机位姿会漂移（重启后不同）。**验证布局前必须 `capture camera reset`**，否则会把相机漂移误判成布局参数错误，越改越乱。
3. 应用启动后 **9s 自动演示 + 12s**，手动测试前等约 22s，否则会跟自动刮擦抢状态。
4. 面板位姿要在 `initial` 和 `update` 各设一次，只设 `initial` 会被锚点初始化覆盖回中央。
5. `pico-cli doctor` 退出码 4 只是有非阻塞 warn，不是失败，别重试。

### 2.5 最终几何参数（唯一真源）

| 面板 | size（px） | position（m） | yaw | 生效批次 |
|---|---|---|---|---|
| `model_library` | 680×1650 | (-0.68, 1.35, -1.30) | +25° | P4 |
| `inspection_bench` | **1650×1650**（P0–P3 期间暂为 1650×1210） | (0, 1.35, -1.18) | 0° | P4 改尺寸，P3 改 z |
| `inspection_report` | 680×1650 | (0.68, 1.35, -1.30) | -25° | P4 |
| `stage_dock` | 1650×240 | (0, 0.92, -1.06) | 0° | P3 |

规则：
- 位姿**只在 `panelPoses` 定义一次**，`initial` 与 `update` 都读它（P3.2）；禁止再写字面量（C6）。
- 深度阶梯：dock -1.06 → bench -1.18 → 侧栏 -1.30，相邻 0.12m，形成三层视差。
- 中窗改方后必须复核 dock 与 bench 的下沿间距，避免互相遮挡。
- `CONTENT_ZOOM` 是**渲染缩放**，不属于 `LensModel` 几何字段，不受 C1 约束。

---

## 3. 技术实现要求（P0–P6）

### P0 · 地基（0.5 天，+4 分）

> 目的：消除提交阻断，把坐标数学修对，建立可测的纯函数。**不做视觉。**

#### P0.1 建仓库

```powershell
git init
# .gitignore 必须含：build/  .gradle/  .idea/  *.apk  shots/*.mp4  *.log
# 保留并纳入版本：shots/*.png（截图是证据）、run-emulator.ps1、smoke-*.ps1（移到 tools/）
```

- **把 `run-emulator.ps1`、`smoke-drag.ps1`、`smoke-full-test.ps1`、`sendinput_test.ps1` 移到 `tools/`**，不要删。它们是"AI 驱动开发流"的物证，路演时要给评委看"5 轮 120° 旋转压测、15 次 camera move 全 SUCCESS"。
- 删除：`app/src/main/assets/box.usdz`（217KB，模板遗留，无引用）、`emu-run.log`、`emu-run2.log`。
- `LICENSE` 用 **Apache-2.0**（比 MIT 更适合"有专利/商业意图"的项目）。
- 首次提交后 `git tag v0.1-baseline`，后续每批一个 commit。

#### P0.2 修 `toDesign`（`:379-392`）

现状三处不一致：
- 正向锁定使用**分区中心**做 pivot（`:978-989`），逆向固定用 `bodyCenterPx`。
- 逆向漏 `÷zoom`。
- 逆向的 y 轴只除以 `cos(yaw)`，未处理 pitch 的复合次序。

**先看清正向到底是什么（`:977-993` 实测）**，它是三层嵌套、两个不同 pivot：

```kotlin
// 正向（drawScene 内）
val pivotZoom = lockedId?.let { 分区中心 } ?: 镜身中心      // ← zoom 绕这个
val pivotBody = 镜身中心                                    // ← rotate / sx 绕这个
withTransform({ scale(zoom, zoom, pivot = pivotZoom) }) {   // ① 最外层
    withTransform({ rotate(pitch, pivot = pivotBody) }) {   // ②
        withTransform({ scale(sxBody, 1f, pivot = pivotBody) }) { ... }  // ③ 最内层
    }
}
// sxBody = max(0.10f, abs(cos(yaw)))
```

要求：把变换提成**顶层纯函数**，放在新文件 `content/StageTransform.kt`。**必须保留两个 pivot 和三层次序**，不能简化成单 pivot：

```kotlin
internal data class StageXform(
    val scale: Float,        // 设计单位 -> 屏幕像素（已含 CONTENT_ZOOM）
    val originX: Float,
    val originY: Float,
    val yawDeg: Float,       // 用于推导 sxBody = max(0.10, |cos yaw|)
    val pitchDeg: Float,
    val zoom: Float,         // 1.0 或 1.35
    val pivotZoomX: Float,   // 设计坐标：锁定=分区中心，未锁定=镜身中心
    val pivotZoomY: Float,
    val pivotBodyX: Float,   // 设计坐标：恒为镜身中心
    val pivotBodyY: Float,
)

internal fun designToScreen(p: Offset, x: StageXform): Offset
internal fun screenToDesign(p: Offset, x: StageXform): Offset
```

逆向次序必须是正向的严格反序：

```
screenToDesign(p):
  1) 除以 zoom，绕 pivotZoom
  2) 旋转 -pitch，绕 pivotBody
  3) 除以 sxBody（水平），绕 pivotBody
  4) 屏幕像素 -> 设计单位（减 origin，除 scale）
```

硬要求：
- `screenToDesign(designToScreen(p)) ≈ p`，误差 ≤ 0.5px（多组 yaw / pitch / zoom / locked 组合）。
- **`pivotZoom` 必须随 `lockedId` 变化**——这是原 bug 的第二处：正向锁定用分区中心，逆向固定用 `bodyCenterPx`，两者不一致。
- `HomeStage` 里正向与逆向**必须用同一个 `StageXform` 实例**，禁止各自算一遍。

> 注：这个 bug 的感官影响被早期评估高估了（锁定后 pivot 就是分区中心，误差 ≤1 格），它是**卫生项不是分数项**。但它是唯一能用单测锁死的数学，必须修。

#### P0.3 单测（`:app:testDebugUnitTest` 必须全绿）

新建 `app/src/test/java/com/example/lensinspect/StageLogicTest.kt`，覆盖：

| 用例 | 断言 |
|---|---|
| `screenToDesign ∘ designToScreen` 往返 | 8 组 (yaw, pitch, zoom) 组合误差 < 0.5px |
| `regionAt(x)` 五分区边界 | 边界值取左闭右开；`skinLeft-1` 返回 null |
| `hapticPattern()` | `level ∈ [40,255]`；`intervalMs ≥ 40`；`repaired → skipEvery==3` |
| 覆盖率累积 | 同点重复刮不涨；跨格刮按格数单调涨 |
| `LensRegion.flagged` | `wear==64 → false`；`wear==65 → true`；`repaired → true` |

#### P0 验收

```powershell
.\gradlew.bat :app:testDebugUnitTest --offline
.\gradlew.bat :app:assembleDebug --offline
git status --short          # 应只含本批改动
```
- [ ] 单测全绿，输出 `BUILD SUCCESSFUL`
- [ ] `git log --oneline` 至少 1 条提交
- [ ] `git status` 无未追踪的 `build/`

---

### P1 · 证据链（2 天，+5.5 分）

> 目的：把"刮完给个数字"升级成"能带走、能对比、能复检"的验收报告。**这是功能设计 25 分里最大的一块缺口。**

#### P1.1 数据契约（先定，后写代码）

新建 `content/InspectionRecordV2.kt`：

```kotlin
data class RegionFinding(
    val id: String,            // "MOUNT" | "GLASS" | ...
    val wear: Int,
    val toleranceMm: Float,
    val repaired: Boolean,
    val read: Boolean,
    val flagged: Boolean,
    val conclusion: String,    // 来自 region.note
)

data class InspectionRecordV2(
    val id: String,                    // UUID
    val modelKey: String,
    val modelName: String,
    val modelSpec: String,
    val timestamp: Long,               // System.currentTimeMillis()
    val operator: String,              // 默认 "operator-01"，可在右栏切
    val readCount: Int,
    val totalRegions: Int,
    val flaggedCount: Int,
    val verdict: Verdict,              // PASS / REVIEW / INCOMPLETE
    val conclusionText: String,
    val regions: List<RegionFinding>,
    val wearDeltaFromPrevious: Int?,   // 与同机型上一条的"最高磨损差"
    val newFlags: List<String>,        // 本次新增的复查分区
)

enum class Verdict(val label: String) {
    PASS("初检通过"),
    REVIEW("建议复查"),
    INCOMPLETE("未完成检验"),
}
```

`verdict` 判定规则（**必须实现为纯函数**，可测）：

```
未读分区 > 0            -> INCOMPLETE
flagged > 0             -> REVIEW
flagged == 0 且 全读     -> PASS
```

#### P1.2 落盘 `content/HistoryStore.kt`

- 位置：`context.filesDir/history.json`，UTF-8，`org.json`（Android 内置，零依赖）。
- 结构：`{ "version": 1, "records": [ ... ] }`，`records` 按 `timestamp` 倒序。
- 单向数据流：`HistoryStore` 持有 `StateFlow<List<InspectionRecordV2>>`；UI 只订阅；写入走 `Dispatchers.IO` + `Mutex`，**禁止 UI 直接改 list**。
- 启动时加载，解析失败则备份坏文件为 `history.corrupt.{ts}.json` 并以空列表启动（不崩）。
- 上限：保留最近 50 条，超出截断。
- **必须做的验收**：写报告 → `am force-stop` → 重启 → 历史仍在。

#### P1.3 取消"同机型只留最新"（删 `:122`）

- 同机型保留全部记录（上限 50 条全局）。
- 左栏历史条目改为**按机型分组**：机型名 + `N 次` 徽标，展开显示最近 3 条。
- 每条显示：`MM-dd HH:mm` + `已检 x/y` + `复查 n` + **变化标记**（`较上次 +6% 磨损` / `新增复查 OIS` / `首次验货`）。

#### P1.4 报告可读化（右栏）

现状只有"已读 5/5 / 重点复查 2 处"。要求补：

1. **结论卡**：大字 `PASS/REVIEW` + 一行人话（`五项全合格，可交割` / `建议复查 2 处：卡口螺纹、防抖组件`）。
2. **分区明细行**：`分区名 · 磨损 78% · 公差 ±0.03mm · 拆修有 · 复查`（每行 11–13sp，最多 5 行）。
3. **复检对比条**（仅当同机型有历史）：`上次 11-20 · 最高磨损 72% → 本次 78%（+6）`。
4. **导出按钮**：见 P1.5。

#### P1.5 导出（`FileProvider` + `ACTION_SEND`）

- 新增 `res/xml/file_paths.xml`：`<files-path name="reports" path="reports/" />`
- `AndroidManifest.xml` 注册 `FileProvider`，authorities `${applicationId}.fileprovider`。
- 导出内容：纯文本（`.txt`，人可读）+ JSON（`.json`，机可读），一次导出两个文件用 `ACTION_SEND_MULTIPLE`。
- **降级路径必须实现**：若无接收方（`resolveActivity == null` 或抛 `ActivityNotFoundException`），写入 `filesDir/reports/` 并用 Toast 显示完整路径。模拟器上大概率走降级，**这不是失败**。

#### P1.6 四机型结论形态（改 `LensSpec.kt`）

目标：让四款机型覆盖**四种不同的报告形态**，证明"报告系统能表达多种结论"，而不是"四个都有复查"。

| 机型 | 数据改动 | 目标形态 | 报告文案 |
|---|---|---|---|
| 24mm 广角 | 不改（`34,10,26,18,30`，无拆修） | **0 复查 / PASS** | `五项全合格，无复查项，可交割` + **绿色合格态** |
| 85mm 人像 | 不改（`oisRepaired=true`） | 1 复查 / 机械件 | `建议复查 防抖组件：拆修痕迹明显` |
| 50mm 标准 | **OIS 62 → 68** | 2 复查 / 多点 | `建议复查 2 处：卡口螺纹、防抖组件` |
| 100mm 微距 | 不改（APERTURE 70） | 1 复查 / 光学件 | `建议复查 光圈叶片：磨损偏高` |

> 只有一处数据改动（50mm OIS 62→68）。**必须新增 `Verdict.PASS` 的绿色态** `#2C6B4A`——现在只有青（Accent）和橙（Warn），缺 success 色，这是必须补的设计元素。

#### P1.7（加分，0.5 天）磨损趋势外推

在报告卡底部加一条**三档微型趋势**，纯数据推导，不需要资产：

```
当前 78%  ·  再 5k 次快门 ≈ 84%  ·  再 20k 次 ≈ 96%
```

推导函数（纯函数，可测）：

```kotlin
fun projectWear(current: Int, shutterDelta: Int): Int =
    (current + shutterDelta / 5000f * 6f * (1f + current / 100f)).toInt().coerceAtMost(100)
```

用 `Row` + 3 段渐变条（`Brand.Pass → Brand.Warn → Brand.Accent`）呈现，不要画图表。

#### P1.8（可选，0.5 天）拆修时间轴叙事

> 来源：对"商品即信息"评估方向四的专业变体。原版"碎片倒流爆散"不可行（需完整拆解模型 + 逆向动画），但"用 `repaired` 讲这支镜头的维修史"零资产、可直接做。

**范围（只做这些）**：
- 右栏结论卡下方新增一条**维修史横条**：`出厂 → 约 2 年前拆修（卡口） → 本次验货`，3–4 个节点，`Brand.Accent` 12% 细线 + 6dp 圆点，纯 Compose/Canvas。
- `conclusionText` 追加一句：`该镜头有拆修史（卡口），建议核对维修记录与镜片对位。`
- 无拆修史的机型显示 `无拆修记录`，不显示空条。

**不做**：逆向拆解动画、碎片物理、真实维修记录导入、时间轴可拖动。
**数据说明**：历史维修时间无真实来源，文案写"约 2 年前"并在 README 标注为演示数据。
**Gate**：P1.1–P1.6 全过且剩余缓冲 ≥5 天；否则砍。
**验收**：50mm / 85mm 出现维修史条；24mm / 100mm 显示"无拆修记录"。

#### P1 验收

- [ ] 生成报告 → `force-stop` → 重启 → 左栏历史条数与内容一致
- [ ] 同一机型跑两次 → 第二条显示 `较上次 +N%`
- [ ] 24mm 显示绿色 `初检通过`，50mm 显示 `建议复查 2 处`
- [ ] 右栏点导出 → 有分享面板；无接收方时 Toast 出路径且文件真实存在
- [ ] `history.json` 用文本编辑器打开是合法 JSON，含 `regions` 数组
- [ ] 提交 `P1: 证据链 —— 落盘/明细/复检对比/导出`

---

### P2 · 三感同拍（2 天，+4 分，**ROI 最高**）

> 目的：让 25 分的创新项**在屏幕上看得见**。现在触觉只让背景 alpha 从 1.5% 变到 4.0%（差 2.5%，人眼分辨不出），节奏柱是写死高度。"三感同步"目前是三感各播各的。

#### P2.1 单一节拍时钟（**绝对时间，不要 `delay` 累加**）

新建 `content/BeatClock.kt`：

```kotlin
internal class BeatClock {
    var t0 = 0L; private set
    var intervalMs = 100L; private set
    var index = 0L; private set

    fun restart(interval: Long) { t0 = SystemClock.elapsedRealtime(); intervalMs = interval; index = 0 }
    fun fraction(now: Long = SystemClock.elapsedRealtime()): Float =
        (((now - t0) % intervalMs).toFloat() / intervalMs).coerceIn(0f, 1f)
    fun advanceTo(now: Long = SystemClock.elapsedRealtime()) { index = (now - t0) / intervalMs }
}
```

硬要求：
- 触觉循环用 `while` + **目标时刻对齐**：`val nextAt = t0 + index * intervalMs; delay(maxOf(0, nextAt - now))`，**禁止 `delay(intervalMs)` 累加**（Compose/Android 抖动 5–15ms，GLASS 的 83ms 会被抖 6–18%，"基频=精度等级"这个卖点会被自己拆掉）。
- 视觉侧**只读 `fraction()`**，用 `produceState` 每帧算，不自己维护计时器。

#### P2.2 节奏柱绑真实脉冲（`:1293-1303`）

现状实测：`val barH = L(12f) + L(4f) * k` —— **柱高只随序号变，与磨损、脉冲全无关**，注释还写着"保持恒定"。这就是"创新点看不见"的根因。

- 每次 `beat` 触发：目标高度 `1.0f`，然后按 `exp(-6 * fraction)` 衰减。
- 柱高映射分区语义：**柱高 = 磨损归一化**（`0.35 + wear/100 * 0.65`），**柱色 = 三态**（待检 `Ink.Tertiary` / 已读 `Brand.Accent` / 复查 `Brand.Warn`）。
- 5 根柱必须同时受 `fraction` 影响（同拍起落），但基准高度各不相同 —— 这样一眼能看出"五个分区、五个磨损值、同一拍"。

#### P2.3 剖面孔洞 per-pulse 波纹

- 每个已读分区的剖面边缘，加一圈半径随 `fraction` 扩散的描边：`r = base + fraction * 6dp`，`alpha = (1 - fraction) * 0.5`。
- 波纹必须画在 `clipPath` **之外**（否则被裁掉看不见）。
- 只在 `scraping == true` 时激活；静止时不画（避免持续重绘）。

#### P2.4 音频：同拍 + 尾音 + 分区音色（`1406-1544`）

三条独立改动，**不要混在一起改**：

**(a) 包络改三段，暴露 release**

```kotlin
// 现状：envelope += (target - envelope) * 0.0012f  → τ≈17ms，无尾音
// 目标：attack 8ms / release 240ms
private const val K_ATTACK  = 0.0026f   // τ≈8ms
private const val K_RELEASE = 0.000086f // τ≈240ms
val k = if (target > envelope) K_ATTACK else K_RELEASE
envelope += (target - envelope) * k
```

尾音（ringing）：松手后 250ms 内叠加一段按分区中心频率衰减的正弦：

```kotlin
// ring 只在 release 阶段注入，τ≈320ms，幅度 ≤ 主信号 12%
ringEnv += (0f - ringEnv) * 0.000065f
val ring = sin(ringPhase * 2 * PI).toFloat() * ringEnv * 0.12f
```

**(b) 分区音色做共振峰，不要只改亮度**

现状五个分区全是 `filteredNoise + tone*0.07`，听起来是"同一个声音变亮变响"。要求每个分区 **2 段 band-pass 共振峰**（不用引入依赖，用二阶 IIR biquad 手写 20 行）：

| 分区 | 共振峰 1 | 共振峰 2 | 特征 |
|---|---|---|---|
| MOUNT 卡口螺纹 | 1.8 kHz | 3.2 kHz | 金属刮擦，带颗粒 |
| GLASS 镜片组 | 4.0 kHz | 6.0 kHz | 玻璃，脆、短 |
| APERTURE 光圈叶片 | 2.4 kHz | 4.8 kHz | 薄片，带轻微 flutter |
| AF_MOTOR 对焦马达 | 900 Hz | 1.6 kHz | 闷、带 7Hz 幅度调制 |
| OIS 防抖组件 | 600 Hz | 1.2 kHz | 最低、带 5Hz 晃动 |

验收方式：**盲听五段录音能区分**。若无法盲听区分，视为未完成。

**(c) ×4 映射：不改代码，改文档与 UI**

`phase += freqHz * 4.0 / SAMPLE_RATE` 保留。理由：90Hz 触觉基频直接当音频基频，多数头显扬声器几乎听不见。

但**必须**在报告面板底部与 README 里给出对照表：

```
触觉 90Hz  →  听觉 360Hz      （卡口，低频金属）
触觉 320Hz →  听觉 1280Hz     （镜片，高频脆响）
```

并在代码注释里写明"这是刻意的可听化映射，不是 bug"。**让评委看到这是设计，而不是偷换标尺。**

#### P2 验收

- [ ] 录 15s 屏幕：节奏柱每拍跳一次，5 根柱同拍不同高
- [ ] 松手后音频有可闻尾音（≥200ms），不是瞬断
- [ ] 五个分区各录 3s，盲听可区分（自评即可，写明未达标的项）
- [ ] 触觉间隔用 `logcat` 打点，连续 20 次间隔标准差 < 5ms（证明绝对时间有效）
- [ ] 提交 `P2: 三感同拍 —— 绝对时间节拍/节奏柱/波纹/音色`

---

### P3 · 空间交互（2 天，+3 分）

> 目的：让评委"伸手去抓面板"时不会抓空。**这是交互 15 分里唯一没做的一块。**

#### P3.1 先确认自己能用哪些 API（一条命令，别猜）

```powershell
$jar = "$env:USERPROFILE\.gradle\caches\modules-2\files-2.1\com.pico.spatial.tracking\tracking\6.2.8"
# 找到 tracking-6.2.8.aar，解出 classes.jar，然后：
& "D:\JDK\bin\javap" -p com/pico/spatial/tracking/controller/ControllerAction.class
```

已确认可用（`javap` 实测）：

```
public final class ControllerTrackingProvider implements DataProvider<ControllerTrackingData>
  public StartResult start();
  public void stop();
  public void addListener(DataListener<ControllerTrackingData>);
  public SharedFlow<ControllerTrackingData> getDataFlow();
  public ControllerTrackingData getLatestData();
  public void addControllerActionListener(ControllerActionListener);

public final class ControllerTrackingData
  public ControllerPose getLeft();
  public ControllerPose getRight();

public final class ControllerPose
  public Vector3 getPosition();
  public Quat getRotation();
```

#### P3.2 面板位姿状态化（D12）—— **必做，可模拟器验证**

现状 `update{}` 每次重组把硬编码位姿写回，任何拖拽都会被立刻覆盖。改法：

```kotlin
private data class PanelPose(val x: Float, val y: Float, val z: Float, val yaw: Float)

val panelPoses = remember {
    mutableStateMapOf(
        "model_library"      to PanelPose(-0.64f, 1.35f, -1.30f,  22f),
        "inspection_bench"   to PanelPose( 0.00f, 1.35f, -1.18f,   0f),
        "inspection_report"  to PanelPose( 0.64f, 1.35f, -1.30f, -22f),
    )
}
```

- `initial` 与 `update` **都**从 `panelPoses` 读，不再写字面量。
- 每个面板顶部加 **56dp 拖拽条**（`Row` + `pointerInput` + `detectDragGestures`），样式：`Ink.Tertiary` 40% 的 48×4dp 圆角条，居中，上方留 10dp。
- 拖拽映射到**面板自身平面**：`world = panelPos + right * (dx * s) + up * (-dy * s)`，`s = 0.00042f`（约 1px→0.42mm，1.65m 宽的面板拖 0.6m 需要 ~1400px）。
- 钳制：`x ∈ [-1.05, 1.05]`、`y ∈ [1.05, 1.75]`、`z ∈ [-1.45, -0.95]`。
- **双击拖拽条 = 复位该面板**（回默认位姿）。
- 拖拽时必须 `requestDisallowInterceptTouchEvent`，避免与面板内滚动/刮擦冲突。

#### P3.3 MR 落点（D13）—— 必做，低成本高收益

新增第 4 块面板 `stage_dock`：

```
id   = "stage_dock"
size = IntSize(1650, 240)
pose = (0f, 0.92f, -1.06f, 0f)
```

内容三块横向排布（权重 2:3:2）：

1. **左**：`已读 3/5` + 五个圆点（三态着色）
2. **中**：一条 `h=6dp` 的分段进度条（5 段，段间 3dp 缝），段色按状态
3. **右**：主 CTA `生成验收报告`（`Brand.Accent` 实底、`Ink.OnAccent` 字、`RoundedCornerShape(14.dp)`、高 44dp；未满足条件时 `Ink.Tertiary` 底 + 禁用）

dock 用**独立 `SidePanel` 变体（横向壳）**，白框 + 暖白内区，与三窗同材质。**不要画托盘 3D 透视**——在模拟器里会显得假。

效果：空间里从"3 块面板"变成"3 块 + 1 条控制带"，形成 4 个深度层（dock z=-1.06 最近，中窗 -1.18，侧栏 -1.30），视差产生"这是空间 UI 不是贴图"的直觉。

#### P3.4 手柄射线抓取（可选，**只在模拟器验证通过后才合入**）

前置：`pico-cli` 能模拟控制器（`pico-cli --help` 里查 `controller` 子命令）。若不能，**跳过，不要交死代码**。

若可：
- `ControllerTrackingProvider().start()`，订阅 `dataFlow`，取 `right.position + rotation * forward` 形成射线。
- 射线与面板平面（`panelPos` + `panelYaw` 的前向）求交，命中且在面板矩形内 → 记录 `grabOffset`。
- 抓取键 = `ControllerAction` 的 trigger（字段名先用 `javap` 核对）。
- 抓取期间面板位置 = 射线击中点 - `grabOffset`；松手结束。
- 面板拖拽条仍保留（鼠标/触摸路径），两条路径写同一个 `panelPoses`。

#### P3.5（可选，2–3 天）表面命中：射线 → 面板局部坐标

> 来源：对"商品即信息"评估方向二的深度版。判断："商品即界面"要成立，命中必须发生在**镜筒表面**，而不是矩形画布的任意空白处。当前是 `detectDragGestures` 平面拖拽，评委看不出"表面"语义。

**可行性已确认**（§2.3）：`ControllerTrackingProvider` / `ControllerTrackingData` / `ControllerPose` / `HandTrackingProvider` 均 public。

**范围（严格限定）**：
- 渲染**仍是现有 2D Canvas 镜筒**：不引入 GLTF、不改 `drawScene`、不改 `LensModel`。
- 只替换输入源：controller / hand 射线与面板平面求交 → 面板局部像素 → 复用现有 `screenToDesign` → 复用现有 `addScrape`。
- 起刮条件加严：射线必须命中镜筒实体（投影到设计坐标后落在 body 矩形内）；命中面板空白只允许转视角，不起刮。

**不做**：3D 表面法线/曲率、逐面片刮擦、手势骨骼驱动、捏合缩放。
**Gate**：`pico-cli --help` 能模拟 controller 位姿，且模拟器可复现"命中 / 未命中"两种结果。任一不满足 → 跳过，**不留死代码**。
**降级**：鼠标拖拽路径必须保留，与射线路径写同一个 `addScrape`。
**验收**：射线打镜筒 → 起刮；打空白 → 不刮；命中位置与剖面位置误差 ≤1 格。

#### P3 验收

- [ ] 右键拖拽任一面板顶部条 → 面板跟着动，松手停住
- [ ] 双击 → 复位到初始位姿
- [ ] 拖到边界 → 被钳制，不会飞出视野
- [ ] `pico-cli capture camera get` 确认相机在 `(0,0,0)` 时四块面板完整入画
- [ ] 截图 `shots/p3-dock.png`：能看到 dock 与三窗的层次
- [ ] 提交 `P3: 空间交互 —— 面板可拖/复位/底部 dock/层次`

---

### P4 · 视觉（1.5 天，+3 分，**做到 A+B 就停**）

> 完整依据见 `EVAL-spatialsdk.md`。此处只给执行摘要与硬标准。**A 组 2h、B 组 3h、C 组半天、E/F 共 1.5h，做完立刻转 P5/P6**；D 组 2h 可选。

#### P4.A 材质换血（2 小时）

1. 新建 `content/StageTheme.kt`，写入 §4.1 的设计令牌（完整代码已给）。
2. `HomeStage.kt:87-89` 三个 `val` 改为引用令牌。
3. **12 处 `color = Color.White` → `Ink.Primary`**。行号会漂移，**以 `grep -n "Color.White"` 的结果为准**（实测当前在 `677/703/717/738/796/836/865` 等处，全部是 Compose 文字，Canvas 里没有 `Color.White`，可安全批量替换）。
4. 8 处深色底 → 浅色卡底（见 §4.5 对照表）。
5. `SidePanel`（`:567-639`）重写为"白框 + 暖白内区"：外层 `Card.Rim` 铺满 + `padding(11.dp)` + 内层 `Card.Top→Card.Bottom` 渐变 + 外圆角 `26.dp` / 内 `17.dp` + 顶端 1dp 白渐隐线。**删掉青色光条。**
6. `drawHoloWorkshop`（`:1306-1403`）整段替换为：暖白渐变底（`#FCFAF6→#F4F0E8→#EDE7DD`）+ 中心偏上暖顶光 + `h*0.735` 处 10% 灰台面线 1 条 + 24 条 ≤6% alpha 刻度 + 5%–11% 暖光呼吸。**网格、4 光圈、四角、扫描带、暗角全部删掉。**
7. 三窗位姿：`±0.68 / yaw ±25°`，中窗 `z=-1.18`。

#### P4.B 内容密度（3 小时）

1. 中窗 `IntSize(1650, 1650)`（与侧栏等高）。
2. `LensSpec` 加 `const val CONTENT_ZOOM = 1.45f`；`HomeStage.kt:358` 与 `:933` **两处 `scale` 同乘**（不同乘 = 落点偏移，见 §6.3 坑 1）。
3. 右上角改 **巨号数字**：`readRegions.size` 用 `54.sp`、`/ 5` 用 `20.sp`，颜色三态（空 `Ink.Tertiary` / 全读 `Brand.Pass` / 有复查 `Brand.Warn`）。
4. 底部插 **五分区检视带**：`Row` + 5 × `weight(1f)`，`spacedBy(8.dp)`（不是 12dp，会挤出去），每格 `11.sp 分区名` + `11.sp 百分比` + `4.dp 进度条`。
5. 中窗内外边距统一 `34.dp`。
6. 投影压暗：`:942/950/955` 的 `0x59000000 / 0x44000000 / 0x66000000` → `0x24000000 / 0x1C000000 / 0x30000000`（浅底上原值会发脏）。
7. 三种空态文案：无历史 → `尚无验收记录，刮开镜身后生成第一份报告`；无已读 → `刮开任意分区开始验收`；无复查 → `五项均未见明显异常`。

#### P4.C 证据视觉（半天，**ROI 最高的新增元素**）

复查项现在只有 `◉` 两个字符。改为：

1. **磨损特写圆**（右栏每个复查分区旁，72×72dp）：程序化纹理
   - 底：`Brush.radialGradient(#3A342C → #1A1714)`
   - 划痕：3–5 条 `Path` 贝塞尔，`Ink.Tertiary` 30%，宽度 0.8–1.6dp，按 `wear` 定条数
   - 霉斑/油污：12 个随机小圆（`seed = region.id.hashCode()`，保证同分区稳定），alpha 6–14%
   - **不要用图片资源，全 Canvas**
2. **引出线**：从特写圆到分区行，1dp `Ink.Tertiary` 50%，末端 3dp 圆点。
3. **局部放大圆**：特写圆外圈 `Brand.Warn` 12% 描边，标注 `×3`。

#### P4.D 落影与层次（可选，2 小时）

- 面板底边内侧 `#6B6459` 12% 渐隐带，高 90dp（模拟 AO）。
- 左/右栏 alpha 0.94（若 `AttachmentPanel` 支持；不支持则跳过，别硬改）。

#### P4.E 品牌层（0.5 小时，必做）

> 问题：全套无 logo / 无产品名 / 无署名，路演时评委记不住"镜头验收台"。

- 位置：中窗左上角、内边距 `34.dp` 处，横向 `Row`：
  - **符号**：24dp，Canvas 画"双同心圆 + 缺口"（光圈叶片意象），`Brand.Accent` 描边 1.2dp，缺口朝右下。
  - **文字**：`LENS VERDICT`（10sp，letterSpacing 0.18em，`Ink.Primary`）+ 下一行 `镜头验收台 · v0.6`（9sp，`Ink.Tertiary`）。
- 禁止：位图 logo、外部字体、发光描边。
- 验收：截图任意一角可辨认该符号；`README` 封面复用同一符号。

#### P4.F 动效与强调色收敛（1 小时，必做）

> 现状：全程 `tween` + `FastOutSlowInEasing`，无 spring；三窗同时出现。V7 只有判据没有施工项，此处补上。

1. `zoom`：`animateFloatAsState(..., spring(dampingRatio = 0.7f, stiffness = Spring.StiffnessMediumLow))`。
2. 三窗入场：`alpha 0→1` + z 轴 `-1.55 → 目标 z`，stagger `0 / 80 / 160 ms`，时长 420ms，`FastOutSlowInEasing`；dock 单独延后 240ms 升起。
3. 强调色清点：`grep -n "Brand.Accent"`，只保留 5 处——① 当前选中机型边框 ② 已读确认标记 ③ 剖面内发光 ④ dock 主 CTA ⑤ 品牌符号。
4. 其余原强调色位置（HUD 角标、刻度尺、地面网格、扫描带、呼吸层）改为 `Ink.Tertiary` 8% 或直接删除。

#### P4 验收（§7.2 的量化表）

- [ ] 面板平均亮度 > 90%
- [ ] 中窗可见信息单元 ≥ 8
- [ ] 强调色 `Brand.Accent` 出现 ≤ 5 处
- [ ] 中窗装饰线 = 0（只剩 1 条台面线 + 24 条刻度）
- [ ] 中窗与侧栏高度差 ≤ 2%
- [ ] 镜筒占中窗宽 ≥ 60%
- [ ] 截图 `shots/p4-a.png`（仅材质）、`shots/p4-b.png`（加密度）各一张，**截图前先 `capture camera reset`**
- [ ] 提交 `P4: 视觉 —— 材质/密度/证据视觉`

---

### P5 · 性能（1 天，+2 分，真机体验生死线）

> 现状：中窗 170+ 静态装饰全在每帧重画；`strokes` 无上限。真机 90Hz 下这是必然掉帧。

#### P5.1 `strokes` 上限与降采样（`:203`）

- 上限 **240 点**；超出时按 2:1 均匀抽稀（保留首尾）。
- 相邻点距离 < 30px 时**合并**（不新增点，只延长上一段）。
- `traces` 上限 120 点。
- **不要试图"复用 Path 只 append"**——`finishScrape()` 会 `clear()`，heal 期间点还在缩放，"只 append"这个状态不存在。

#### P5.2 静态层缓存（收益比 P5.1 大 10 倍）

- `drawHoloWorkshop` 用 `Modifier.drawWithCache { onDrawBehind { ... } }`，让 `Brush`/`Path`/`TextMeasurer` 只在 `size` 变化时重建。
- `drawScene` 中镜筒的**静态部分**（管身渐变、端盖椭圆、卡口齿）抽成 `private fun DrawScope.drawLensBody(...)`，通过 `remember(size) { ... }` 缓存其 `Path` 列表；动态部分（剖面光、波纹、高光）单独画。
- 目标：中窗单帧 draw 调用 **≤ 60**（现状 170+）。

#### P5.3 帧时间埋点（可量化验收）

在 `InspectionBench` 加一段仅在 debug 生效的采样：

```kotlin
// 连续 300 帧记录 withFrameNanos 间隔，logcat 打 p50/p95
if (BuildConfig.DEBUG) { /* LaunchedEffect: 采样 -> Log.i("FrameStats", "p50=..p95=..") */ }
```

验收：改造前后各跑一次"自动演示 + 手动刮 5 区"，`p95` 降低 **≥25%**。

#### P5 验收

- [ ] 连续刮同一片 10s 不掉帧（目视 + FrameStats 日志）
- [ ] `p95` 帧时间对比改造前降 ≥25%
- [ ] 无 `GC_FOR_ALLOC` 频繁日志（每帧分配对象 ≤ 6）
- [ ] 提交 `P5: 性能 —— strokes 上限/静态层缓存/帧时间埋点`

---

### P6 · 路演与提交物（2 天，+3 分，**最大一笔无人认领的收入**）

> 路演 10 分，现在 5 分，几乎零投入。这不是"优化"，是"没做"。

#### P6.1 3 分钟脚本（写成 `docs/pitch.md`）

严格 6 段，每段配一句字幕与一个动作：

| 时间 | 画面 | 台词（写在字幕里，不要现场配音） |
|---|---|---|
| 0:00–0:20 | 四块面板悬浮在房间，dock 在下方 | "二手镜头最贵的一课：你没法在买之前发现它磨在哪。" |
| 0:20–0:50 | 选 50mm → 手指刮过卡口 | "刮开不是点开。表层让开，剖面发光——信息从镜头里被揭示，而不是弹窗盖上去。" |
| 0:50–1:30 | 特写：节奏柱跳动 + 音频波形 + 触觉 | "你摸到的不是材质，是数据：90Hz 是卡口公差，320Hz 是镜片精度。磨损越重，脉冲越强。" |
| 1:30–2:10 | 刮到 OIS，出现复查标记 + 磨损特写 | "它自己告诉你哪一处要复查，以及为什么。" |
| 2:10–2:40 | 生成报告 → 导出 → 历史里出现"较上次 +6%" | "报告能带走。下一次复检，它会告诉你这半年多了什么。" |
| 2:40–3:00 | 四机型快速切换 + AI 开发流截图 | "一个人，25 天，Compose for XR + AI 结对。刮擦、触觉、音频、报告，全部在这块屏幕里闭环。" |

#### P6.2 录屏（用 `pico-cli`，不要用 OBS 录编辑器）

```powershell
& $pico capture camera reset
& $pico capture camera move --horizontal 25 --relative    # 轻微环绕，制造纵深
& $pico capture screen --duration 180 --out shots/pitch.mp4   # 具体参数以 --help 为准
```

- 分辨率 ≥1080p，**画面里绝对不能出现 Unity/Android Studio/文件管理器**。
- 分镜录 6 段再剪，不要一镜到底（一镜到底会暴露"等 22s 自动演示"的空档）。
- 封面图：`shots/p4-b.png` 裁成 16:9，加产品名"LENS VERDICT / 镜头验收台"。

#### P6.3 提交物清单

- [ ] GitHub 仓库公开，`git push` 完成，含 commit 历史（证明是真开发不是最后贴代码）
- [ ] `README.md`：一句话定位 / 6 张截图 / 一键运行（3 条命令）/ 数据格式说明 / 五分区触觉-听觉对照表 / 已知限制（无真机验证项诚实列出）
- [ ] `LICENSE`（Apache-2.0）
- [ ] `docs/pitch.md`（脚本）+ `docs/architecture.md`（一页图：输入→状态→三感→报告）
- [ ] `tools/` 下保留冒烟脚本，README 里写"自动化冒烟测试：5 轮 120° 旋转 / 15 次 camera move"
- [ ] 作品封面图（16:9，≤2MB）
- [ ] **录屏最终版** ≤3:00，≤100MB

#### P6 验收

- [ ] 陌生人看 30 秒能说出"这是给二手镜头做验收的"
- [ ] README 里的三条命令能在干净机器上跑通（自己删 `build/` 重试一次）
- [ ] 提交 `P6: 路演物料与开源包装`

---

## 4. 审美与视觉设计标准

### 4.1 设计令牌（直接落盘 `content/StageTheme.kt`）

```kotlin
package com.example.lensinspect.content

import androidx.compose.ui.graphics.Color

/** 文字：暖黑体系，对 #F1ECE4 底对比度约 14:1 */
internal object Ink {
    val Primary   = Color(0xFF1C1A17)
    val Secondary = Color(0xFF6B6459)
    val Tertiary  = Color(0xFF9C9488)
    val OnAccent  = Color(0xFFFFFBF7)
}

/** 卡片：暖白，不用纯白（纯白在 passthrough 环境里会"发光过头"） */
internal object Card {
    val Top     = Color(0xFFFDFBF7)
    val Bottom  = Color(0xFFF2EEE7)
    val Inner   = Color(0xFFF1ECE4)
    val InnerHi = Color(0xFFF9F6F0)
    val Rim     = Color(0xFFFFFFFF)   // 唯一允许的纯白：面板外框
    val Edge    = Color(0xFFE3DBD0)
}

/** 品牌：一个强调色，一个警示色，一个合格色，一个深色 */
internal object Brand {
    val Accent = Color(0xFF9E1B32)   // 深玫红，全屏 ≤5 处
    val Warn   = Color(0xFFAE5416)   // 白底可读的琥珀
    val Pass   = Color(0xFF2C6B4A)   // 合格绿（新增，必须有）
    val Slate  = Color(0xFF14181E)   // 唯一允许的深色：镜筒本体/剖面
}
```

### 4.2 八条硬标准（验收时逐条打勾）

| # | 标准 | 量化判据 | 为什么 |
|---|---|---|---|
| V1 | **明度阶梯** | 背景 3% / 面板 90%+ / 镜筒高光 60% / 主文字 14:1 | 现在的致命问题是 2%–46% 全挤在深蓝灰里，没有焦点 |
| V2 | **强调色 ≤5 处** | 全屏统计 `Brand.Accent` 出现次数 | 13 处 = 没有强调 |
| V3 | **一个巨号数字** | 中窗 `54.sp` 的已读数 | 工业 UI 的视觉锤永远是数字 |
| V4 | **中窗纵向占比 ≥32%** | 镜筒高度 / 面板高度 | 现在 22.5%，上下各空 340/280px |
| V5 | **证据类视觉** | 复查项必须有特写圆 + 引出线 | "◉" 两个字符撑不起"验货"这件事 |
| V6 | **软阴影** | 投影渐变 ≥3 档，无硬边椭圆 | 三层同心硬边椭圆 = 廉价 |
| V7 | **弹性动效** | zoom 用 `spring(dampingRatio=0.7f)`；三窗入场 stagger 0/80/160ms | 高级感 80% 来自曲线，不是颜色 |
| V8 | **零装饰噪音** | 中窗装饰线 = 25（1 台面 + 24 刻度），且 alpha ≤6% | 170 条线是 2020 年概念视频的符号 |

### 4.3 禁止清单（违反即回滚）

- ❌ **不要清理镜筒上的冷色**（`#9BE6FF / #C8E4F5 / #7FE9FF / #D6F8FF`）。那是镜片镀膜与玻璃反光，属于"深色内容区"的正确用法。改成暖色，镜筒立刻变塑料管。
- ❌ 不要加回网格/光环/四角括号/扫描带/暗角。
- ❌ 不要用纯黑 `#000000` 做任何底（passthrough 环境里纯黑像"洞"）。
- ❌ 不要超过三种圆角（`26 / 17 / 14 / 12` 已够，禁止 6dp 以下的小圆角出现在主结构上）。
- ❌ 不要给强调色加发光/描边/阴影（它是颜色，不是特效）。
- ❌ 不要用 emoji 或图标字体做标记（`◉ ● ○` 是当前唯一可接受的字形标记，后续可换程序化圆点）。
- ❌ 不要给面板加玻璃反射/高光扫过（Compose 里做不真，越做越假）。

### 4.4 参考片六条可迁移手法（已实测）

| # | 手法 | 实测值 | 我们的落点 |
|---|---|---|---|
| 1 | 浅底不透明卡片 + 厚白框 | 内区 `#F4F2EF`，白框 12–16px，圆角 28px ≈ 2.6% 面板宽 | `Card.*` + `padding(11.dp)` + `26.dp` |
| 2 | 单一强调色极克制 | 深玫红 `#A5243C`，全片只 1 类元素 | `Brand.Accent = #9E1B32`，≤5 处 |
| 3 | 深色只留给内容 | 全片唯一大面积深色是视频窗 | 镜筒/剖面用 `Brand.Slate` |
| 4 | 三面板弧形、各自倾斜、互相遮挡 | 左倾/中平/右倾 | `±0.68 / ±25°`，中窗前移 `-1.18` |
| 5 | 独立胶囊控制条（不嵌面板） | 横贯主体下方 | `stage_dock` 第四块面板 |
| 6 | 0 条 HUD 装饰线 | 全片没有网格/刻度/括号 | 删 `drawHoloWorkshop` 整段装饰 |

### 4.5 颜色替换对照表（`HomeStage.kt`）

| 位置 | 原值 | 新值 |
|---|---|---|
| `:87` | `Color(0xFF56D6FF)` | `Brand.Accent` |
| `:88` | `Color(0xFFFF9A5C)` | `Brand.Warn` |
| `:89` | `Color(0xFF93A6BE)` | `Ink.Secondary` |
| 12 处 `Color.White` | `Color.White` | `Ink.Primary` |
| `SidePanel` 渐变 | `0xF0182739 / 0xF00B1421 / 0xF0050A12` | `Card.Top → Card.Bottom` |
| 标注条底 | `0xD90F1B29` | `0xF7FBF7F1` |
| 触觉 chip 底 | `0xFF16202E` | `0xFFF1ECE4` |
| 未选中机型卡 | `0xFF111D2B` | `0xFFFBF8F3` |
| 机型卡描边 | `0xFF263548` | `0xFFE3DBD0` |
| 历史条目 / 空态 | `0xFF0E1825` | `0xFFF1ECE4` |
| 报告统计卡 | `0xFF0E1A28` | `0xFFF7F3EC` |
| 结论卡 | `0xFF111E2D` | `0xFFF1ECE4` |
| 按钮禁用底 | `0xFF182230` | `0xFFF1ECE4` |
| 投影 3 层 | `0x59000000 / 0x44000000 / 0x66000000` | `0x24000000 / 0x1C000000 / 0x30000000` |

---

## 5. 实用性与性能要求

### 5.1 证据链四件套（缺一不可）

| 件 | 要求 | 评委怎么验证 |
|---|---|---|
| 持久化 | 杀进程重启历史仍在 | 现场杀一次给他看 |
| 明细 | 每个分区有磨损/公差/拆修/结论 | 展开报告 |
| 对比 | 同机型两次报告能看出差异 | 连续验两次 |
| 导出 | 文件能离开这个应用 | 点导出，看到系统分享或文件路径 |

### 5.2 数据契约（`history.json` v1）

```json
{
  "version": 1,
  "records": [
    {
      "id": "b3f1...",
      "modelKey": "50mm",
      "modelName": "50mm 标准",
      "modelSpec": "标准镜身 · 7 片 6 组",
      "timestamp": 1764000000000,
      "operator": "operator-01",
      "readCount": 5,
      "totalRegions": 5,
      "flaggedCount": 2,
      "verdict": "REVIEW",
      "conclusionText": "建议复查 2 处：卡口螺纹、防抖组件",
      "regions": [
        { "id": "MOUNT", "wear": 78, "toleranceMm": 0.03, "repaired": true,  "read": true, "flagged": true,  "conclusion": "拆修痕迹明显，建议重点复查" },
        { "id": "GLASS", "wear": 12, "toleranceMm": 0.02, "repaired": false, "read": true, "flagged": false, "conclusion": "状态良好" }
      ],
      "wearDeltaFromPrevious": 6,
      "newFlags": ["OIS"]
    }
  ]
}
```

规则：`version` 必须存在；未知字段忽略；新增字段只加不改；解析失败降级为空列表并备份坏文件。

### 5.3 性能预算

| 指标 | 预算 | 测法 |
|---|---|---|
| 中窗 draw op / 帧 | ≤ 60 | 计数 `drawLine/drawCircle/drawPath/drawRect` 调用 |
| 每帧新分配对象 | ≤ 6 | `FrameStats` 日志 + GC 日志 |
| 帧时间 p95 | 改造后降 ≥25% | `withFrameNanos` 采样 300 帧 |
| `strokes` 点数 | ≤ 240 | 代码断言 |
| 历史条数 | ≤ 50 | `HistoryStore` 截断 |
| 冷启动 | < 3s 出首帧 | `am start -W` 的 `TotalTime` |
| APK 体积 | ≤ 40MB | `app-debug.apk` 大小 |

### 5.4 健壮性

- 空态：无历史、无已读、无复查，三种空态各有专门文案（现在只有一种）。
- 异常：`history.json` 损坏不崩；`FileProvider` 无接收方不崩；音频 attach 失败不崩（现状已 `runCatching`，保持）。
- 断网：全离线可用（无网络依赖，保持）。
- 转身/离开面板：`AttachmentPanel` 不可见时不重绘（Compose 自动，但要确认没在旁边起 `while(true)` 循环）。

---

## 6. 执行约束

### 6.1 硬约束（违反即回滚）

| # | 约束 | 原因 |
|---|---|---|
| C1 | **不改 `LensModel` 的几何字段**（`left/right/top/bottom/elementCount`） | 改了镜筒造型与五分区映射全变，刮擦落点全错 |
| C2 | **不改 `RegionId` 枚举与顺序** | 顺序决定五分区从左到右，改了数据全错位 |
| C3 | **不改刮擦/愈合闭环核心逻辑**（`mark/addScrape/finishScrape/heal`） | 这是项目唯一已验证通过的核心，碰了要重测全部 |
| C4 | **不引入新依赖** | 离线构建（`--offline`），加依赖会直接构建失败 |
| C5 | **不做方案 B（真 3D 主体）** | 25 天不够，且无真机验证 |
| C6 | **不在 `update{}` 里写死位姿** | 会覆盖拖拽结果（P3 的根因） |
| C7 | **不删 `tools/` 下的冒烟脚本** | 它们是"AI 驱动开发"的物证，路演要用 |
| C8 | **每批必须能单独编译通过** | 半成品不合入，避免"改到一半全红" |
| C9 | **行号只作索引，编辑一律 `grep` 定位** | 三份历史文档行号互相冲突且已漂移 |
| C10 | **可选条目（R10/R11/R20/R21/R25）未过 Gate 不得开工** | 防止"做一半卡住"拖垮主干 |
| C11 | **可选条目被砍时必须整段移除**，不留 `// TODO` 或未调用函数 | 死代码在路演与开源评审里是减分项 |

### 6.2 每个改动的最小验证循环（照抄）

```powershell
# 1) 编译
$env:JAVA_HOME="D:\JDK"; .\gradlew.bat :app:assembleDebug --offline -q; echo "EXIT=$LASTEXITCODE"
# 2) 装机重启
& $adb -s emulator-5554 install -r app\build\outputs\apk\debug\app-debug.apk
& $adb -s emulator-5554 shell am force-stop com.example.lensinspect
& $adb -s emulator-5554 shell am start -n com.example.lensinspect/.platform.LaunchActivity
# 3) 等自动演示结束（9s + 12s）
Start-Sleep -Seconds 24
# 4) 复位相机再截图（否则会误判布局）
& $pico capture camera reset
& $pico capture screenshot --spatial --size 1920x1080 --out shots\<批次>-<序号>.png
# 5) 查崩溃
& $adb -s emulator-5554 logcat -d | Select-String "FATAL|AndroidRuntime:E|ANR in com.example.lensinspect"
```

### 6.3 五个会重踩的坑（已实测，务必先读）

**坑 1：镜筒 `scale` 有两处独立计算（`:358` 与 `:933`）。**
只改一处 → 手指在这里、剖面在那里。任何放大系数必须两处同乘。

**坑 2：放大镜筒只溢出"设计画布空白边"，镜筒本身安全。**
`CONTENT_ZOOM=1.45` 时 `s = min(1650/1280, 1650/800) × 1.45 = 1.87`，画布宽 `1280×1.87 = 2394 > 1650` 看似溢出，但镜筒横向只占 `320..920`（居中），映射后仍在面板内。**截图里镜筒被裁，是相机太近把整个面板裁了，不是镜筒越界。**

**坑 3：模拟器相机 `z=-0.72` 会让中窗出画。**
实测 `capture camera get` → `position=(0.09,-0.456,-0.72)`。中窗在 `z=-1.18`，距离仅 0.46m，1650 单位宽的面板必然超出视野。**验证布局前必须 `capture camera reset`。**

**坑 4：浅底上原来的投影会发脏。**
`0x59/0x44/0x66` 的 35%/27%/40% 黑，在深底是体积感，在暖白上是污渍。必须降到 `0x24/0x1C/0x30`。

**坑 5：五分区带 `spacedBy(12.dp)` 会把第一格挤出左边界。**
降到 `8.dp`，分区名字号压到 `11.sp`。

### 6.4 提交纪律

```
P0: 地基 —— git/单测/toDesign
P1: 证据链 —— 落盘/明细/复检对比/导出
P2: 三感同拍 —— 绝对时间节拍/节奏柱/波纹/音色
P3: 空间交互 —— 面板可拖/复位/底部 dock/层次
P4: 视觉 —— 材质/密度/证据视觉
P5: 性能 —— strokes 上限/静态层缓存/帧时间埋点
P6: 路演物料与开源包装
```

每批提交后 `git tag v0.{n}`。**P0–P2 未完成前不许开 P4**（否则会出现"画面调到 13.5 分，但仓库没建而失格"）。

---

## 7. 验收标准

### 7.1 分批验收总表

| 批次 | 必过项（任一项不过 = 本批未完成） | 证据 |
|---|---|---|
| P0 | 单测全绿 / git 有提交 / `toDesign` 往返 < 0.5px | 终端输出 |
| P1 | 杀进程历史仍在 / 同机型两条记录有 delta / 导出文件真实存在 / 四机型四种结论 | 截图 ×3 + `history.json` |
| P2 | 节奏柱可闻可见 / 音频有尾音 / 五分区可盲听区分 / 触觉间隔 σ<5ms | 录屏 + logcat |
| P3 | 面板可拖可复位可钳制 / dock 可见 / 四面板完整入画 | 截图 `p3-dock.png` |
| P4 | §7.2 七条量化全过 | 截图 `p4-a/p4-b.png` |
| P5 | p95 降 ≥25% / 长刮不掉帧 / draw op ≤60 | FrameStats 日志 |
| P6 | 仓库公开 / README 三命令可跑 / 录屏 ≤3:00 | GitHub 链接 + mp4 |

> 可选条目（P1.7 / P1.8 / P3.4 / P3.5 / P4.D）**不进本表**，单独验收；被砍时不视为本批未完成（C10/C11）。

### 7.2 视觉量化（P4 专用，逐条打勾）

| # | 指标 | 判据 | 测法 |
|---|---|---|---|
| 1 | 面板平均亮度 | > 90%（现状约 12%） | 截图取面板区域均值 |
| 2 | 镜筒占中窗宽 | ≥ 60%（现状 47%） | 截图量像素 |
| 3 | 强调色数 | `Brand.Accent` ≤ 5 处 | 肉眼 + 代码 grep |
| 4 | 装饰线 | 中窗 25 条（1+24），alpha ≤6% | 代码计数 |
| 5 | 中窗与侧栏高度差 | ≤ 2% | `IntSize` 对比 |
| 6 | 中窗信息单元 | ≥ 8（5 分区 + 巨号数字 + 标注 + 提示） | 截图清点 |
| 7 | 相机前置 | 三窗 + dock 完整入画 | `capture camera reset` 后截图 |

### 7.3 技术量化（全局）

- 冷启动 < 3s；APK ≤ 40MB；无 FATAL/ANR；`history.json` 50 条时读取 < 100ms。
- 切机型：状态清零、不串台、报告按钮正确 disabled。
- 断电模拟：`force-stop` 3 次后历史仍完整。

### 7.4 最终提交物清单

```
□ GitHub 公开仓库（含 P0–P6 提交历史）
□ README.md（定位 / 6 图 / 3 命令 / 数据格式 / 触觉-听觉对照表 / 已知限制）
□ LICENSE（Apache-2.0）
□ docs/pitch.md（3 分钟脚本）
□ docs/architecture.md（一页数据流）
□ 封面图（16:9，≤2MB）
□ 演示视频（≤3:00，≤100MB，1080p+）
□ tools/（冒烟脚本，证明 AI 驱动开发流）
```

### 7.5 评分自检（交前最后一遍）

| 项 | 自问 | 若答"否" |
|---|---|---|
| 创新 | 评委能说出"触觉在编码数据"而不是"有震动"吗？ | 回 P2.2 加可视化 |
| 视觉 | 截图里有没有一处让你自己觉得"这条线多余"？ | 回 P4.A 删 |
| 交互 | 评委伸手抓面板，抓得住吗？ | 回 P3.2 |
| 功能 | 报告能带走吗？能对比吗？ | 回 P1 |
| 完成度 | 陌生人能 3 条命令跑起来吗？ | 回 P6.3 |
| 路演 | 30 秒能讲清"这是什么"吗？ | 回 P6.1 |

### 7.6 评委三问（最终验收透镜）

评委在 5 分钟内只能验证三件事。**任何一项答"否"，对应批次视为未完成**，与分数表无关。

| 评委的问题 | 可观测判据 | 不满足回哪 |
|---|---|---|
| ①「这个交互我没见过」 | 30 秒内必须看到：刮开 → 剖面发光 → 数字变化 → 柱子跳动 | P2.2 / P2.3 / P4.C |
| ②「它看起来不粗糙」 | §7.2 七条量化全过 + 无 FATAL/ANR + 报告能导出 | P4 / P1.5 / P5 |
| ③「我能用自己的话复述」 | 未看过文档的人看完前 20 秒，能说出"给二手镜头做验收的" | P6.1 |

---

## 8. 排期（25 天，留 5 天缓冲）

| 批次 | 内容 | 工期 | 累计分 |
|---|---|---|---|
| P0 | 地基 | 0.5 天 | 66 |
| P1 | 证据链 | 2 天 | 71.5 |
| P2 | 三感同拍 | 2 天 | 75.5 |
| P3 | 空间交互 | 2 天 | 78.5 |
| P4 | 视觉 A+B+C+E+F | 1.5 天（D 可选另计 2h） | 81.5 |
| P5 | 性能 | 1 天 | 83.5 |
| P6 | 路演与提交 | 2 天 | 87.5 |
| — | **合计** | **11 天** | — |
| — | 缓冲（真机借测 / 返工 / 意外） | 14 天 | — |

> 缓冲不是富余，是**必须**：真机借测、录屏重拍、评委视角返工都会吃掉它。任何一批超期 50%，立刻砍该批的"加分项"（P1.7 / P4.D / P3.4），保主干。

**砍单顺序（超期时严格从上往下砍，不得跳砍）**：

1. P3.5 表面命中
2. P3.4 手柄射线抓取
3. P1.8 拆修时间轴
4. P4.D 落影与透明度
5. P1.7 磨损外推
6. P4.C 降级为"只加引出线 + ×3 标注"，不画程序化纹理
7. P5.2 静态层缓存（保留 P5.1 的 strokes 上限）

**不可砍的主干**（砍任何一条都低于 80 分）：P0 全部、P1.1–P1.6、P2.1–P2.3、P3.2–P3.3、P4.A–P4.B、P5.1、P6 全部。

---

## 9. 附录

### 9.1 一句话交接（给下一轮 AI 或未来的自己）

> 这个项目的护城河不是"3D 展示"，是**"刮开即读取"这个动作本身携带数据**。所有改动都必须让这件事更可信、更可见、更可带走。任何让它更像"详情页"的改动，都是退步。

### 9.2 关键设计决策（写进 `HANDOFF.md` 决策记录）

| 决策 | 内容 | 理由 |
|---|---|---|
| 视觉路线 | 暖白卡片（非深色玻璃） | 参考片实测证明浅底更高级；深色是早期误判 |
| 触觉-听觉 | 保留 ×4 映射，文档化 | 90Hz 直接当音频基频多数扬声器听不见 |
| 三感同步 | 同拍点，不同频率 | 1.28kHz 与 320Hz 物理上不能同频，但能同拍 |
| 面板交互 | 自写位姿状态 + 拖拽条 | SDK 无内建拖拽（`AttachmentPanelBuilder` 仅 3 参数） |
| 24mm | 保留全合格，加绿色 PASS 态 | 证明报告系统能表达"合格"，不是没写完 |
| 3D | 不升级方案 B | 25 天 + 无真机，ROI 不够 |

### 9.3 需求回溯（每条改动对应哪个原始诉求）

| 原始诉求 | 落点 |
|---|---|
| "画面不够高级、有点廉价" | P4 材质换血 + 删 170 条装饰线 |
| "鼠标刮擦相比真实手势缺灵魂" | P3.2 面板可拖 + P2 三感同拍（补的是"响应感"不是"手势"） |
| "技术底层能弥补多少美术短板" | P2 让技术**可见**——不可见的技术不得分 |
| "3 个 10 分钟急救妙招" | P4.A（2h）+ P4.B（3h）+ P4.C（半天），已合并为 P4 |
| "利用 harness 做出 unitymr 效果" | 已判定不可行（真实 MR 实拍），改述为"复刻影调/层次"→ P4 |
| "做成 spatialsdk 的效果与丰富度" | P4（效果 85%）+ P1/P4.B（丰富度靠数据单元，不靠线条） |
| "商品即信息、触碰即揭示" | 已是产品内核；P4.C 磨损特写是它的视觉证据 |
| "四个反向思路" | 只采纳"商品即界面"的深化；时间轴取 P1.7 的轻量版（磨损外推） |

---

**文档结束。执行从 §0.2 那条命令开始。**
