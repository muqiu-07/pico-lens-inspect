# AI 镜头验收台

PICO 空间应用：手指刮过二手镜身，表面让开、剖面发光，触觉、听觉、视觉在同一拍点上编码这段磨损，最后生成一份可导出的验收报告。

## 构建与运行

```powershell
$env:JAVA_HOME="D:\JDK"
.\gradlew.bat :app:testDebugUnitTest :app:assembleDebug --offline
adb install -r app\build\outputs\apk\debug\app-debug.apk
adb shell am start -n com.example.lensinspect/.platform.LaunchActivity
```

无新增第三方依赖，数据仅用 Android 内置 `org.json` 落盘到 `filesDir`。

## 三感同拍

- 触觉、节奏柱、剖面孔洞波纹共享一个 `BeatClock`：以 `t0 + n * intervalMs` 的绝对时间对齐，不用 `delay(intervalMs)` 累加。
- 节奏柱高度 = 磨损归一化（`0.35 + wear/100 * 0.65`），颜色三态：待检灰 / 已读青 / 复查橙。
- 松手后音频保留 250ms、τ≈320ms 的振铃尾音，不留硬切。

## 刻意可听化映射（×4）

代码里的音高常数 **保持不变**：音高 = 触觉基频 ×4，刻意抬到人耳中频段，方便盲听区分五个分区。
这是一份人为设计的听感映射，不代表真实声学频响。

| 分区 | 触觉基频 | 听感音高 | 双共振峰 | 调幅 |
|---|---|---|---|---|
| 卡口螺纹 MOUNT | 90 Hz | 360 Hz | 1.8k / 3.2 kHz | — |
| 镜片组 GLASS | 320 Hz | 1.28 kHz | 4.0k / 6.0 kHz | — |
| 光圈叶片 APERTURE | 260 Hz | 1.04 kHz | 2.4k / 4.8 kHz | — |
| 对焦马达 AF_MOTOR | 200 Hz | 800 Hz | 900 / 1.6 kHz | 7 Hz |
| 防抖组件 OIS | 150 Hz | 600 Hz | 600 / 1.2 kHz | 5 Hz |

## 已知限制

- 无 PICO 真机，触觉强度与真实 passthrough 只在模拟器验证代码路径。
- 磨损与拆修数据为演示数据。
