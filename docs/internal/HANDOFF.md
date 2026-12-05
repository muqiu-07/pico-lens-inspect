# HANDOFF — AI 镜头验收台（PICO Space Program 2026）

> 新任务启动方式：把这句发给助手——
> **「读 pico-lens-inspect/docs/internal/HANDOFF.md，按第 12 节继续。」**（3D 方案已定 A，无需再选）
> 本文档是开发过程手册（内部向），对外交付以仓库根目录 `README.md` 与 `SUBMISSION.md` 为准。
> **最近核对：2026-12-05，已对照源码与模拟器实跑验证（P0–P6 收尾批次）。**
>
> **证据文件位置**：文中所有 `shots/xxx.png`、`shots/xxx.mp4` 都在工作机本地，`shots/` 与 `submit/` 均已写入 `.gitignore`（仓库体积考虑），**不随仓库分发**。对外可用的 6 张证据图与 43 秒录屏已压缩归档进 `docs/figures/` 与 `docs/demo.mp4`。换机器复现时，截图需按本文档记录的步骤重新抓取。

---

## 1. 项目定位

- 产品名：**AI 镜头验收台**（包名 `com.example.lensinspect`）
- 赛道：PICO Space Program 2026 · **最佳 PICO Spatial 空间应用**（¥60,000 + 每组 1 台 PICO Space Pro）
- 一句话：在空间里用「刮擦揭示 + 触觉编码 + 空间音频」验一只二手镜头，输出验收报告
- 差异化：把镜头内部「磨损 / 公差 / 拆修史」编码成可触摸的脉冲节奏（基频=精度等级，强度=磨损，跳拍=拆修史）
- 目标分数：**90+**（当前 62–68，一周计划后 82–86）

## 2. 赛事硬信息

| 节点 | 时间 |
|---|---|
| 报名 | 2026-10-29 起 |
| 作品提交开放 | 2026-11-25 |
| **提交截止（版本锁定）** | **2026-12-19 09:00** |
| 初筛 | 12-19 ~ 12-23 |
| 决赛名单公布 | 12-24 |
| 线下真机调试 | 北京/上海/广州字节工区，时间待公布 |
| 决赛路演 | 12-26 北京大钟寺 F3 |

提交要求：
- **必须关联 GitHub 仓库**（私有库需向 PICO 分享 Deploy Key）
- 评分：创新 25 / 界面视觉 15 / 交互体验 15 / 功能设计 25 / 完成度 10 / 路演 10
- 交互体验明文要求：**支持多窗口**、运用 3D 内容 / 空间交互 / 空间音频 / MR、手柄手势自然
- 完成度：**开源、可被二次开发有额外加分**

## 3. 技术栈与代码地图

- Kotlin 2.1.20 + Compose + PICO Spatial SDK 6.2.8（BOM）
- 依赖：`spatial.core` / `spatial.foundation` / `spatial.ui.{platform,foundation,design,sense,tracking}`
- 仓库源：`https://artifact.bytedance.com/repository/Volcengine`（已配在 `settings.gradle.kts`）
- **项目没有 git 仓库**（`git status` 报 not a git repository）→ 提交前必须初始化并推 GitHub

关键文件：
- `app/src/main/java/com/example/lensinspect/content/HomeStage.kt` — 三窗口入口 + 共享状态 + 验货台绘制
  - `HomeStage()`：创建 3 个 AttachmentPanel，持有选中机型 / 覆盖率 / 报告 / 验货历史
  - `ModelLibraryPanel()` 左窗、`InspectionBench()` 中窗、`InspectionReportPanel()` 右窗、`SidePanel()` 侧栏壳
- `content/InspectionRecordV2.kt` — 报告记录 schema v2（含时间戳/分区明细/verdict/结论句）+ `verdictOf()`/`conclusionOf()`/`projectWear()` 纯函数
- `content/HistoryStore.kt` — `history.json` 落盘（org.json，无新依赖）、损坏备份降级、50 条上限、`StateFlow` 暴露
- `content/ReportExport.kt` — 生成 `filesDir/reports/inspection-*.txt/.json`，FileProvider + `ACTION_SEND_MULTIPLE`，无接收方降级返回目录
- `app/src/main/res/xml/file_paths.xml` + `AndroidManifest.xml` 的 FileProvider 声明
- `app/src/main/java/com/example/lensinspect/content/LensSpec.kt` — 数据模型与触觉参数
- `run-emulator.ps1` — 启动模拟器 + 安装 APK + 拉起应用（后台常驻）

`HomeStage.kt` 关键位置（2026-11-23 实测行号，编辑后以函数名为准）：
| 行号 | 内容 |
|---|---|
| 72 | `READ_THRESHOLD = 0.22f` |
| 82 `HomeStage()` | 3 个 AttachmentPanel + `initial`/`update` 双写位姿：左 (-0.64, 1.35, -1.30, yaw 22°)、中 (0, 1.35, -1.25)、右 (0.64, 1.35, -1.30, yaw -22°)，面板 680×1650 / 1650×1210 / 680×1650 |
| 96 `generateReport()` | 生成 `InspectionRecordV2`（verdict/结论句/分区明细/`wearDeltaFromPrevious`/`newFlags`）→ `HistoryStore.add()` 落盘；不再覆盖同机型旧记录 |
| 163 `InspectionBench()` | 中窗全部交互状态（yaw/pitch/scraping/cells/traces/locked/heal/pulse/zoom） |
| 188 `LaunchedEffect(model.key)` | 切机型整体清空（含 yaw/pitch 归零、heal 归 1） |
| 202 `mark()` / 222 `addScrape()` | 14px 网格哈希累积覆盖率；垂直方向吸附进 skin 带 + 采样点间 5px 插值补点 |
| 239 `finishScrape()` | 愈合 420ms，每 4 个笔画点留 1 个 trace |
| 251 `runDemo()` / 275 | 启动 9s 后自动刮 GLASS，持续 12s |
| 333 `toDesign()` | **逆向还原 3D 变换**：先按 -pitch 绕镜筒中心旋转，再除以 `abs(cos(yaw))` 水平压缩 → 旋转后刮擦仍能对准镜筒 |
| 347 `detectDragGestures` | 命中带容差（x ±8、y ±18）→ 刮擦；**框外拖拽 `locked = null`**；`onDrag` 非刮擦时 yaw 累加 0.30/px、pitch 0.10/px |
| 365–366 | **yaw 已支持 360° 环绕**（`%360` 归一到 ±180），pitch 钳制 ±22° |
| 417–456 | 细节卡：`locked ?: lastRead`，点击切换锁定，`zoom` 1.35；紧凑横条位于 TopCenter +104dp |
| 458–517 | 触觉校准三 chips（原厂/轻磨损/拆修），直发 4 次脉冲 |
| 523 `SidePanel()` | 侧栏统一壳：22dp 圆角 + 三段垂直渐变 + 高光/暗收/光条/描边 |
| ~604 `ModelLibraryPanel()` | 左窗：机型卡 + 验货历史（空态文案） |
| ~727 `InspectionReportPanel()` | 右窗：已读分区/重点复查/光学件/机械件分类清单 + 生成报告按钮 |
| ~880 `drawScene()` | 场景绘制：端盖椭圆、金属渐变、剖面、全息网格、多层投影、环境光晕、台面反射 |

## 4. 数据模型（LensSpec.kt，勿随意改结构）

`RegionId`：MOUNT 卡口螺纹 / GLASS 镜片组 / APERTURE 光圈叶片 / AF_MOTOR 对焦马达 / OIS 防抖组件
`RegionCategory`：GLASS+APERTURE → 光学件；其余 → 机械件（**分类统计已实现**，见 414 行）
`flagged = wear >= 65 || repaired`

| key | 名称 | 元素数 | wearProfile [M,G,A,F,O] | 拆修 | flagged 分区 |
|---|---|---|---|---|---|
| 24mm | 24mm 广角 | 5 | 34,10,26,18,30 | 无 | **无** |
| 50mm | 50mm 标准 | 4 | 78,12,38,22,68 | MOUNT | MOUNT、OIS(68) |
| 85mm | 85mm 人像 | 5 | 22,30,48,36,20 | OIS | OIS |
| 100mm | 100mm 微距 | 6 | 12,6,70,52,24 | 无 | APERTURE |

设计坐标系 `1280 × 800`；每款 5 个分区均分 `skinLeft..skinRight`。
触觉：`hapticPattern()` = level(90+wear*1.5) / freq(90~320Hz) / interval(1000/rate) / skipEvery=3（有拆修）

**注意：24mm 没有任何 flagged 分区，无法产生「◉ 复查」。这是数据覆盖缺口，不是 bug。**

## 5. 已实现功能

- 三窗口：左机型/历史、中验货台、右分类报告（680×1650 / 1650×1210 / 680×1650，弧形排布；可见间隙约为原版一半）
- 深色玻璃拟态：上缘泛白高光、底部暗收、强调光条、青色描边；中窗多层投影 + 环境光晕 + 镜筒高光/边光/端盖金属环
- 4 款机型切换，每款几何/磨损/触觉参数不同
- 刮擦揭示：`cells` 哈希累积覆盖率 → 剖面发光绘制
- 愈合：松手后 `Animatable` 420ms 归一，痕迹转 `traces` 淡影
- 已读计数 + 按类别（光学件/机械件）分组清单
- 复查标记（◉）+ 验收报告生成 + 验货历史归档
- **报告 schema v2 + 落盘（P1）**：`history.json`（org.json，50 条上限，损坏自动备份为 `history.corrupt.<ts>.json` 并空启动）；记录含时间戳/操作员/分区明细/`verdict`/结论句/与上次对比；`force-stop` 后历史仍在
- **左栏历史按机型分组**：`50mm 标准 2 次` 这种分组头，单组展开显示最近 3 条；每条带变化标记（`首次验货` / `较上次 +N% 磨损` / `新增复查 X` / `与上次持平`）
- **右栏结论卡**：`PASS` 绿底 `初检通过`、`REVIEW` 警示色 `建议复查`、`INCOMPLETE` 灰 `未完成检验`；结论句 + 最多 5 行分区明细（名称 · 磨损 · 公差 · 状态）+ 复检对比条 + 5k/20k 快门三档外推
- **报告导出**：`files/reports/inspection-<model>-<时间>.txt/.json`，FileProvider + `ACTION_SEND_MULTIPLE`；无接收方/无 Activity 时降级 Toast 出目录
- 信息卡锁定 + 放大（zoom 1.35）+ 框外拖拽解锁
- **镜筒 360° 水平旋转 + 俯仰 ±22°**，且 `toDesign()` 做逆变换，旋转后刮擦落点仍准确
- 触觉三种校准模式（原厂/轻磨损/拆修），`Haptic` 直发
- 自动演示：进入某机型 9s 后连续刮完 5 个分区（MOUNT→GLASS→APERTURE→AF_MOTOR→OIS，约 3s 跑完）；刮擦时整个背景以 4.4s 一轮、`FastOutSlowInEasing` 缓慢呼吸，冷色提亮 alpha 仅 1.5%~4.0%；扫描带固定（预览 `shots/pulse-soft.mp4`）
- 空间刮擦音频：单对象音源 + 48kHz 单声道 INT16 实时 PCM；复用分区频率、磨损、拆修参数合成不同音色，音源按分区中心横移；切换分区不重建播放器，松手后包络平滑衰减，流保留复用
- **三感同拍（P2）**：`BeatClock` 以 `t0 + n*intervalMs` 绝对时间对齐；触觉循环用 `advanceTo()` 计算下一拍，不用 `delay(interval)` 累加；节奏柱与剖面波纹读同一个 `fraction()`
- **节奏柱**：基准高度=磨损归一化（`0.35 + wear/100*0.65`），每拍统一冲到满格再按 `exp(-6*fraction)` 衰减；颜色三态（待检灰/已读青/复查橙）
- **剖面孔洞波纹**：已读分区在 `clipPath` 外画一圈 `r = 30 + 6*fraction` 设计 px、`alpha = (1-fraction)*0.5` 的扩散环，`scraping == false` 时不画
- **音频**：起音 8ms / 释放 240ms 非对称包络；松手追加 250ms、τ≈320ms、≤10% 振幅振铃尾音；五分区各两段手写 RBJ biquad 带通共振峰（MOUNT 1.8/3.2k、GLASS 4.0/6.0k、APERTURE 2.4/4.8k、AF_MOTOR 900/1.6k+7Hz AM、OIS 600/1.2k+5Hz AM）
- **×4 听感映射文档化**：README、导出 txt 报告底部对照表、右栏结论卡底部一行提示；代码常数未改
- **面板位姿状态化（P3）**：`PanelPose` + `movedBy()` 纯函数（按 yaw 分解 right 向量、0.42mm/px、x/y/z 钳制）；三窗与 dock 共用一份 `panelPoses` 状态
- **拖拽条 / 复位**：每块面板顶部 56dp 拖拽条（拖动改世界位姿）+ 双击复位；`requestDisallowInterceptTouchEvent` 防止手势被外层吞掉
- **stage_dock 第四面板**：1650×240，已读 n/5 + 五分区圆点 + 五段进度条 + 44dp「生成验收报告」CTA；dock 实体晚于 `initial` 注册，用 3s 重试循环补挂
- **位姿真源更新**：侧栏 ±0.68 / yaw ±25°，中窗 z=-1.18；dock 实测需 y=1.10 / z=-1.00（规划 0.92 / -1.06 在方形视口下被底边裁切）

## 6. 已验证结论（模拟器 emulator-5554）

> ⚠️ 下表 5 项是在**旧单面板 UI** 上验证的（2026-11-22）。三窗口重构后交互代码路径未变（同一 `InspectionBench`），结论大概率仍成立，但**需要在新 UI 上重测一次**才算数。

| 检验项 | 结果 | 现象 |
|---|---|---|
| 24mm 刮擦 4 个分区 | 通过 | 已读 4/5，复查 0（24mm 无 flagged，符合预期） |
| 切 100mm 状态重置 | 通过 | 全部 ○ 待检，已读 0/5 |
| 100mm 刮 APERTURE 出复查 | 通过 | 已读 5/5，复查 1，清单显示「◉ 复查 光圈叶片」，结论按钮启用 |
| 切回 24mm 清空 + 不串台 | 通过 | 已读 0/5，复查 0，100mm 的复查未泄漏 |
| 状态归属 | 已确认 | 状态**不在** LensModel 实例上，而在 `HomeStage`/`InspectionBench` 的 `remember` 里；`LaunchedEffect(model.key)` 切换时整体清空；切回复用同一不可变实例但拿到全新空状态 |

**2026-11-23 新 UI 实跑确认**（构建 EXIT=0，APK 34.3MB，安装 Success）：
- 三窗口同时存在于空间，语义树 44 节点：左 window4「01 / LENS LIBRARY + 验货历史 0 条」、中 window11「02 / 验货台 · 已读 1/5」、右 window7「03 / INSPECTION REPORT · 光学件 1/2 · 机械件 0/3」
- 当前复核截图：`shots/three-window-final-soft.png`（早期 `verify-3panel.png` 已不存在）
- **曾发现 2 个视觉问题，现已处理**：①左窗出画与相机漂移到近景位姿有关，默认 `(0,0,0)` 下三窗完整；②镜筒已压暗基底与高光，并加强横向明暗分区和端盖阴影（最终截图 `shots/three-window-final-soft.png`）

**2026-11-23 空间音频运行回归**（`:app:assembleDebug` 成功，安装 Success，应用 PID 4716）：
- `HomeStage.kt` 内 `SpatialScrapeAudio`：一个 `ObjectAudioComponent` 对象音源 + 48kHz / mono / INT16 PCM 流；分区切换只更新 Transform 与合成参数，不重建播放器；`stop()` 清除 audible，PCM 包络平滑衰减，流保留复用；退出时关闭控制器
- 完整日志链路：`audio stream attached, controller=true` → GLASS `wasPlaying=false, playing=true` → 音频线程 `pcm callback frames=6924, audible=true, envelope=0.99975413` → `stop`。控制器创建、显式播放、PCM 回调与停止路径均实际执行
- 手动刮擦覆盖五区并核对参数：MOUNT 90Hz / wear 78 / x=-0.256m；GLASS 320 / 12 / -0.128m；APERTURE 260 / 38 / 0m；AF_MOTOR 200 / 22 / +0.128m；OIS 150 / 62 / +0.256m。映射为 `(progress - 0.5) * 0.64m`，五个分区中心的实测声像跨度为 0.512m
- 同轮三窗回归：已读 5/5、光学件 2/2、机械件 3/3、重点复查 1（50mm MOUNT）；验收报告生成、左栏历史 1 条；无 FATAL / ANR。默认相机 `(0,0,0)` 截图：`shots/spatial-audio-final.png`
- **验证边界**：以上证明模拟器内 SDK 调用、显式播放状态、PCM 回调、分区参数和交互闭环，不等于已经听到声音；左右定位、音色辨识度、音量/底噪与真实触觉仍需 PICO 真机听测/触测

**2026-11-24 三窗口状态重测（app PID 68712）**
- 为绕开 host SendInput 坐标漂移，将 `runDemo()` 扩成连续刮 5 个分区（MOUNT → GLASS → APERTURE → AF_MOTOR → OIS），并把触发条件从 `LaunchedEffect(Unit)` 改为 `LaunchedEffect(model.key)`；每机型首次进入自动跑完，不再依赖手动鼠标
- **4 机型完整跑通**：50mm 已读 5/5 / 复查 2；24mm 5/5 / 1；100mm 5/5 / 1；85mm 5/5 / 1；切回 50mm 再次 auto demo 5/5
- **历史累积**：每机型 generateReport 后左栏历史 +1，跨镜头切换保留 4 条；与 `generateReport` 里 `history.removeAll { it.modelKey == model.key }; history.add(0, ...)` 的去重逻辑吻合
- **切镜头清零**：`LaunchedEffect(model.key)` 清空 `coverage`、`strokes`、`traces`、`cells`；切回 50mm 已读 0/5 → auto demo 重跑 → 5/5；未读镜头报告按钮 disabled
- **愈合行为**：auto demo 结束 `finishScrape()` → `strokes.clear()` + `heal.snapTo(1f)` 回弹动画，视觉轨迹消失但 coverage 状态不回退
- **相机旋转压测**：`pico-cli capture camera move --horizontal ±60/±120 --relative` 5 轮（+60→+60→-120，共 5×3=15 次 move），全部 `tool_status=SUCCESS`；最终 `camera get` 为 `position=[0,0,0]`、`rotation=[1,0,0,0]`，APP 存活（PID 68712），READ=5/5、HISTORY=4、无 `AndroidRuntime:E` 命中 app PID

**2026-11-24 P1 证据链（模拟器实跑，`TEST_EXIT=0` / `BUILD_EXIT=0`）**
- 单测：`InspectionRecordTest` 8 例全过（verdict 三分支、单/多点结论、PASS 文案、外推单调与封顶、明细行格式）
- **四机型四种结论**（截图）：`shots/p1-report-24mm-pass.png`（绿底 `初检通过`）、`shots/p1-report-50mm-v2.png`（`建议复查 2 处：卡口螺纹、防抖组件`）、`shots/p1-report-85mm-v2.png`（单点 `建议复查 防抖组件：拆修痕迹明显`）、`shots/p1-report-100mm-delta.png`（`建议复查 光圈叶片：磨损偏高` + 复检对比 `12% → 70%（+58）`）
- **右栏布局**：结论卡 + 5 行明细 + 复检对比条 + 三档外推 + 底部「导出报告 / 更新报告」全部可见（裁剪图 `shots/p1-report-100mm-zoom.png`）
- **`force-stop` 后历史仍在**：`run-as ... cat files/history.json` 显示 8 条（4 机型、含 3 条 100mm 复检链），重启后左栏分组数与 JSON 一致
- **变化标记**：100mm 第二次全读相对前一条部分记录显示 `新增复查 光圈叶片`；对比条 `+58`；负数/持平分支在 JSON 里分别出现（`-58`、`0`）
- **导出真实落盘**：`files/reports/inspection-50mm-20261124-184447.txt/.json`；txt 内容含结论、5 行明细、外推；模拟器无接收方 → 降级返回目录（Toast 路径）
- **布局实测结论（重要）**：`AttachmentPanel` 680×1650 的布局画布在模拟器上只有约 1080px 高会被真正绘制，`weight(1f)`/底部对齐会把按钮推到 1531px 从而完全不可见；右栏必须「内容在前、按钮紧跟内容」，不要用 weight 顶底
- 过程中模拟器 spatial runtime 一度卡死（`SPR-Client_Disconnected reason=4`，应用 4s 内被结束，无 Java/原生崩溃日志）；`adb reboot` 后恢复正常，**不是应用代码问题**

**2026-11-26 P2 三感同拍（模拟器实跑，`TEST_EXIT=0` / `BUILD_EXIT=0`）**
- 单测：`BeatClockTest` 5 例全过（相位 0..1、起点前为 0、`beatAt` 绝对时间、`advanceTo` 跳拍不补发、迟 3ms 下 20 拍不漂移）
- 触觉间隔：干净日志 85 拍；OIS 稳定段 17 个连续间隔 mean 200.18ms、**σ=1.04ms**（要求 <5ms）→ `shots/p2-haptic-clean.log`；早前 29 个间隔 σ=0.85ms → `shots/p2-haptic.log`
- 节奏柱：同一轮 10 张连拍中 `p2-burst-3.png` 五柱同时冲高（34~38px），其余帧回落到 12~28px；静止高度按磨损排序 28/12/18/15/25px（78%>68%>38%>22%>12%）；三态颜色可见（橙/青/青/青/橙）→ `shots/p2-bars-peak.png`、`shots/p2-bars-peak-zoom.png`
- 剖面波纹：`shots/p2-ripple-zoom.png`；孔洞本身由大量半径 30 的重叠圆构成，`+6px` 扩散环与孔缘混在一起，单帧不易单独分辨（实现符合规格，视觉显著性偏弱）
- 音频：logcat 确认 5 个分区 `start` 均 `source=true, controller=true`，OIS 段持续 11s 后 `stop`；振铃尾音由 `stop` 后 250ms/τ≈320ms 的 PCM 包络生成，**未做录音盲听**
- 导出报告含对照表：`files/reports/inspection-50mm-20261126-102332.txt`（底部五行听感映射）
- 右栏结论卡底部新增一行映射提示，`导出报告 / 更新报告` 按钮仍完整可见 → `shots/p2-report-zoom.png`

**2026-11-26 P3 面板位姿 + dock（模拟器实跑，`TEST_EXIT=0` / `BUILD_EXIT=0`）**
- 单测：31 例全过，新增 `PanelPoseTest` 5 例（水平/垂直拖动方向、yaw 25° 的 x/z 分解、边界钳制、默认位姿合法）
- 布局截图：`shots/p3-dock.png`（2160×2158 方形视口）四块面板完整入画，dock 显示「已读 5/5 + 五圆点 + 五段进度 + 生成验收报告」
- dock 接入：`initial` 时第 4 块实体已存在，但 TransformComponent 需延迟生效；用 150ms×20 次重试补挂并复设位姿
- ~~**拖动 / 双击复位 / 边界截图未取得**~~ → **2026-12-05 已取得**：改用应用内「位姿演示」自动执行拖动→钳制→复位，文件为 `shots/p3-drag.png` / `p3-clamp.png` / `p3-reset.png`（md5 互异，已复制进 `submit/02~04`）。早期「SendInput 被当作相机操作」的判断只对了一半，真因是 `adb` 注入触摸不进 Spatial 3D 面板（见 §已知问题 16）
- P3.4 手柄射线抓取：`pico-cli` 无手柄模拟命令，Gate 未过 → 跳过（不留半成品代码）；P3.5 依赖 P3.4，未开工

**2026-12-05 P4 视觉重构（浅色卡纸体系，`BUILD_EXIT=0`）**

> 决策变更：§8 原定「保留深色」，在看到参考视频后改为**浅色卡纸 + 酒红单强调色**。理由见 §9 观察 2：视频质感来自「统一材质 + 单一强调色 + 大留白高对比排版」，深色玻璃拟态反而丢失了这种「学习/展示」气质。

- 新增 `content/StageTheme.kt` 四组令牌：`Ink`（4 级文字） / `Card`（6 级卡面） / `Brand`（Accent 酒红 `#9E1B32`、Warn、Pass、Slate） / `StageBg`（3 级环境底）。`HomeStage.kt` 顶部旧硬编码色全部替换为令牌引用（29 处定向替换，29/29 命中）
- `SidePanel` 重写为「白色 1dp 外缘 + 暖白渐变内卡」双层结构（外 26dp / 内 17dp 圆角），顶部加一道白色高光渐变线 → 卡纸厚度感
- `drawHoloWorkshop` 整体重写：暖色三段渐变底 + **单条**甲板线（`h*0.735f`）+ 24 根 ≤6% alpha 刻度；删除网格、同心圆、四角框、扫描线、暗角（原深色科幻元素在浅底上变成脏点）
- 新增 `WearMacro(region)`：60dp 程序化磨损特写圆，径向金属渐变 `#5A5044→#2A241E`、12 个种子化锈斑、3~5 条贝塞尔划痕（alpha 0.55）。这是「证据可视化」——让评委不看数字也能判断磨损程度
- 新增 `LensMark(tint)`：Canvas 双同心圆 + 开口，取光圈叶片意象，用作左栏机型卡的统一符号
- 新增 `foldLines(text, perLine)`：**关键修复**——pico 的 `Text` 不做自动换行，所有长文案必须手动分块，否则直接溢出面板右缘
- 五分区检验条替换原「一行说明文字」：每格 = 分区名 + 右侧百分比，`weight(1f)` 而非 `SpaceBetween`（后者在窄格里会把百分比挤到格子外）
- 右栏大数字 `54.sp` 已读数 + `20.sp` `/ 5`，三态配色（Pass 绿 / Warn 橙 / 未读灰）
- 历史列表收敛为 `groupKeys.take(2)` / `records.take(2)`，默认 `expandedKey = null`（配合 §7.11 的画布裁切问题）
- 标注条 `padding(top)` 104dp → 152dp，避让新增的检验条
- 复核截图：`shots/light-v5.png`（2160×2158 方形）

**2026-12-05 验收助手（新功能，`BUILD_EXIT=0`）**
- `RightPanelHost` 在右栏内切换「验收报告 / 验收助手」两态；`InspectionReportPanel` 顶部加入口条
- `AssistantPanel`：3 条预设问题，答案**全部由本地状态推导**（`model` + `coverage` + `lastRecord`），无网络、无模型调用 —— 镜头磨损常识写死在规则里，问「这台能收吗」答当前覆盖率与最差分区，问「为什么复查」答 `verdictOf` 的判定依据
- 价值：把「功能设计 25 分」里的「业务理解」显性化 —— 不只是给数据，还给结论和下一步动作。答案文本全部走 `foldLines`
- 复核截图：`shots/ai-panel3.png`

**2026-12-05 P5 性能埋点（`BUILD_EXIT=0`）**
- `FrameStats` 探针：连续采样 900 帧，落 logcat `p50` / `p95`
- 实测：**`p50=16.67ms p95=33.33ms n=900`** —— p50 正好卡 60fps 单帧预算（16.67ms），p95 落在两帧（33.33ms），即偶发掉一帧但无持续卡顿
- `zoom` 动画 `tween(320)` → `spring(dampingRatio = 0.7f, stiffness = StiffnessMediumLow)`，刮擦放大改为有惯性的物理曲线
- 笔迹上限：`MAX_STROKES = 240` / `MAX_TRACES = 120`，`markAt` 里 6px 去重 + 满额时 2:1 保留首末点（防止长时间刮擦把 `strokes` 撑爆导致重组抖动）

**2026-12-05 P3 截图缺失的根因（重要：推翻 §7.16 的原判断）**
- §7.16 原写「模拟器窗口被宿主遮挡，SendInput 把拖动当相机操作」——**这个判断是错的**
- 复核方法：在拖动条 `pointerInput` 的 down / dragStart 两处、以及验货台 `detectDragGestures` 的 onDragStart 处植入 `Log.d("P3DBG", ...)`，构建安装后对**已确认可见**的面板注入 3 次 `adb input swipe` → **三条探针日志全部为 0 条**
- 结论：**adb 注入的触摸事件根本不进入 Spatial 3D 面板**。Spatial 面板走的是独立输入通道（手柄射线 / 空间指针），与 Android 的 `InputDispatcher` 常规触摸分发不是同一条路
- 附带纠正：早前「注入后 yaw 变了」的观察，实际是应用自身的 auto demo 在转镜筒，与注入无关
- 探针已 `git checkout --` 回滚，不留调试代码
- 因此 **P3 拖动/复位/边界三张截图在纯自动化下不可得**，需要：(a) 人工在模拟器窗口里真拖，或 (b) 在应用内加一个「位姿演示」开关，让它自己按拖 → 复位 → 越界钳制的顺序走一遍并停顿，再用 `adb screencap` 抓图。方案 (b) 与已有 `runDemo()` 同构，是当前唯一可自动化的路径

**2026-12-05 P3 位姿演示 + 钳制修正（`TEST_EXIT=0` 32 例 / `BUILD_EXIT=0`）**
- 新增「位姿演示」：dock 右侧一颗按钮（无障碍名 `位姿演示`），触发后右栏自动走 `跟手拖动 56 帧 → 继续下拖 60 帧撞 y=1.08 → 停留 2s → 26 帧平滑归位`，总时长约 4.7s；`poseDemoRunning` 期间按钮显示「演示中…」并禁用，防重入
- **为什么是竖直方向**：横向视场实测只有 ±35.4°，右栏中心在默认位姿已占 23.6°，自身视角宽约 8.4°，一往右拖就贴边；竖直方向有 0.30m 余量，位移 12° 清晰可见且始终完整入画
- 自动演示接入：`InspectionBench` 新增 `onAutoDemoEnd` 回调，`runDemo()` 在 `finishScrape()` 之后调用 → 首启无人操作也会「刮完 5 区 → 位姿演示」。实测时间线：启动后约 **+30s** 出现 `演示中…`（`pico-cli interact query` 轮询到节点文本变化确认）
- 证据截图三张（md5 互异，均为 2160×2158 方形）：`shots/p3-drag.png`（拖动中，dock 显示「演示中…」）、`shots/p3-clamp.png`（撞 y 下界，右栏明显低于左栏且完整入画）、`shots/p3-reset.png`（归位）
- **顺带修掉一个真 bug**：钳制上限 x=±1.05 是早期估的。实测反推：默认右栏中心偏移 267/800px ↔ `atan(0.62/1.42)=23.6°`，即 1°≈11.3px，画面半宽 400px ↔ 半视场 35.4°；右栏视角宽 8.4°，中心角必须 ≤27° 才不贴边 → x ≤ 1.42·tan27° ≈ 0.72。故收紧为 **x∈[-0.70,0.70] / y∈[1.08,1.72] / z∈[-1.52,-1.02]**（原 ±1.05 时近角压到 40° 以上，表现正是「拖到边界＝拖出视野」）
- 单测同步：`PanelPoseTest` 5 → 6 例，新增「带 yaw 的面板拖到边界后深度也被钳制」（yaw=-24 右拖时 z 会向观察者增，必须独立钳制，否则越拖越近）；全仓 **32 例全过**
- **重要环境陷阱（推翻了之前一次误判）**：这台模拟器把 `Log.d` 全量过滤掉了 —— 之前 P3 探针「0 条日志」的结论，很可能部分是日志级别造成的假阴性（不过「注入触摸不进 3D 面板」这个结论另有画面证据支撑，仍成立）。要探针就**必须用 `Log.e`**：改成 `Log.e("POSEDEMO", …)` 后立刻看到 `auto demo end -> invoke callback` → `runPoseDemo called, running=false`，证明跨 composable 回调整条链路是通的
- 其它已确认的注入能力边界：`pvrtracking_inject inject-controller <left> <right>` 只能注入位姿、**不能注入扳机**；`pico-cli interact perform` 只能走无障碍 click（无 drag / doubleTap 动作）。因此**位姿演示是当前唯一可自动化的拖拽证据路径**
- 环境结论两条：① `pico-cli capture record` 用 shell 的 `&` 后台化会留下坏状态（`pull` 失败 + `VSYNC restoration failed`），必须用任务托管的后台，或前台跑完；② 录屏期间 `interact perform` 会无输出返回 exit 1 —— 先录后点 / 先点后抓都行，两者并行不行
- 每次 `adb reboot` 后需重新 `pvrtracking_inject enable` + `inject-hmd 1 0 0 0 0 0.05 0`；默认头姿是 x=-0.129，会让构图整体右偏约 70px（900px 宽基准）
- 构图基线同步更新：左右栏 x 收到 ±0.62、z 退到 -1.42、dock 抬到 y=1.14 / z=-1.16，四块在默认相机下全部完整入画（封面帧 `shots/hero.png`）

**2026-12-05 换肤后功能冒烟（无障碍 click 驱动，`BUILD_EXIT=0`）**
- 切机型：点 100mm → 左栏高亮切换、镜筒换最长身、验货台 `0/5`、dock `0/5`、右栏 `100mm 微距 0/5 · 0 处`、生成按钮置灰 → `shots/smoke-100mm.png`
- 验收助手：点入口 → 右栏切到 `03 / AI ASSISTANT`，三问三答渲染完整，答案 `不建议直接放行，1 处超阈值：光圈叶片 70%；其中 光圈叶片 磨损 70%。` 三行折行无出界 → `shots/smoke-assistant.png` / `shots/smoke-asst-zoom.png`
- 返回 + 切回 50mm → 自动演示重跑至 5/5 → 点「生成验收报告」→ 左栏历史 `50mm 3 次 → 4 次`，右栏出现复检对比 `上次 11-27 18:11 · 最高磨损 78% → 78%（+0）`
- 结论：换肤只动了绘制与令牌，状态机 / 历史 / 复检对比 / 助手全部无回归

**未执行 / 仍需真机的冒烟项**：
- 锁定卡片后在近/远/镜筒三种位置拖拽的解锁阈值与最小误触距离（需要真机手柄）
- 刮开+锁定+120° 视角+快速小幅拖拽 5 轮漂移/死锁计数（需真机快速拖拽精度）
- 真机听到的左右定位、音色辨识度、音量/底噪和真实触觉（`HANDOFF §6 边界`）

## 7. 未完成 / 已知问题

1. ~~**面板内容右侧溢出被裁**~~ → **已随三窗口重构修复**：三块面板全部改为对齐布局，废弃绝对坐标与 `scale(0.60f)`
2. ~~`scale(0.60f)` 整体缩放补丁~~ → 已删除
3. 鼠标左键拖拽必须落在 skin band 内，否则转视角 → 用户极易误操作；真机需重新设计判定
4. ~~无空间音频（评分明写项，缺失）~~ → 已实现分区声像/音色并完成模拟器运行回归；实际可听效果与真实触觉仍待真机验证
5. ~~单面板~~ → 已是三窗口
6. 无开源 README、无 GitHub 仓库（2026-11-23 复查：仍无 `.git`）
7. ~~**左面板出视野**~~ → 已确认近景相机漂移是诱因；当前默认相机 `(0,0,0)` 下 ±0.64m 三窗完整，无需再缩小面板。若复现先用 `pico-cli capture camera get/move` 恢复视角
8. ~~**中窗镜筒偏白、对比度低**~~ → 已压暗本体/信息皮肤与顶部高光，增加横向明暗分区及端盖阴影；固定区域平均亮度 159.22 → 96.06（约 -40%），见 `shots/material-contrast-fix.png`
9. `app/src/main/assets/box.usdz`（217KB）是模板遗留，代码未引用，可删
10. Android Studio / PICO Spatial Plugin / Spatial Editor **均未安装，且确认不需要**（用户已拍板）：全程 Gradle CLI + pico-cli 构建验证；仅当需要 Layout Inspector 或真 3D 场景拼装时再装
11. **左栏历史在 1650 画布内会超出可视区**：8 条记录、4 个分组时最后两组被面板下沿裁掉；已包 `verticalScroll`，但模拟器里没有可靠滚动手势，截图证据只能看到前几组（`shots/p1-history-100mm-zoom.png` 仅露出 24/50/85 分组与「8 条」）。真机可用手柄滚动；若要截图完整，先折叠或临时减少记录
12. **`INCOMPLETE` 只能在自动演示途中点「生成报告」才出现**：演示约 9s 后开始、3s 内读完 5 区，用 `interact act` 的 3~4s 延迟很难卡准；本次用 `interact perform --node ... --action-id 16`（约 0.5s 延迟）在 +8.3s / +6.9s 分别拿到 4/5 与 2/5。`PASS/REVIEW/INCOMPLETE` 逻辑本身已有单测覆盖
13. 导出目前只在模拟器验证「无接收方 → 落盘 + Toast」；真实分享面板需真机或其他有 `ACTION_SEND_MULTIPLE` 接收方的环境
14. **剖面波纹视觉显著性弱**：`+6px` 扩散环与 30px 重叠孔洞混在一起，单帧截图难以单独辨认；实现符合 P2 规格，若 P5 优化绘制再考虑加高对比外圈，本轮不改
15. **音频盲听自评未完成**：本环境无法回放模拟器音频，五分区共振峰差异与 250ms 振铃尾音只验证到代码/日志层，需真机或有声环境补听
16. ~~**面板拖动截图缺失**~~ → **已解决**：改用应用内「位姿演示」自动走拖动 → 钳制 → 复位，三张证据截图已归档 `shots/p3-drag.png` / `p3-clamp.png` / `p3-reset.png`。根因仍是 `adb input swipe` 注入的触摸不进 Spatial 3D 面板（Spatial 面板走手柄射线通道，与 `InputDispatcher` 常规触摸分发不同路）；真机手柄拖拽仍待实测
17. **dock 位姿偏离规划**：规划 `y=0.92 / z=-1.06` 在 2160×2158 方形视口下被底边裁掉，现用 `y=1.14 / z=-1.16`；16:9 的 `capture --size 1920x1080` 会再纵向裁切，验 dock 必须看方形截图

## 8. 决策记录

| 决策 | 内容 |
|---|---|
| 产品方向 | **A+B 混合**：A 的刮擦/触觉核心 + B 的「列表 → 验货台 → 报告」框架 |
| 视觉 | ~~保留深色玻璃拟态~~ → **2026-12-05 改为浅色卡纸 + 酒红单强调色**（参考视频实际是米白面板弧形排布，深色丢失「学习/展示」气质） |
| 3D | **A 伪 3D 精修（已定）**：无真机，B/C 无法验证；且参考视频里没有 3D 模型，质感来自布局/排版/材质 |
| 架构 | 三窗口全部改为对齐布局，废弃绝对坐标 + 整体 scale |
| 右栏 | 单栏 + 内部切换「验收报告 / 验收助手」两态，不新增第四块面板（面板越多越难在模拟器里完整入画） |
| 不改动 | 刮擦/愈合闭环核心逻辑、`LensModel` 数据结构（除非发现状态往返 bug） |

## 9. 3D 方案（已定 A）

**视觉参考**：官方 Demo「AI Spatial Learning」抽帧在 `shots/vid/f01~f10.jpg`（源文件 `C:\Users\hopeautumn\Desktop\spatialsdk.mp4`）。
关键观察：**视频里没有任何 3D 模型**，三块平面面板弧形排布浮在真实房间中。质感来自 5 件事——
1. 多面板弧形排布（每块略带 yaw，形成纵深）
2. 统一材质 + 单一强调色（米白面板 + 一个酒红，其余灰阶）
3. 大留白 + 高对比排版（标题粗、正文细）
4. 圆角 + 柔和阴影 + 轻微半透明
5. 真实房间 passthrough 背景

我们保留第 1/2/3/4 项，配色改暗色；第 5 项模拟器为灰底虚拟环境，真机再验证。

SDK 实测能力（`spatial.core` 6.2.8 反编译确认）：`ModelFormat.GLTF`、`ModelComponent`、`ImageBasedLight`、`Directional/Point/SpotLight`、`DynamicShadow`、`PhysicsWorld/Velocity/Force`、`Animation`、`Particle`、`com.pico.spatial.audio`、`ModelViewInteractableComponent`、`pico-cli editor pack`（Spatial Editor + MCP 编排后打包）。**技术不是瓶颈，但无真机 = 无法验收。**

| 方案 | 做法 | 成本 | 得分 | 风险 |
|---|---|---|---|---|
| **A 伪 3D 精修（推荐）** | 保留 Canvas，加多层视差、端盖椭圆、金属渐变、环境光条、投影 | 1–2 天 | +1~2 | 低 |
| B 半真 3D | UI 仍 Compose，中央嵌 ECS 3D 模型实体，刮擦仍 2D 覆盖 | ~1 周 | +2~3 | 中（无设备，模拟器可能验证不了） |
| C 全真 3D | 整台工坊 ECS 化 + 3D raycast 刮擦 | 2 周+ | +4~5 | 高（工期/稳定性/无法验证） |

**选 A 的理由**：①用户无 PICO 真机，B/C 的效果无法验证，只能盲改；②参考视频的质感并非来自 3D 模型，而是多面板排布与排版材质，A 就能达到；③「功能设计 25 分」的边际收益更高（多机型/报告/历史能涨 5~6 分）。B 的触发条件：12-10 前已稳定 85 分且有富余时间。

## 10. 90+ 路线图（按评分项）

| 评分项 | 分值 | 目标分 | 关键动作 |
|---|---|---|---|
| 创新 | 25 | 22–24 | 触觉编码 + 空间音频 + 刮擦剖面三感同步；把触觉可视化（波形）给评委看 |
| 界面视觉 | 15 | 13–14 | 深色玻璃拟态、统一设计系统、动效、封面图 |
| 交互体验 | 15 | 13–14 | **三窗口** + 360° 旋转 + 空间音频 + 手柄抓取 |
| 功能设计 | 25 | 22–24 | 4–6 机型差异化、验货历史、报告导出、空/错状态 |
| 完成度 | 10 | 9–10 | 闭环 + **GitHub 开源 + README + 数据格式可扩展** |
| 路演 | 10 | 8–9 | 3 分钟脚本：列表 → 选机 → 刮擦(触觉+音频+剖面) → 复查 → 报告 |

## 11. 环境与命令

**环境状态（2026-11-23 已修）**
- `ANDROID_HOME` / `ANDROID_SDK_ROOT` 已设为**用户级环境变量** = `C:\Users\hopeautumn\.cache\android-sdk`；`pico-cli doctor` 现为 `[ok] Android SDK`，仅剩性能诊断工具一个非阻塞 warn
- 本机无 Android Studio；JDK 在 `D:\JDK`（21）
- **pico-cli 0.7.0**，`pico-sgs 0.1.13 ready`（3D 生成服务可用，需豆包账号登录）

**pico-cli 0.7.0 新增可用能力（别再用老办法硬绕）**
| 命令 | 用途 |
|---|---|
| `pico-cli camera reset` | 复位观察相机（视角漂移时先用它，比重启模拟器快） |
| `pico-cli camera move/orbit/track` | Smart View：绕物体转、跟拍、边动边录演示视频（路演素材） |
| `pico-cli emulator start --watch -y` | 启动模拟器并保活，adb 断开会自动重启 |
| `pico-cli capture` | 截图**和录屏** |
| `pico-cli doctor` | 环境自检（exit 4 = 仅有非阻塞 warn，不是失败） |
| SGS 3D 生成 | 文本/参考图生成 GLB，免建模；若未来重启 3D 方案，资产不再是瓶颈 |

- ADB：`C:\Users\hopeautumn\.cache\android-sdk\platform-tools\adb.exe`，设备 `emulator-5554`
- 模拟器/应用拉起：`powershell -File pico-lens-inspect\run-emulator.ps1`（后台常驻，装 APK + 启动）
- 构建：`.\gradlew.bat :app:assembleDebug`（在 `pico-lens-inspect` 目录）
- 安装：`adb -s emulator-5554 install -r app\build\outputs\apk\debug\app-debug.apk`
- 启动：`adb -s emulator-5554 shell am start -n com.example.lensinspect/.platform.LaunchActivity`
- 语义查询：`pico-cli interact query --package com.example.lensinspect --format json`
- 语义点击：`pico-cli interact act --package com.example.lensinspect --text "24mm 广角" --action click --format json`
- 截图（唯一有效方式）：`pico-cli capture screenshot --spatial --size 1920x1080 --out shots\x.png`
- 日志：`adb -s emulator-5554 logcat -d --pid=<pid> | Select-String "FATAL|Exception|ANR"`

**环境坑（务必记住）**
1. `computer_use` 子代理在本机不可用 → 鼠标操作改用 PowerShell `SetCursorPos` + `mouse_event`；先 `SetProcessDpiAwareness(2)`，再 `SetWindowPos(HWND_TOPMOST, 0x43)`，窗口标题精确为 `"PICO Emulator - 6.2.1"`
2. 模拟器窗口常被 Unity/学习通/微信遮挡；`adb screencap` 对 Spatial 层返回黑屏，只有 `pico-cli capture --spatial` 有效
3. 模拟器相机位姿会漂移（重启后视角不同），面板可能不在视野中央；右键拖拽可调整，也可用 `pico-cli capture camera get/move/reset` 检查和恢复视角（本次相机 z=-0.595m 导致侧窗出画，后移 0.65m 后恢复三窗全景）
4. 进入机型后 9s 自动演示，约 3s 连续刮完 5 区；想拿 `INCOMPLETE` 必须在这 3s 内点生成（见 §7.12）
5. 模拟器进程曾被后台作业杀掉；用 `run-emulator.ps1` 常驻可避免
6. 模拟器刚启动时 `adb devices` 显示 **offline**，直接 install 会失败 → 先 `adb -s emulator-5554 wait-for-device`，再确认 `getprop sys.boot_completed = 1` 才装机
7. `pico-cli doctor` 退出码 4 只代表有非阻塞 warn，不要当成失败重试
8. **`pico-cli interact query --text ... --action click` 会因窗口重建拿到过期 window id，点击“成功”但界面无变化**：改用 `pico-cli interact act --package ... --text "生成报告" --action click --format json`（自带刷新/重试）。需要抢时序时用 `interact perform --package ... --node <nodeId> --action-id 16 --format json`，延迟约 0.5s
9. 模拟器 spatial runtime 偶发卡死：应用启动 4s 内被结束、`logcat` 只有 `SPR-Client_Disconnected reason=4`、无 Java/原生崩溃 → `adb reboot` 即可恢复，别去改代码
10. `adb shell run-as <pkg> cat files/xxx` 里的通配符不会展开，文件名要写全；JSON 可 `Out-File` 后用 `ConvertFrom-Json` 统计

## 12. 下一步（新任务从这里接）

1. ~~确认 3D 方案~~ → **已定 A（伪 3D 精修），不再讨论 B/C**
2. ~~三窗口重构~~ → **已完成并验证**：左「机型 + 验货历史」/ 中「验货台」/ 右「分类清单 + 报告」，全部对齐布局；弧形排布实测有效（见第 3 节位姿参数）。已验证：机型切换三窗同步清空、生成报告写入右栏结论并归档到左栏历史（紧凑放大版 `shots/three-window-compact-final.png`；柔和背景与材质修复最终版 `shots/three-window-final-soft.png`；早期 `three-window-final.png` / `verify-3panel.png` 已不存在，勿再引用）
3. ~~材质升级~~ → **已完成**：侧栏玻璃拟态（高光/暗收/光条/描边）、中窗伪 3D 精修（多层投影、环境光晕、顶部视差高光、底部冷边光、端盖金属环、台面反射）；细节卡改为紧凑横条避免压住镜身；镜筒偏白与体积感不足已在下方视觉修复中处理

**当前优先级（2026-11-26 更新）**
0. ~~**P1 证据链**~~ → **已完成**：schema v2 / `history.json` 落盘 / 分组 + 变化标记 / 结论卡 + 5 行明细 + 复检对比 / txt+json 导出 / 四机型四种 verdict；提交 `P1: 证据链 —— 落盘/明细/复检对比/导出`
0b. ~~**P2 三感同拍**~~ → **已完成**：`BeatClock` 绝对时间对齐（OIS 段 σ=1.04ms）/ 节奏柱磨损高度 + 三态 + 同拍脉冲 / 剖面波纹 / 音频三段包络 + 250ms 振铃 + 五分区双共振峰 / ×4 映射文档化；证据见 §6「P2 三感同拍」
0c. **P3 面板位姿 + dock** → **代码完成**：`PanelPose` 状态化 / 56dp 拖拽条 + 双击复位 / 钳制 / 四面板（含 dock）；`PanelPoseTest` 5 例过，dock 截图见 `shots/p3-dock.png`。**拖动交互截图因宿主窗口被遮挡暂缺**（见 §7-16）。下一步按计划进 P4.A + P4.B（视觉只做到 A+B）
1. ~~**视觉修复**~~ → **已完成并复核**：默认 `(0,0,0)` 相机下三窗完整；镜筒压暗并加强明暗分区/端盖阴影；全背景柔和呼吸替代局部闪烁（`shots/three-window-final-soft.png`）
2. ~~空间音频~~ → **已实现并完成模拟器运行回归**：单对象音源 + 实时 PCM，五分区声像/频率/磨损参数随刮擦更新，播放/回调/停止日志齐全；三窗与报告闭环通过（`shots/spatial-audio-final.png`）。真实听感、声像定位和触觉保留真机验收，不以截图或控制器初始化代替
3. 在新三窗口 UI 上**重测**第 6 节 5 项状态结论 + 补测第 2/3 步冒烟测试（锁定阈值、极限组合压测）
4. 内容补全：4 机型差异化文案（几何/磨损/触觉已差异化，剩描述与报告措辞）
5. 开源包装：`git init` → GitHub → README（一键运行、数据格式说明）→ 提交（**12-19 09:00 前必须完成**）
6. 路演脚本 + 用 `pico-cli camera` + `capture` 录演示视频

**三窗口经验（下次别踩）**
- 侧栏内容必须按画布高度排得下；620×1100 放 4 张机型卡会溢出被裁，改 620×1500 后正常
- 面板位姿要在 `initial` 和 `update` 各设一次，只设 `initial` 会被锚点初始化覆盖回中央
- 侧栏 x 超过 ±1.1m 会离开视锥；当前 ±0.64m + 22° yaw，配合放大约 10% 的面板收紧可见间隙
- ±0.64m 在近景相机 `z=-0.595m` 下会出视野，但默认 `(0,0,0)` 下三窗完整；验证布局前必须先用 `capture camera get` 记录位姿，不要把相机漂移误判为面板尺寸问题

---

## 13. 赛事调研结论（2026-11-22/23，别再重复查）

**这是首届比赛，目前没有获奖作品可对。**
- 官网只有 2 条演示视频：`spatialsdk.mp4`（AI Spatial Learning，三面板弧形排布，已抽帧 `shots/vid/f01~f10.jpg`）、`unitymr.mp4`（真实后院 passthrough + 虚拟狗 + 气球，已抽帧 `shots/ref/u01~u08.jpg`）
- 页面 AWARDS 区的「优秀 PICO Spatial 空间应用（5组）」是**奖项名**，不是作品名单
- 作品 11-25 才开始提交、12-26 才决赛 → 任何"往届获奖作品"的说法都是编的
- Vibe Lab 社区刚上线，作品量少，无可对标对象

**可参考的官方示例截图（已下载到 `shots/ref/`）**
| 文件 | 内容 | 对我们的启发 |
|---|---|---|
| `welcome.webp` | Welcome Space：浅色玻璃面板，**左侧真 3D 头显模型** + 右侧商品卡网格 + "+" 胶囊按钮 + 底部 dock | 3D 主体与数据卡同屏的排版方式 |
| `anim.webp` | Animation 示例：**3D 机器人悬浮在面板之外**，面板里只有缩略图按钮与标签 | **主体不必塞进面板**，镜头可悬浮在空间、面板只放数据 |
| `phys.webp` / `x1.webp` / `hand.webp` | 物理 / 其他示例 / 手势追踪 | 参考 |

**同领域商业产品参考（非本赛事）**：JigSpace（visionOS 3D 拆解/装配，爆炸视图 + 分步引导）、Dynamics 365 Guides / Taqtile Manifest（工业检验：步骤引导 + 勾选 + 报告）。我们缺的"分步引导 + 标注引出线 + 检验勾选 → 报告"已被它们验证过形态。

**⚠️ 3D 决策的前提已变化（仅记录，不擅自改决策）**
第 8/9 节选方案 A 的两条理由是"无真机无法验证"和"没有 3D 资产能力"。11-22 调研发现：
1. **模拟器可以渲染真 3D 模型**（Welcome Space 示例就是 GLTF 模型跑在模拟器里）
2. **pico-cli 0.7.0 自带 SGS 3D 生成**，文本/参考图即可生成 GLB，不需要建模能力
3. **模拟器支持 webcam 手势追踪（26 关节）**，真机前可验证抓握
→ 若日后要冲 90+，方案 B（面板保持 Compose，镜头作为真 3D 实体悬浮在面板外，刮擦仍 2D 覆盖）的验证与资产障碍都已消除。**但在用户明确改决策之前，仍按方案 A 执行。**
