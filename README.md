# KK Music

纯净无广告、黑胶暗房美学的原生 Android 个人音乐播放器（**3.3 MB Release APK · 0 广告 · 0 追踪 · 0 后台定时唤醒**）。

采用 **黑胶暗房（Vinyl Amber）** 视觉系统与 **Google Material 3 高对比度暗夜模式**，配合拟真黑胶唱机、实景封面模糊背景与全套定制矢量图标，与 [KK Calendar](https://github.com/gengshenchen/kkcalendar) 同源极简设计理念。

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
- **三源开放免费在线曲库（Audius · Openverse/Jamendo · Internet Archive）与社区乐评**
  - 免服务器、免注册 Key，可在「发现 → 在线曲库」直接浏览流派、并发流式搜歌（支持繁简归一化去重、分源筛选、10 分钟缓存与最近搜索记录），并接入 512 MB 边听边缓存。
  - 播放在线曲库曲目时，播放页支持查看官方社区乐评、作者点赞标记及评论时间戳跳转。
- **合规零广告网络收音机（闽南语 · 福建 · 台湾直达）**
  - 底部独立「收音机」Tab，配备精密 FM/AM 调频刻度盘（支持手指拖动刻度搜台、上下切台、一键收藏与定时关闭）。
  - 置顶 **闽南语 / 福建本地 / 台湾电台** 三大实测直达分区（宝岛联播网、台海之声、中广流行/乡亲/音乐、飞碟联播网、飞扬调频、福建全省各地市台等），支持 0 秒瞬开 + Radio Browser 实时聚合 + 自动修复国内电台 HTTPS 握手超时，并支持手动「+ 添加频点」粘贴任意 `.m3u8 / .mp3 / .aac` 直播流；直播电台绕过缓存、暂停立即断流省电。
  - **开源播客 RSS 2.0**：支持粘贴任意标准 RSS 地址订阅（内置公开源一键试听），播放每 10 秒及暂停/切集时自动保存断点续播位置。
- **AndroidX Media3 现代音频引擎**
  - 支持系统通知栏、锁屏控件、蓝牙耳机线控与车机 AVRCP；支持音频焦点、拔耳机自动暂停、顺序 / 单曲 / 随机播放模式、播放队列管理与睡眠定时关闭。
- **Jetpack Glance 桌面播控小组件（`4×2` & `2×2`）**
  - 响应式 DataStore 状态驱动，桌面点击播放/暂停/切歌即时刷新图标色彩与曲目文字；支持冷启动自动从最近历史恢复队列开播，锁屏/蓝牙外部控制同步联动。
- **黑胶暗房美学与拟真唱机体验**
  - Android 12+ 默认开启 **Material You 跟随壁纸配色**，主界面、播放页遮罩与桌面小组件（4×2 / 2×2）随壁纸主色自动切换；设置页提供「跟随壁纸配色」开关，关闭即恢复黑胶暗房配色。
  - 采用暖炭黑阶梯表面（`#181614` / `#24201C` / `#2F2A24`）＋ 高对比度象牙白文字（`#F7F3EC` / `#C4B9AC`）＋ 暖琥珀强调色（`#E5AE65`），同时提供清爽的纸白浅色模式。
  - **拟真黑胶唱机**：支持播放页黑胶唱片**左右滑动切换上一首 / 下一首**、匀速旋转黑胶唱片、带金属反光与精准落位的贝塞尔唱针动画，以及电台三态直播脉冲频谱面板。
  - **实景封面高斯模糊背景**：依据真实专辑封面生成全屏 `85dp` 硬件模糊氛围背景（无封面时自动呈现协调的琥珀暗房底色），兼顾沉浸感与文字可读性。
  - 全套 `1.65dp` 定制矢量播控图标与遵循 Google Material 3 规范的纯矢量自适应应用图标。

---

## 与传统商业音乐客户端体积/纯净度对比

| 维度 | 传统商业大厂包（参考 v9.6.43） | **KK Music v1.5.0** |
| --- | --- | --- |
| Release APK 体积 | ~199 MB（解压 435 MB） | **3.3 MB**（解压 ~5.9 MB） |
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
