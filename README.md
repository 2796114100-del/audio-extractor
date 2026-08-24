# 音频提取 Audio Extractor

睡前听视频内容的好帮手：把视频选段提取成纯音频（m4a），App 内音乐软件式管理，支持锁屏播放、播放顺序、定时关闭。

## 功能

- 🎬 **视频提取音频**：系统文件选择器选视频 → 全屏预览 → **打点截取**（播放到想要的位置打点，设为起/终）+ 双滑块精调 → 提取 m4a 纯音频（AAC 源快速拷贝不重编码）
- 📥 **直接导入音频**：mp3 / m4a / wav / flac 等原样导入
- 📂 **收藏夹**：像音乐 App 一样建分类，长按曲目或播放页添加，按收藏夹播放
- 🎧 **播放器**：深色 + 紫青渐变主题；封面缩略图自动取视频帧
- 🔒 **锁屏播放**：MediaSessionService 前台服务，通知栏媒体控制，划掉 App 继续播（睡前场景）
- 🔁 **播放模式**：列表循环 / 单曲循环 / 随机
- ⏰ **定时关闭**：15/30/45/60 分钟 / 自定义，到点自动暂停保留进度
- 💾 **保存到设备**：长按曲目导出，系统对话框选位置
- 🔐 **零存储权限**：SAF 文件选择 + App 私有目录（Android 11+ 全程无权限弹窗）

## 技术栈

Kotlin · Jetpack Compose (Material 3) · Media3 (ExoPlayer / Transformer / MediaSession) · Gradle 8.9 · AGP 8.5.2 · minSdk 26 / targetSdk 34

## 构建

```bash
# 1. 准备签名（可选，默认 release 需要）
#    在项目根目录创建 keystore.properties：
#    storeFile=../keystore/audioextractor.jks
#    storePassword=xxx
#    keyAlias=xxx
#    keyPassword=xxx

# 2. 出包
./gradlew :app:assembleRelease   # 或 assembleDebug（无需签名）
# 产物：app/build/outputs/apk/release/app-release.apk
```

`keystore/`、`keystore.properties`、`local.properties` 均不入库，换机器构建时自行准备。

## 界面

深色主基调，紫罗兰 → 青蓝渐变强调色。三个页面：曲库（曲目 / 收藏夹双 Tab + 迷你播放条）、提取（预览 + 打点时间轴）、播放页。
