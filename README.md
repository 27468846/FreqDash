# FreqDash

Root 环境下的安卓游戏悬浮频率仪表盘，复刻红魔/努比亚游戏空间侧边栏样式：左侧 CPU 主频（GHz）、右侧 GPU 频率（MHz），四档配色可点按切换。

## 功能

- 悬浮窗实时读取内核节点，展示 CPU 最高大核当前主频（GHz）与 GPU 当前频率（MHz）
- 四档配色：节能（青）/ 均衡（黄）/ 性能（红）/ 觉醒（亮红），点按悬浮条循环切换，拖动可移动位置
- 前台 Service 保活，通知栏常驻
- 节点自动探测：优先 `/sys/class/devfreq/*/cur_freq`，高通 kgsl 节点兜底；不可读时走 root 进程 `cat` 兜底

## 环境要求

- Android 7.0（API 24）及以上
- **已 Root**（节点权限最全；未授权时部分当前频率可能读不到，只显示峰值或 `--`）
- 天玑 / 骁龙 / 麒麟（Mali、Immortalis、IMG、高通 Adreno）GPU 节点均做了匹配，个别机型若 GPU 读数为空，需在 `CpuGpuReader` 里补对应 devfreq 路径

## 权限说明

| 权限 | 用途 |
|---|---|
| `SYSTEM_ALERT_WINDOW` | 游戏内悬浮窗叠加 |
| `FOREGROUND_SERVICE` / `FOREGROUND_SERVICE_SPECIAL_USE` | 前台保活持续刷新读数 |
| `POST_NOTIFICATIONS` | 保活通知 |
| Root | 读取普通应用不可见的频率节点 |

## 本地构建

需要 JDK 17、Android SDK 34、Gradle 8.9：

```bash
gradle assembleDebug --no-daemon
# 产物：app/build/outputs/apk/debug/app-debug.apk
```

或直接推送到 GitHub，由 Actions 自动出 Debug APK（见 `.github/workflows/build-apk.yml`），在 Artifacts 里下载 `FreqDash-debug-apk`。

## 目录结构

```
app/src/main/
├── AndroidManifest.xml
├── java/com/freqdash/app/
│   ├── MainActivity.java      # 权限申请、启停悬浮窗
│   ├── FloatingService.java   # 悬浮窗、拖动、轮询、配色
│   ├── CpuGpuReader.java      # CPU/GPU 节点读取与单位换算
│   └── PowerMode.java         # 四档配色枚举
└── res/
    ├── layout/overlay.xml      # 悬浮仪表盘布局
    ├── layout/activity_main.xml
    └── drawable/               # 圆环、图标
```

## 已知限制

- 性能档位目前只切换配色与标签，**不直接接管系统调度**；要真正锁频/调压需另接内核节点写入。
- 天玑 GPU 若厂商未导出 devfreq 频率节点，MHz 会显示 `---`，属节点缺失，非 App 故障。
- 悬浮窗默认不抢焦点，不影响游戏触控；如需点击面板内控件，可调整 `FloatingService` 里的窗口 flags。
