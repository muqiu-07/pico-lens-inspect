# 镜头验收台 · LENS VERDICT

> PICO Space Program 2026 参赛作品 —— 基于 PICO Spatial SDK 的原生空间应用（Android / Kotlin / Compose）

**把手里的镜头刮给买家看。**

二手镜头交易里，"几成新"几乎全靠卖家口述：磨损看不见、拆修史查不到、上一手验过什么也没有痕迹。这个应用把验货动作本身搬进空间——手指刮过镜身，表面让开、剖面发光，触觉与声音在同一拍点上编码这段磨损，松手后痕迹愈合，只留下一条可导出、可追溯的证据。

---

## 一、核心能力

### 1. 剖面触读（刮擦揭示）
镜身被刮开的区域会显露出逐分区剖面（卡口螺纹 / 镜片组 / 光圈叶片 / 对焦马达 / 防抖组件）。每个分区有独立的磨损值、公差与拆修标记；覆盖率按 14px 网格哈希累积，读满 22% 记为"已读"。松手后 420ms 内痕迹愈合回弹，视觉轨迹消失但读数保留。

### 2. 三感同拍（触觉 / 听觉 / 视觉同源）
三路反馈共享同一个 `BeatClock`，以 `t0 + n × intervalMs` 的**绝对时间**对齐，不使用 `delay(interval).` 累加（累加会漂移）。实测 85 拍中，OIS 稳定段 17 个连续间隔 **σ = 1.04ms**。

- **触觉**：频率 90–320Hz、强度随磨损编码；有拆修史的分区每 3 拍跳一次，形成"不规律的顿感"
- **听觉**：48kHz 单声道 PCM 实时合成，五分区各两组手写 RBJ 带通共振峰，音源按分区中心在空间里横移
- **视觉**：节奏柱高度 = `0.35 + wear/100 × 0.65`，与触觉同一拍点冲高；剖面孔洞同步扩散波纹

### 3. 证据链（可落盘 / 可复检 / 可导出）
每次验收生成 schema v2 记录：时间戳、五分区明细、`verdict`、结论句、与上次的磨损差值、新增复查项。`force-stop` 后历史仍在（`filesDir/history.json`，损坏自动备份降级）。报告可导出 `.txt` / `.json`，走 `ACTION_SEND_MULTIPLE`，无接收方时落盘并提示目录。

### 4. 验收助手（本地规则推理）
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

| 面板 | 尺寸 | 位姿 | 职责 |
|---|---|---|---|
| 01 LENS LIBRARY | 680×1650 | x=-0.68, yaw 25° | 机型选择 + 验货历史（按机型分组） |
| 02 验货台 | 1650×1210 | 居中, z=-1.18 | 镜筒、刮擦、剖面、巨号已读数、五分区检视带 |
| 03 INSPECTION REPORT | 680×1650 | x=+0.68, yaw -25° | 分类清单 / 结论卡 / 磨损特写圆 / 助手切换 |
| STAGE DOCK | 1650×240 | y=1.10, z=-1.00 | 已读进度 + 五圆点 + 五段进度 + 主 CTA |

每块面板顶部有 56dp 拖拽条：按住拖动可改世界位姿（`PanelPose.movedBy` 按 yaw 分解 right 向量，0.42mm/px），双击复位；位姿钳制在 x∈[-1.05,1.05]、y∈[1.05,1.75]、z∈[-1.45,-0.95]，不会拖出视野。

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

## 四、技术实现

- **Kotlin 2.1.20 + Jetpack Compose + PICO Spatial SDK 6.2.8**（BOM）
- **零新增第三方依赖**：数据落盘只用 Android 内置 `org.json`，音频用 `AudioStreamPlayerController` 手写 PCM
- 单测 **31 例**（记录 schema / verdict 三态 / 磨损外推 / 节拍时钟 / 位姿钳制）
- 帧时间埋点：连续 900 帧采 p50/p95，`logcat -s FrameStats`

```powershell
$env:JAVA_HOME="D:\JDK"
.\gradlew.bat :app:testDebugUnitTest :app:assembleDebug --offline
adb install -r app\build\outputs\apk\debug\app-debug.apk
adb shell am start -n com.example.lensinspect/.platform.LaunchActivity
```

### 目录

```
app/src/main/java/com/example/lensinspect/content/
  HomeStage.kt          # 三窗口入口、共享状态、验货台绘制（约 2400 行）
  StageTheme.kt         # 设计令牌（Ink / Card / Brand / StageBg）
  PanelPose.kt          # 面板位姿与拖拽钳制
  LensSpec.kt           # 四款机型数据模型（几何/磨损/触觉参数）
  InspectionRecordV2.kt # 报告 schema v2 + verdictOf/conclusionOf/projectWear
  HistoryStore.kt       # history.json 落盘（org.json）
  ReportExport.kt       # txt/json 导出 + FileProvider
app/src/test/java/...   # 31 例单元测试
```

---

## 五、与评分维度对照

| 维度 | 占比 | 本作对应 |
|---|---|---|
| 创新 | 25 | 用"刮开物体表面看剖面"作为验货主交互；三感同拍用绝对节拍对齐；验收助手把磨损数据变成可追问的结论 |
| 功能设计 | 25 | 选镜 → 刮擦 → 判读 → 复检对比 → 导出报告 闭环；四机型四种结论形态；历史跨会话留存 |
| 界面视觉 | 15 | 浅色卡纸体系 + 单一强调色 + 巨号数字 + 证据特写圆 + 0 装饰噪音 |
| 交互体验 | 15 | 四块空间面板 + 面板可拖拽/双击复位 + 空间音频声像 + 分区触觉编码 |
| 完成度 | 10 | 31 例单测、可导出的证据链、README 与代码结构可被二次开发 |
| 路演表现 | 10 | 演示录屏 + 面向真实痛点的一句话定位 |

---

## 六、已知限制（诚实声明）

- **无真机**：触觉强度、passthrough 观感、空间音频的左右定位只在模拟器验证代码路径，未做真人听测/触测。
- **磨损与拆修数据为演示数据**，非真实镜头测量结果。
- 面板拖拽与手柄射线抓取在模拟器输入通道受限（`adb` 注入触摸不进 3D 面板），相关逻辑以单测覆盖，真机手势待验证。
- 剖面波纹的 `+6px` 扩散环与孔洞半径接近，单帧截图显著性偏弱。

---

## 七、二次开发

代码按"数据 / 状态 / 绘制"三层切开，可替换的部分：

- `LensSpec.kt`：新增机型只需追加一条 `LensModel`（几何 + 五分区磨损 + 触觉参数）
- `StageTheme.kt`：改令牌即可整体换肤，组件层不写死颜色
- `InspectionRecordV2.kt`：纯函数，可独立复用到其他质检领域
- 报告导出格式集中在 `ReportExport.kt`，可替换为对接真实质量系统

---

## 许可

MIT（见 `LICENSE`）。
