# 提交说明 · SUBMISSION

> 对应 PICO Space Program 2026 官方 FAQ 的三条硬性口径。**评分以 2026-12-19 09:00 锁定版本为准。**

---

## 一、仓库地址（提交表单要填的字符串）

```
https://github.com/muqiu-07/pico-lens-inspect
```

格式为 `https://github.com/{用户名}/{仓库名}`，与官方要求一致。

| 项 | 值 |
|---|---|
| Owner | `muqiu-07` |
| Repo | `pico-lens-inspect` |
| 默认分支 | `main` |
| 可见性 | **Public（公开）** |

### 为什么选公开仓库

官方口径是「所有提交项目均需关联 GitHub 仓库」；**私有仓库（Closed repo）需要额外向 PICO 分享 Deploy Key**，该 Key 仅用于把项目沉淀到 Vibe Lab 平台、作为用户云打包体验的必要步骤，PICO 不获取软件著作权。

本项目选择公开，原因是：

1. 提交表单只需填一个 URL，少一个「贴公钥」的环节，减少提交时出错概率；
2. Apache-2.0 已明确授权范围，公开不构成权利让渡；
3. 评委可直接点开仓库核对代码与文档，无需申请访问。

### 如果执意要改成私有（会多一步）

改成私有后**必须**补一个 Deploy Key，否则 PICO 侧无法访问，视为未提交。

```bash
# 1) 生成一对专用只读密钥（不要复用 ~/.ssh/id_ed25519）
ssh-keygen -t ed25519 -C "pico-vibe-lab-deploy" -f ~/.ssh/pico_deploy -N ""

# 2) 取公钥内容，粘到 GitHub
#    Repo → Settings → Deploy keys → Add deploy key
#    标题填 pico-vibe-lab，Key 填 pico_deploy.pub 的内容
#    ★ 「Allow write access」不要勾选（只读即可）
cat ~/.ssh/pico_deploy.pub

# 3) 把公钥文本一并填进赛事提交表单的 Deploy Key 栏
```

```bash
# 4) 仓库转私有（GitHub 网页 Settings → Danger Zone → Change visibility），或走 API：
curl -X PATCH -H "Authorization: Bearer $TOKEN" \
     -H "Accept: application/vnd.github+json" \
     https://api.github.com/repos/muqiu-07/pico-lens-inspect \
     -d '{"private":true}'
```

---

## 二、提交内容清单

赛事要求提交**作品提交链接 + 说明文档**。本仓库内对应的物料：

| 物料 | 位置 | 说明 |
|---|---|---|
| 源码 | `app/` | Kotlin + Compose，可直接 clone 后构建 |
| 构建说明 | `README.md` §五 | 含无真机的模拟器运行路径 |
| 演示录屏 | `docs/demo.mp4` | 54 秒，1920×1080（16:9 裁切拉近），5.3MB，模拟器实拍 + 章节字幕 |
| 证据截图 | `docs/figures/` | 主视觉 / 刮擦剖面 / 报告依据 / 双镜头对比 / 助手 / 拖动中的面板，共 6 张 |
| 功能与评分对照 | `README.md` §七 | 六维度逐项对应 |
| 持续集成 | `.github/workflows/build.yml` | 每次 push 自动跑 45 例单测并产出 debug APK |
| 已知限制 | `README.md` §八 | 主动声明无真机未验项，避免评委误判 |
| 开发过程 | `docs/internal/` | 阶段计划、验收手记、方案评估（可选阅读） |
| 许可 | `LICENSE` | Apache-2.0 |

### 演示视频的分段讲解（路演时按这个顺序讲）

| 时间 | 画面 | 讲解要点 |
|---|---|---|
| 0–3s | 标题卡 | 「镜头验收台：刮开镜筒，看见磨损，留下证据」 |
| 3–14s | 三步引导（刮镜身 / 拖面板 / 看结论） | 「第一次进来不用说明书，三步就把主流程走完」 |
| 14–22s | 待刮状态 + 分区公差与拆修标注 | 「每段都有公差和拆修标记，读满两成即记为已检」 |
| 22–37s | 镜身被刮开：剖面发光、五分区点亮到 5/5、松手愈合 | 「磨损不是读出来的，是刮出来的——表面让开才看得见内部」 |
| 37–44s | 右栏「横向对比」页签：A/B 两支、指数、五行差值 | 「同一套公差横向比两支，差值落在哪个分区一眼看到」 |
| 44–51s | 报告页逐条依据 + 面板拖动 → 撞界停住 → 复位 | 「每条结论都写明为什么，面板是实体但不会拖出视野」 |
| 51–54s | 结尾卡 | 「全程离线、本地规则推理、数据不出设备」 |

---

## 三、截止与更新规则

官方口径：**在 12 月 19 日上午 9:00 截止之前，可以多次更新作品提交链接和说明文档；截止后将锁定最终版本用于评审。**

据此，本项目的提交策略是：

- **12-19 09:00 前**：仓库可继续 push（`git push origin main` 即生效），表单里的 URL 与说明文档可反复覆盖，不必等定稿才交第一次。
- **建议提前 2 天（12-17 前）完成首次提交**，把 12-18 留作缓冲：真机补测若有结论，只改 README §八 与 §4.4，不动代码，风险最低。
- **锁版后不要再改**：任何 push 都会改变评分对象，与表单里填的说明文档对不上。

---

## 四、提交前自检清单

按顺序过一遍，全绿再点提交。

### 仓库侧

- [ ] `git status` 干净，无未提交改动
- [ ] `git log --oneline -1` 的 commit 就是你要评的版本
- [ ] 远端 `origin/main` 与本地 `HEAD` 一致（`git rev-parse HEAD` 与 `git ls-remote origin main` 比对）
- [ ] 仓库 Public（或 Private + Deploy Key 已加且表单已填公钥）
- [ ] 仓库描述与 topics 已填（影响评委第一印象）

### 内容侧

- [ ] `local.properties` **没有**被提交（含本机 SDK 路径）
- [ ] 无 token / keystore / `.jks` / `google-services.json` 泄漏
- [ ] 无 >50MB 的单文件（GitHub 单文件硬限 100MB）
- [ ] `README.md` 里的图片路径全部能显示（`docs/figures/*.jpg` 已入库）
- [ ] `docs/demo.mp4` 在网页上能直接播放（H.264 + faststart）
- [ ] LICENSE 与实际声明一致（Apache-2.0）
- [ ] 单测全绿：`./gradlew :app:testDebugUnitTest` → 45 例
- [ ] CI 最近一次 `build` 通过（README badge 为绿）
- [ ] 构建通过：`./gradlew :app:assembleDebug`
- [ ] release 产物已签名：`apksigner verify --print-certs app-release.apk` 显示 `CN=LENS VERDICT`（keystore 不入库）

### 表单侧

- [ ] 仓库地址填 `https://github.com/muqiu-07/pico-lens-inspect`（不要带 `.git`、不要带分支路径）
- [ ] 若私有：Deploy Key 公钥已粘贴
- [ ] 说明文档链接指向仓库 README 或单独文档
- [ ] 提交后记下**提交时间**，锁版前每次更新都确认表单里的 URL 仍可访问（未登录窗口打开一次）

---

## 五、从零复现（评委或二次开发者）

```bash
git clone https://github.com/muqiu-07/pico-lens-inspect.git
cd pico-lens-inspect

# 建 local.properties，写本机 SDK 路径
echo "sdk.dir=/path/to/Android/Sdk" > local.properties

export JAVA_HOME=/path/to/jdk17
./gradlew :app:testDebugUnitTest :app:assembleDebug

pico-cli emulator start --avd Pico_Emulator_6_2 --yes
adb wait-for-device
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb shell am start -n com.example.lensinspect/.platform.LaunchActivity
```

首启无需任何操作：三步引导各 6.5 秒自动推进，随后自动刮完五个分区 → 生成报告 → 切到对比页 4.8 秒 → 回到报告并演示面板位姿。再次进入（已完成引导）时自动演示提前到第 9 秒开始。
