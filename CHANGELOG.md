# Changelog

All notable changes to **KK Music** will be documented in this file.

## [1.0.0] - 2026-12-16

### Added
- **本地 Hi-Fi 曲库**：MediaStore 音频扫描、歌曲 / 专辑 / 歌手 / 文件夹四维浏览、即时搜索、短音频阈值过滤与同目录 `.lrc` 双语歌词（自动识别 UTF-8 / GB18030）。
- **私有云直连**：原生支持 **Navidrome / OpenSubsonic**（MD5 salt+token 安全认证、搜索、原码流与远程歌词）及 **WebDAV** 多级目录浏览，配合 512 MB LRU 稳定 `customCacheKey` 边听边缓存。
- **零广告电台与开源播客**：集成 Radio Browser API（国内电台精选 + 全球分类 + 收藏）与开源 RSS 2.0 播客订阅（自动断点续播与暂停立即落盘）。
- **Media3 音频引擎**：支持 FLAC/WAV/MP3/OPUS/AAC 与 **HLS (`.m3u8`)** 直播流；直播电台独立直连绕过缓存且暂停即断流省电；支持锁屏/通知栏/蓝牙车机播控、睡眠定时、队列弹窗与清晰错误提示。
- **莫兰迪美学与定制图标**：默认「莫兰迪 · 鼠尾草」视觉，内置 4 套艺术画派主题 + Material You、亮/暗双模式、播放页封面低饱和微晕染与 Nano Banana 定制自适应黑胶图标。
- **Jetpack Glance 桌面小组件**：`4×2` 播控卡片与 `2×2` 极简唱片卡片，采用 DataStore 响应式流即时更新图标与曲目信息，支持冷启动历史恢复开播与锁屏/蓝牙控制联动。
- **核心单元测试**：覆盖 LRC 双语歌词解析、Subsonic MD5 令牌、WebDAV PROPFIND XML 与 Podcast RSS 2.0 解析（8/8 通过）。
