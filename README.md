# KK Music

纯净无广告、莫兰迪留白美学的原生 Android 个人音乐播放器（**3.1 MB Release APK · 0 广告 · 0 追踪 · 0 后台定时唤醒**）。

与 [KK Calendar](https://github.com/gengshenchen/kkcalendar) 同源设计语言，默认采用 **莫兰迪 · 鼠尾草（Morandi Sage）** 视觉系统，内置亮/暗双模式与 4 套艺术画派主题。

---

## 核心特性

- **本地 Hi-Fi 无损曲库**
  - 仅申请必要音频读取权限（`READ_MEDIA_AUDIO`），绝不触碰相册、通讯录或位置信息。
  - 支持 `FLAC / ALAC / WAV / MP3 / OPUS / AAC / OGG` 扫描、**歌曲 / 专辑 / 歌手 / 文件夹**四维浏览、短音频时长过滤（0 / 15 / 30 / 60s）与即时搜索。
  - 自动匹配同目录同名 `.lrc` 歌词（智能识别 UTF-8 / GBK/GB18030 中文编码，支持双语翻译合并、点击跳转与 `±0.5s` 偏移微调）。
- **私有云无损音乐直连（512 MB 边听边缓存）**
  - 原生支持 **Navidrome / OpenSubsonic**（MD5 `salt + token` 安全认证、曲库搜索、原码流直出、服务端同步歌词）。
  - 原生支持 **WebDAV**（群晖 / 飞牛 fnOS / Alist / Nextcloud / 坚果云多级目录浏览与 Basic Auth）。
  - 基于稳定 `customCacheKey` 的 512 MB LRU 音频流缓存，二次播放秒开。
- **合规零广告在线音频源**
  - **全球免费网络电台（Radio Browser API）**：内置「国内电台」精选（含 CNR-3 音乐之声、清晨音乐台、AsiaFM 等）与 Lo-Fi / 古典 / 爵士 / 纯钢琴 / 氛围等全球标签；原生支持 **HLS（`.m3u8`）**、Icecast / Shoutcast 与 `.pls/.m3u` 解析；直播电台绕过文件缓存、暂停立即断流省电省流量。
  - **开源播客 RSS 2.0**：支持粘贴任意标准 RSS 地址订阅（内置公开源一键试听），播放每 10 秒及暂停/切集时自动保存断点续播位置。
- **AndroidX Media3 现代音频引擎**
  - 支持系统通知栏、锁屏控件、蓝牙耳机线控与车机 AVRCP；支持音频焦点、拔耳机自动暂停、顺序 / 单曲 / 随机播放模式、播放队列管理与睡眠定时关闭。
- **Jetpack Glance 桌面播控小组件（`4×2` & `2×2`）**
  - 响应式 DataStore 状态驱动，桌面点击播放/暂停/切歌即时刷新图标色彩与曲目文字；支持冷启动自动从最近历史恢复队列开播，锁屏/蓝牙外部控制同步联动。
- **艺术美学与暗夜模式**
  - 默认 **莫兰迪 · 鼠尾草**，设置页支持一键切换 **吴冠中 · 水墨朱砂**、**宋画 · 汝窑天青**、**原研哉 · 素白极简** 与 **跟随系统（Material You）**；播放页支持可选低饱和封面氛围晕染。

---

## 与传统商业音乐客户端体积/纯净度对比

| 维度 | 传统商业大厂包（参考 v9.6.43） | **KK Music v1.0.0** |
| --- | --- | --- |
| Release APK 体积 | ~199 MB（解压 435 MB） | **3.1 MB**（解压 ~5.8 MB） |
| DEX / 类数量 | 21 DEX / 181,875 类 | **1 DEX / ~5,400 类** |
| 第三方广告 / 追踪 / 直播库 | 大量广告、直播 RTC、美颜、热更新包 | **0 广告 · 0 追踪 · 0 商业 SDK** |
| 声明权限 | 80+ 项 | **仅音频读取 / 网络 / 媒体播放必需权限** |

---

## 技术栈

- **语言与界面**：Kotlin 2.1 · Jetpack Compose · Material 3 · Coil 3 · AndroidX Palette
- **音频引擎**：AndroidX Media3 1.6.1（ExoPlayer + HLS + MediaSession + OkHttpDataSource + SimpleCache）
- **本地存储**：Room 2.7（KSP）· Preferences DataStore 1.1
- **桌面小组件**：Jetpack Glance AppWidget 1.1
- **最低系统**：Android 8.0（API 26），`compileSdk 36` / `targetSdk 35`

---

## 本地构建

```bash
# 运行单元测试（LRC 双语歌词 / Subsonic 认证 / WebDAV XML / 播客 RSS）
./gradlew testDebugUnitTest --no-daemon

# 构建 R8 混淆与资源裁剪后的 Release APK
./gradlew assembleRelease --no-daemon
```

产物位于 `app/build/outputs/apk/release/app-release.apk`，或在 [Releases](https://github.com/gengshenchen/kkMusic/releases) 页面直接下载 CI 自动构建的 APK。

---

## 合规与隐私声明

KK Music 是一款纯粹的个人离线及自托管媒体播放器，不包含任何广告、统计埋点或 DRM 破解/闭源平台抓取逻辑。所有网络请求均仅发往用户主动配置的私有服务器、社区公益 Radio Browser API 及用户主动订阅的公开 RSS 地址。

## License

[MIT License](LICENSE)
