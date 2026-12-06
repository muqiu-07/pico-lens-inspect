# 扩展指南 · EXTENDING

> 这份文档写给想改这个项目的人。
> 核心结论先说：**数据层、判定层、对比层全是纯 Kotlin，不依赖 PICO SDK**。
> 改这三层不需要头显、不需要模拟器，一条 `./gradlew testDebugUnitTest` 就能验证对错。
> 需要动用 Spatial SDK 的只有两处：面板布局（`HomeStage.kt`）和空间音频（`ScrapeAudio.kt`）。

---

## 0. 代码分成五层，越靠下越"脏"

| 层 | 文件 | 依赖 | 换掉它要动头显吗 |
|---|---|---|---|
| 数据层 | `content/LensSpec.kt` | 纯 Kotlin | 否 |
| 判定层 | `content/VerdictRules.kt`、`content/LensCompare.kt` | 纯函数 | 否 |
| 记录层 | `content/InspectionRecordV2.kt`、`HistoryStore.kt`、`ReportExport.kt` | 纯函数 + `org.json` | 否 |
| 呈现层 | `content/Scene.kt`、`*Panel.kt`、`StageChrome.kt` | Compose（SDK 的 `Text`/`Canvas`） | 否，但要模拟器看效果 |
| 平台层 | `content/HomeStage.kt`、`ScrapeAudio.kt` | `spatial.core` 的 ECS / 音频 ECS | **是** |

设计上刻意把"能算的"和"只能看的"隔开：判定、对比、投影、导出、引导状态机都有单测（7 个文件 45 例），
它们在任何装了 JDK 17+ 的机器上都能跑。

---

## 1. 加一款镜头（约 5 分钟）

`LensSpec.models` 是一个 `listOf(...)`，追加一条即可：

```kotlin
LensModel(
    key = "135mm",                        // 唯一键，用于历史记录与选中态
    name = "135mm 长焦",                  // 左栏卡片主标题
    spec = "超长镜身 · 12 片 10 组",       // 左栏卡片副标题
    left = 290f, right = 950f,            // 镜身左/右端面 x（设计坐标系 1280×800）
    top = 326f, bottom = 534f,            // 镜身竖直范围
    elementCount = 7,                     // 画几片镜片
    wearProfile = listOf(8, 4, 62, 45, 30),  // 必须是 5 个值，顺序同 RegionId
    mountRepaired = false,
    oisRepaired = false,
)
```

几条硬约束：

- `wearProfile` 必须正好 5 个值，对应 `RegionId.entries` 的顺序（MOUNT / GLASS / APERTURE / AF_MOTOR / OIS）。
  少一个会在 `LensModel.regions` 里 `IndexOutOfBounds`。
- `left/right` 决定刮擦带范围：`skinLeft = left + 64f`、`skinRight = right - 44f`，两端留白是端盖和卡口。
  若 `right - left < 200f`，五个分区会窄到刮不开。
- 四款现有机型的 `left/right` 都在 300–940 之间，超出 280–960 会把镜身画出设计区。
- `elementCount` 只影响画面里的镜片层数，不参与判定。

改完验证：

```bash
./gradlew testDebugUnitTest   # LensSpecTest 会校验分区连续、不重叠、覆盖整条 skin 带
```

---

## 2. 把演示数据换成真实检测（这一步最重要）

**现状要说清楚**：`wearProfile` 是硬编码的预设值，代表"某次检测的结果"，不是真的测出来的。
`24mm 广角` 的 `listOf(34, 10, 26, 18, 30)` 是设计者写的，不是从镜头上读的。

这不是藏着的事实——README §八 和 `vibelab.yaml` 的 `review_notes` 都写明了。
但它是这个项目从"演示"走向"工具"的唯一门槛，所以扩展点留得很明确：

```kotlin
/** 检测层抽象：读出五个分区的磨损（0–100）。返回 null 表示读不到。 */
interface WearSource {
    suspend fun read(modelKey: String): List<Int>?
}
```

当前实现（桩）：

```kotlin
object PresetWearSource : WearSource {
    override suspend fun read(modelKey: String) = LensSpec.byKey(modelKey).wearProfile
}
```

**改动范围只有一处**：`LensModel` 的 `wearProfile` 从构造参数变成 `WearSource.read()` 的返回值。
下游全部是消费它的纯函数，一行都不用动——

- `LensRegion.basis` / `flagged` / `reasonText`（判定文案）
- `basisSummaryOf()`（报告顶部摘要）
- `wearIndexOf()`（双镜头对比指数）
- `InspectionRecordV2`（落盘 schema）
- `ReportExport`（txt/json 导出）

真实数据可以来自：

| 来源 | 能测什么 | 接入方式 |
|---|---|---|
| 手机/头显摄像头 + 视觉检测 | 镜片霉斑、镀膜划痕 | 一帧图像 → 五分区 ROI → 分类器输出 0–100 |
| 超声波/激光测距 | 卡口螺纹磨损深度 | 距离变化 → 换算磨损百分比 |
| 卖家提供的维修记录 | 拆修史（`repaired`） | 结构化字段直接映射，比视觉更可靠 |
| 同型号多次复检 | 磨损增速趋势 | 已有 `HistoryStore` 的历史序列，算斜率即可 |

注意：一旦接真实数据，`FLAG_THRESHOLD = 65` 这个阈值就不再是随手定的数，需要用样本标定。
`VerdictRules.kt` 里把它单独提成常量，就是为了让你只改一处。

---

## 3. 改判定规则

两个常量定义在 `VerdictRules.kt` 顶部：

```kotlin
const val FLAG_THRESHOLD = 65   // 磨损达到即进复查
const val REPAIR_IS_VETO = true // 拆修史一票制，无论磨损多少都复查
```

改动会**自动传播**到所有出口，因为它们都消费 `flagBasisOf()` 返回的同一个 `FlagBasis`：

- 屏幕上的每条复查文案（`FlagBasis.describe()`）
- 报告底部可展开的三条规则原文
- 导出的 txt / json（`basis.code` 机器码）
- 右栏「验收助手」的三问三答

`flagBasisOf()` 返回的 `FlagBasis.code` 是稳定契约：

| code | 含义 |
|---|---|
| `WEAR_AND_REPAIR` | 同时超阈值且有拆修史 |
| `WEAR_OVER_THRESHOLD` | 只有磨损超阈 |
| `REPAIR_HISTORY` | 只有拆修史（一票制） |
| `WITHIN_TOLERANCE` | 公差内 |

若你改了阈值，`VerdictRulesTest.kt` 里的期望值要一起改，否则 CI 会红——这是故意的，
让"改了规则却忘了同步测试"这件事无法悄悄发生。

---

## 4. 加一个分区（约 1 小时）

现在五个分区是写死的，因为有一处除法没有用 `entries.size`：

```kotlin
// LensSpec.kt:73
val slice = (skinRight - skinLeft) / 5f   // 改成 / RegionId.entries.size
```

改完加枚举项：

```kotlin
enum class RegionId(val displayName: String) {
    MOUNT("卡口螺纹"),
    GLASS("镜片组"),
    APERTURE("光圈叶片"),
    AF_MOTOR("对焦马达"),
    OIS("防抖组件"),
    ZOOM_CAM("变焦凸轮"),   // 新增
}
```

编译器会依次点出四处缺口，照提示补即可：

1. `RegionId.category` —— 新增项归光学件还是机械件
2. `LensModel.toleranceOf()` —— 公差值
3. `LensModel.freqOf()` —— 触觉基频（光学件中高频，机械件低频，保持这条规律）
4. `LensModel.rateOf()` —— 脉冲频率

还要手工改三处（编译器管不到）：

- 所有机型的 `wearProfile` 都要补成 6 个值
- 文案里的"五分区"字样：`grep -rn "五分区\|5 个分区" app/src/main`
- 单测 `LensSpecTest` 里对分区数的断言

---

## 5. 改触觉手感

唯一出口是 `LensRegion.hapticPattern()`：

```kotlin
fun LensRegion.hapticPattern(): HapticPattern {
    val level = (90 + wear * 1.5f).toInt().coerceIn(40, 255)  // 强度：磨损越大越重
    val duration = (30 + wear / 4).coerceIn(20, 120)          // 单次脉冲时长
    val interval = (1000f / pulseRateHz).toLong()             // 间隔：频率越高越密
    return HapticPattern(
        level = level,
        freqHz = hapticFreqHz,                                // 基频：精度等级
        durationMs = duration,
        intervalMs = interval,
        skipEvery = if (repaired) 3 else 0,                   // 每 3 拍跳 1 拍 = 拆修史
    )
}
```

这三行就是"把数据变成手感"的全部：**基频编码精度、强度编码磨损、跳拍编码拆修史**。

不要在别处直接调 `HandController.playHaptic`，否则三感同拍会失步——
视觉剖面、触觉脉冲、音频共振峰是同一条 `BeatClock` 节拍驱动的，
绕过它就变成了各响各的，而这正是这个作品想区别于其他验货 demo 的地方。

---

## 6. 改空间音频

`SpatialScrapeAudio` 是**实时 PCM 合成**，不是播放音频文件：

- 波形：手写 RBJ 带通 biquad（两级，`formantA` / `formantB`）模拟共振峰
- 音色：`SoundProfile(freqHz, wear, repaired, f1Hz, f2Hz, amHz)`
- 声像：一个 `ObjectAudioComponent` 点声源，随当前刮擦分区 `setPosition` 移动

**为什么不用音频文件**：刮擦是连续动作，手速、压力、位置都在变；
播放固定音频无法跟手，而且五个分区之间要无缝过渡，切文件必然爆音。

扩展点：

| 想改 | 改哪里 |
|---|---|
| 音色更"金属"或更"塑料" | `SoundProfile` 的 `f1Hz` / `f2Hz` 共振峰位置 |
| 加摩擦质感 | 噪声分量的带通中心频率与 Q 值 |
| 声源移动更明显 | `source` 的 `TransformComponent.setPosition` 里的位移系数 |
| 改采样率 | `SAMPLE_RATE` 常量（注意与 `AudioStreamConfig` 保持一致） |

---

## 7. 接自己的报告格式

导出现在是 txt + json，集中在 `ReportExport.kt`，格式模板也在那里。
要接 Excel，最省事的做法是加一个 CSV 出口：

```kotlin
fun renderCsv(records: List<InspectionRecordV2>): String =
    buildString {
        appendLine("时间,机型,结论,已检,复查,最大超阈,依据码")
        records.forEach { r ->
            appendLine(
                listOf(
                    r.timestamp, r.modelName, r.verdict.label,
                    "${r.readCount}/${r.totalRegions}", r.flaggedCount,
                    r.findings.filter { it.read }.maxOfOrNull { it.overBy } ?: 0,
                    r.findings.firstOrNull { it.flagged }?.code ?: "WITHIN_TOLERANCE",
                ).joinToString(",")
            )
        }
    }
```

schema v2 的字段定义在 `InspectionRecordV2.kt`，含时间戳、分区明细、`verdict`、结论句、
`wearDeltaFromPrevious`（与上一条的差值）、`newFlags`（本次新增的复查项）。
历史落盘在 `HistoryStore`（`org.json`，无额外依赖，50 条上限，损坏自动备份降级）。

---

## 8. 换皮肤

颜色、圆角、字号全在 `StageTheme.kt` 的令牌里，组件层不写死色值。
换一套令牌即可整体改观，不用碰任何一个 `Panel` 文件。

---

## 9. 没有头显也能验证

```bash
./gradlew testDebugUnitTest
```

| 测试文件 | 覆盖什么 |
|---|---|
| `LensSpecTest` | 五分区连续性、不重叠、覆盖整条刮擦带、几何边界 |
| `VerdictRulesTest` | 超阈判定、一票制、依据文案、摘要聚合 |
| `LensCompareTest` | 加权磨损指数、胜负判定（gap < 2 判平）、差值方向 |
| `InspectionRecordTest` | schema v2 序列化往返、与上一条的差值、新增复查项 |
| `TransformTest` | 3D 变换的逆向还原（俯仰旋转 + 水平压缩） |
| `PanelPoseTest` | 四面板位姿钳制边界 |
| `BeatClockTest` | 节拍间隔稳定性 |

这 45 例不需要模拟器、不需要头显，CI 上跑的就是它们（`.github/workflows/build.yml`）。

需要看画面的部分（刮擦剖面、面板布局、粒子、空间音频）必须上模拟器：

```bash
# 详见 README §5「在模拟器中运行」
```

---

## 10. 已知边界（扩展前先读这段）

- **检测层是桩**：见 §2。这不是缺陷，是刻意留出的接缝。
- **触觉强度未经真人校准**：`level = 90 + wear * 1.5` 是推算值，不是手感实测值。
- **空间音频左右定位未做真人听测**：声源位移与 HRTF 依赖 SDK 实现，模拟器听不出方位感。
- **对比指数的权重是启发式**（玻璃 1.35 / 光圈 1.2 / 马达 1.1，拆修罚 12 分），
  不是行业质检标准；它服务"两支里挑一支"的相对判断，不替代专业仪器。
- **3D 内容克制**：场景里只有光束、全息网格、投影，没有实体镜身 Mesh。
  这是设计选择（2D 手绘剖面的可控性高于 3D 模型），不是能力缺失。

---

Apache-2.0，随便改，改完不用回报。
