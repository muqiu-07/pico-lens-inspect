# 镜头验收台 · LENS VERDICT

[![build](https://github.com/muqiu-07/pico-lens-inspect/actions/workflows/build.yml/badge.svg)](https://github.com/muqiu-07/pico-lens-inspect/actions/workflows/build.yml)
![version](https://img.shields.io/badge/version-1.0.0-9E1B32)

> PICO Space Program 2026 参赛作品 · 赛道「最佳 PICO Spatial 空间应用」
> 基于 PICO Spatial SDK 6.2.8 的原生空间应用（Android / Kotlin / Jetpack Compose）

**把手里的镜头刮给买家看。**

二手镜头交易里，"几成新"几乎全靠卖家口述：磨损看不见、拆修史查不到、上一手验过什么也没有痕迹。这个应用把验货动作本身搬进空间——手指刮过镜身，表面让开、剖面发光，触觉与声音在同一拍点上编码这段磨损，松手后痕迹愈合，只留下一条可导出、可追溯的证据。

![主视觉](docs/figures/01-hero.jpg)

> 四块空间面板在 PICO 模拟器中同时入画（2160×2158 方形视口，模拟器实拍，未做后期合成）。

**本项目在无 VR 硬件的条件下完成开发与验证**，全部证据链见 [§四](#四没有-vr-硬件怎么开发与验证)、演示录屏见 [docs/demo.mp4](docs/demo.mp4)。

---

## 一、核心能力

### 1. 剖面触读（刮擦揭示）
镜身被刮开的区域会显露出逐分区剖面（卡口螺纹 / 镜片组 / 光圈叶片 / 对焦马达 / 防抖组件）。每个分区有独立的磨损值、公差与拆修标记；覆盖率按 14px 网格哈希累积，读满 22% 记为"已读"。松手后 420ms 内痕迹愈合回弹，视觉轨迹消失但读数保留。

### 2. 三感同拍（触觉 / 听觉 / 视觉同源）
三路反馈共享同一个 `BeatClock`，以 `t0 + n × intervalMs` 的**绝对时间**对齐，不使用 `delay(interval)` 累加（累加会漂移）。实测 85 拍中，OIS 稳定段 17 个连续间隔 **σ = 1.04ms**。

- **触觉**：频率 90–320Hz、强度随磨损编码；有拆修史的分区每 3 拍跳一次，形成"不规律的顿感"
- **听觉**：48kHz 单声道 PCM 实时合成，五分区各两组手写 RBJ 带通共振峰，音源按分区中心在空间里横移
- **视觉**：节奏柱高度 = `0.35 + wear/100 × 0.65`，与触觉同一拍点冲高；剖面孔洞同步扩散波纹

### 3. 证据链（可落盘 / 可复检 / 可导出）
每次验收生成 schema v2 记录：时间戳、五分区明细、`verdict`、结论句、与上次的磨损差值、新增复查项。`force-stop` 后历史仍在（`filesDir/history.json`，损坏自动备份降级）。报告可导出 `.txt` / `.json`，走 `ACTION_SEND_MULTIPLE`，无接收方时落盘并提示目录。

### 4. 双镜头横向对比
右栏第二个页签一次比两支：五分区磨损并排成柱，给出差值与方向；综合磨损指数按部件重要性加权（玻璃 1.35 / 光圈 1.2 / 马达 1.1 / 卡口与防抖 1.0），每处拆修史固定罚 12 分。结论先给胜负，再把差异落到具体分区——例如「差异最大：卡口螺纹 78% vs 34%」。指数是 `LensCompare.kt` 里的纯函数，界面不参与打分，评委可以逐行验算。

### 5. 判定依据可审查
每条结论都能追到规则：分区明细下直接写「依据：磨损 78% > 阈值 65%，超 13 pt，且有拆修史」；报告底部可展开三条规则原文（阈值 / 拆修一票 / 未读降级）。同一份 `FlagBasis` 同时喂给界面、导出的 txt/json 与单测，三处口径不会漂移。

### 6. 验收助手（本地规则推理）
右栏可切换到"验收助手"，支持三类追问，答案由 `verdictOf` / `projectWear` 与当前磨损参数**实时推导**，随刮擦进度变化：

| 追问 | 回答依据 |
|---|---|
| 这台能不能过？ | 已读完整度 + 超阈值分区列表 + 最接近上限项 |
| 最该复检哪一处？ | flagged 分区中磨损最高者，附拆修史与公差 |
| 再拍 5k 次会怎样？ | `projectWear` 外推到 5k / 20k 快门，给出送检时机 |

> 完全本地运行，不联网、不调用任何外部模型，数据不出设备。

---

## 二、空间形态

四块独立面板浮在真实房间里（passthrough），弧形排布、各自倾斜、互相遮挡，形成 4 个深度层：

| 面板 | 尺寸 | 位姿（x / y / z / yaw） | 职责 |
|---|---|---|---|
| 01 LENS LIBRARY | 680×1650 | -0.62 / 1.38 / -1.42 / 24° | 机型选择 + 验货历史（按机型分组） |
| 02 验货台 | 1650×1210 | 0 / 1.38 / -1.30 / 0° | 镜筒、刮擦、剖面、巨号已读数、五分区检视带 |
| 03 INSPECTION REPORT | 680×1650 | +0.62 / 1.38 / -1.42 / -24° | 分类清单 / 结论卡 / 磨损特写圆 / 助手切换 |
| STAGE DOCK | 1650×240 | 0 / 1.14 / -1.16 / 0° | 已读进度 + 五圆点 + 五段进度 + 主 CTA |

位姿值以 `PanelPose.kt` 的 `DefaultPanelPoses` 为唯一真值。这组数不是为了好看凑的：早期按规划值（`z=-1.30 / dock z=-1.00`）在 2160×2158 方形视口下左右栏外缘贴边、dock 被底边裁掉，整体退深 0.12m 并上抬 0.03m 换来留边，代价是面板小约 8%，仍远大于可读阈值。

每块面板顶部有 56dp 拖拽条：按住拖动可改世界位姿（`PanelPose.movedBy` 按 yaw 分解 right 向量，0.42mm/px），双击复位。位姿钳制在 x∈[-0.70,0.70]、y∈[1.08,1.72]、z∈[-1.52,-1.02]。横向上限是**实测反推**的：默认右栏中心在画面上偏移 267/800 px ↔ 23.6°，即 1°≈11.3px，画面半宽 400px ↔ 水平半视场 35.4°；右栏自身视角宽约 8.4°，所以中心角必须 ≤27° 才不贴边，即 x ≤ 1.42·tan27° ≈ 0.72。早期取 ±1.05 时面板近角已压到 40° 以上，实际表现是「拖到边界 = 拖出视野」，与「钳制避免拖出视野」的初衷正好相反。

底部 dock 右侧有「位姿演示」按钮，无人操作也能自动走一遍**跟手拖动 → 撞到钳制边界 → 平滑归位**；首次进入的自动演示结束后也会接一段，便于录屏与现场演示。

首次进入时走三步引导（6.5 秒一步，可点「跳过」）：中栏「在镜身上刮」→ 左栏「面板能拖」→ 右栏「看结论」。任一步开始刮擦即收起，完成后写 `lens_guide` prefs；左栏标题下方常驻「第一次用？看三步引导」可随时重放，清应用数据即回到首次状态。

| 刮擦剖面 | 报告与判定依据 | 双镜头对比 |
|---|---|---|
| ![](docs/figures/02-scrape.jpg) | ![](docs/figures/03-report.jpg) | ![](docs/figures/04-compare.jpg) |

---

## 三、视觉

浅色卡纸体系（对齐参考片的视觉语言）：面板是**不透明暖白卡片 + 白色厚边框**，深色只留给镜筒本体与剖面，全屏只有一个强调色。

| 令牌 | 值 | 用途 |
|---|---|---|
| `Card.Rim` | `#FFFFFF` | 面板外框（唯一允许的纯白） |
| `Card.Top → Bottom` | `#FFFEFB → #F5F0E8` | 卡片主体渐变 |
| `Ink.Primary` | `#1C1A17` | 主文字（对暖白底约 14:1） |
| `Brand.Accent` | `#9E1B32` | 深玫红强调，全屏 ≤5 处 |
| `Brand.Pass` / `Brand.Warn` | `#2C6B4A` / `#AE5416` | 合格绿 / 警示琥珀 |
| `Brand.Slate` | `#14181E` | 唯一允许的深色：镜筒与剖面 |

细节：品牌符号（Canvas 双同心圆 + 缺口，光圈叶片意象，无图片资源）；复查项旁的 **60dp 磨损特写圆**（径向金属底 + 按磨损定条数的贝塞尔划痕 + 以 `region.id` 为种子的稳定霉斑）；背景只保留 1 条台面线与 24 条 ≤6% alpha 刻度，无网格 / 光环 / 扫描带 / 暗角。

---

## 四、没有 VR 硬件怎么开发与验证

赛事官方口径是「不需要自己有 PICO 设备，可以先用模拟器完成开发」。本节说明本项目具体怎么落地这一条，以及哪些结论**只能**到真机上补。

### 4.1 环境替代方案

| 真机能力 | 本项目替代手段 | 能否等价 |
|---|---|---|
| 空间渲染 / 多面板布局 | PICO 模拟器（`Pico_Emulator_6_2`，SDK 6.2.8 完整运行时） | 等价（同一份 Spatial 运行时，逐窗口纹理真实光栅化） |
| 头姿与构图 | `pvrtracking_inject inject-hmd` 注入单位四元数 + 微调位置，构图可复现 | 等价 |
| 观察/取景 | `adb exec-out screencap`（方形 2160×2158）、`pico-cli capture camera` | 等价，且比举着真机拍更稳定 |
| 录屏 | `pico-cli capture record` | 等价 |
| 手势输入 | 无障碍节点树点击（`pico-cli interact`） | **部分**：能点，不能拖 |
| 手柄射线 | 无 | **不等价**，见 4.3 |
| 触觉 / 空间音频 | 代码路径 + 日志 + 单测 | **不等价**，见 4.3 |

### 4.2 分层验证：每层用什么手段、验到什么程度

| 层 | 手段 | 覆盖内容 | 可信度 |
|---|---|---|---|
| 纯逻辑 | JVM 单测 **45 例**（`gradlew :app:testDebugUnitTest`） | `verdict` 三态、磨损外推、节拍时钟、位姿钳制、记录 schema、几何变换 | 高（可回归） |
| 渲染 | 方形视口截图 + 逐帧比对 | 四面板完整入画、文字不出界、令牌生效、剖面/脉搏可见 | 高 |
| 状态机 | 无障碍节点树驱动点击 + 应用内自动演示 | 三步引导 → 刮满 5/5 → 生成报告 → 历史 +1 → 对比页差值 → 位姿演示 | 高 |
| 时序 | `logcat` 打点统计 | 节拍间隔 σ=1.04ms；帧时间 `p50=16.67ms` / `p95=33.33ms`（900 帧） | 高 |
| 主观体验 | — | 触觉强弱、声像定位、passthrough 下可读性 | **待真机** |

其中两条结论值得单独说明，因为它们是**反直觉或曾被误判**的：

1. `adb input swipe` / `inject-controller` **都无法把触摸送进 Spatial 3D 面板**。在拖拽条与验货台各埋探针（`Log.e`），注入 3 次滑动后探针命中 0 条——面板走手柄射线通道，与 Android 常规触摸分发不是同一条路。
2. 该模拟器**默认过滤 `Log.d`**。早期「探针 0 条」的结论有相当一部分是日志假阴性造成的，所有验证探针必须用 `Log.e`。

### 4.3 三项确实验不了的，怎么降级处理

| 项 | 为什么验不了 | 本项目的处理 |
|---|---|---|
| 触觉强度/频率 | 模拟器无马达 | 映射写成常量表并被单测约束；真机只需确认「强弱可分辨、拆修分区有顿感」 |
| 空间音频声像 | 无耳机空间化输出 | PCM 合成与声像参数可单测；主观左右定位留给真机 |
| 手柄射线拖拽 | 无手柄注入通道 | 改用应用内「位姿演示」跑**同一套** `movedBy` + 钳制代码，可视化验证位移方向与边界；截图见 §二 |

**线下真机支持（若需要）**：北京 / 上海 / 广州三地字节办公室于 12 月 4 日–18 日开放预约，仅周五、周六、周日，每天 3 个时段、每 2 小时一个时段、每时段最多 3 组，名额有限先约先得。

### 4.4 真机到手后 30 分钟的补测清单

1. 五分区触觉：强弱是否可分辨？带拆修标记的分区是否出现"跳拍顿感"？
2. 转头时声像是否随分区中心左右移动，而不是始终在正前方？
3. 手柄射线按住拖拽条能否真正拖动面板？拖到钳制边界是否停住而非穿出视野？
4. 双击能否复位？会不会与拖拽起手误触冲突？
5. passthrough 下浅色卡片在「强光房间」与「深色房间」各读一次正文，确认对比度够用。

### 4.5 已有证据

- 演示录屏：[`docs/demo.mp4`](docs/demo.mp4)（54 秒，1920×1080，5.3MB，含章节字幕）——三步引导 → 刮镜筒（剖面发光、五分区点亮到 5/5）→ 出报告（结论 + 逐条依据）→ 双镜头对比 → 位姿拖拽与复位
- 截图：[`docs/figures/`](docs/figures/) 共 6 张（主视觉 / 刮擦剖面 / 报告依据 / 横向对比 / 验收助手 / 拖动中的面板）

| 验收助手（本地规则回答） | 拖动中的面板（撞界前） |
|---|---|
| ![](docs/figures/05-assistant.jpg) | ![](docs/figures/06-drag.jpg) |

---

## 五、技术实现

- **Kotlin 2.1.20 + Jetpack Compose + PICO Spatial SDK 6.2.8**（BOM）；`compileSdk / minSdk / targetSdk = 35`，JVM target 11
- **零新增第三方依赖**：数据落盘只用 Android 内置 `org.json`，音频用 `AudioStreamPlayerController` 手写 PCM
- 单测 **45 例**（记录 schema / verdict 三态 / 判定依据 / 对比指数 / 磨损外推 / 节拍时钟 / 位姿钳制 / 几何变换）
- 帧时间埋点：连续 900 帧采 p50/p95，`adb logcat -s FrameStats`

### 构建

```bash
# 前置：JDK 17+、Android SDK Platform 35；Spatial SDK 由 Gradle 依赖解析拉取
export JAVA_HOME=/path/to/jdk17
./gradlew :app:testDebugUnitTest :app:assembleDebug

# 国内网络或已缓存依赖时，可加 --offline
./gradlew :app:assembleDebug --offline
```

Windows 用 `gradlew.bat`，并确保 `local.properties` 里 `sdk.dir` 指向本机 Android SDK（该文件已被 `.gitignore` 排除，需自行创建）。

### 在模拟器中运行（无真机路径）

```bash
# 1) 启动 PICO 模拟器
pico-cli emulator start --avd Pico_Emulator_6_2 --yes
adb wait-for-device

# 2) 安装并启动
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb shell am start -n com.example.lensinspect/.platform.LaunchActivity

# 3) 构图对齐（可选但建议：复位头姿，否则画面整体右偏约 70px）
adb shell /system_ext/bin/pvrtracking_inject inject-hmd 1 0 0 0 0 0.05 0

# 4) 录屏
pico-cli capture record -o demo.mp4 -t 55
```

`adb reboot` 后需重新执行第 3 步，头姿会回到默认的 `x=-0.129`。

### 源码目录

```
app/src/main/java/com/example/lensinspect/content/
  HomeStage.kt          # 四块 AttachmentPanel 的装配、共享状态、自动演示编排
  StageChrome.kt        # 面板外框 / 拖拽条 / 页签 / 共享常量与折行工具
  DockPanel.kt          # 底部进度条与主 CTA
  BenchPanel.kt         # 验货台：刮擦命中、节拍触觉、自动演示
  LibraryPanel.kt       # 机型库与验货历史
  ReportPanel.kt        # 报告 / 对比 / 助手三页的宿主
  ComparePanel.kt       # 双镜头对比页（页签 + 选择 + 差值）
  Guide.kt              # 首次进入的三步引导气泡
  Scene.kt              # 镜筒与全息工坊的 Canvas 绘制
  ScrapeAudio.kt        # 48kHz PCM 合成与空间声源
  StageTheme.kt         # 设计令牌（Ink / Card / Brand / StageBg）
  PanelPose.kt          # 面板位姿与拖拽钳制
  LensSpec.kt           # 四款机型数据模型（几何/磨损/触觉参数）
  VerdictRules.kt       # 判定阈值、FlagBasis、依据摘要（唯一真源）
  LensCompare.kt       # 加权磨损指数与差值（纯函数）
  InspectionRecordV2.kt # 报告 schema v2 + verdictOf/conclusionOf/projectWear
  HistoryStore.kt       # history.json 落盘（org.json）
  ReportExport.kt       # txt/json 导出 + FileProvider
  BeatClock.kt          # 绝对节拍时钟
app/src/test/java/...   # 45 例单元测试
```

---

## 六、仓库结构

```
.
├── app/                      # 应用源码（Kotlin + Compose）与单元测试
├── docs/
│   ├── demo.mp4              # 54 秒演示录屏（模拟器拍摄，无真机，含章节字幕）
│   ├── figures/              # 证据截图（6 张，2160×2158 原图裁切）
│   └── internal/             # 开发过程文档：阶段计划、验收手记、方案评估
├── .github/workflows/        # CI：单测 + assembleDebug + 产物上传
├── tools/                    # 本机便捷脚本（含绝对路径，换机需自行修改）
├── gradle/ · gradlew · gradlew.bat
├── build.gradle.kts · settings.gradle.kts · gradle.properties
├── README.md                 # 本文件
├── SUBMISSION.md             # 赛事提交说明（地址格式 / 仓库可见性 / 截止时间）
└── LICENSE                   # Apache License 2.0
```

---

## 七、与评分维度对照

| 维度 | 占比 | 本作对应 |
|---|---|---|
| 创新 | 25 | 用"刮开物体表面看剖面"作为验货主交互；三感同拍用绝对节拍对齐；验收助手把磨损数据变成可追问的结论 |
| 功能设计 | 25 | 选镜 → 刮擦 → 判读 → 双镜头对比 → 导出报告 闭环；四机型四种结论形态；历史跨会话留存 |
| 界面视觉 | 15 | 浅色卡纸体系 + 单一强调色 + 巨号数字 + 证据特写圆 + 0 装饰噪音 |
| 交互体验 | 15 | 四块空间面板 + 三步首启引导 + 面板可拖拽/双击复位/位姿演示 + 空间音频声像 + 分区触觉编码 |
| 完成度 | 10 | 45 例单测、GitHub Actions CI、release 签名、可导出的证据链、README 与模块化代码、[`EXTENDING.md`](EXTENDING.md) 扩展指南 |
| 路演表现 | 10 | 54 秒带章节字幕的演示录屏 + 面向真实痛点的一句话定位 |

---

## 八、已知限制（诚实声明）

- **无真机**：触觉强度、passthrough 观感、空间音频的左右定位只在模拟器验证代码路径，未做真人听测/触测。补测清单见 [§4.4](#44-真机到手后-30-分钟的补测清单)。
- **磨损与拆修数据为演示数据**，非真实镜头测量结果。
- **面板拖拽的真机手势待验证**：`adb` 注入的触摸不进 Spatial 3D 面板（探针日志 0 条），Spatial 面板走手柄射线通道。拖动数学、钳制边界与复位路径由单测覆盖，并用「位姿演示」在模拟器里可视化跑通。
- **对比指数的权重是启发式设定**（光学件高、机械件低、拆修罚 12 分），不是行业质检标准；它服务于「两支里挑一支」的相对判断，不替代专业检测。
- 剖面波纹的 `+6px` 扩散环与孔洞半径接近，单帧截图显著性偏弱。
- `tools/` 下脚本内写死了本机路径（`D:\JDK`、Android SDK 位置），仅在原作者机器上可直接运行。

---

## 九、二次开发

完整的改动指南见 [`EXTENDING.md`](EXTENDING.md)，含接口草案与每处改动会引发的编译错误。速览：

- **加一款镜头**：`LensSpec.models` 追加一条 `LensModel`，约 5 分钟（[§1](EXTENDING.md#1-加一款镜头约-5-分钟)）
- **换成真实检测**：实现 `WearSource` 接口替换硬编码的 `wearProfile`，下游判定 / 对比 / 导出全部自动跟随（[§2](EXTENDING.md#2-把演示数据换成真实检测这一步最重要)）
- **改判定阈值**：`VerdictRules.kt` 顶部两个常量，改完所有出口同步（[§3](EXTENDING.md#3-改判定规则)）
- **改触觉手感**：`LensRegion.hapticPattern()` 是唯一出口，三行映射编码精度 / 磨损 / 拆修史（[§5](EXTENDING.md#5-改触觉手感)）
- **改空间音频**：实时 PCM 合成 + 点声源，改 `SoundProfile` 与 `setPosition`（[§6](EXTENDING.md#6-改空间音频)）
- **换皮肤**：`StageTheme.kt` 令牌，组件层不写死色值（[§8](EXTENDING.md#8-换皮肤)）

`LensSpec` / `VerdictRules` / `LensCompare` / `InspectionRecordV2` / `ReportExport` 全是纯 Kotlin 纯函数，
不依赖 PICO SDK，`./gradlew testDebugUnitTest` 即可验证（45 例，见 [§9](EXTENDING.md#9-没有头显也能验证)）。

---

## 十、提交信息

赛事硬性要求（仓库地址格式、公开/私有与 Deploy Key、截止与更新规则）见 [`SUBMISSION.md`](SUBMISSION.md)。

---

## 许可

Apache License 2.0，见 [`LICENSE`](LICENSE)。
