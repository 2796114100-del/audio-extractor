# 音频提取 App — 设计文档

日期：2026-08-24
状态：已批准开工

## 产品定位
睡前听视频内容但不想看视频 → 把视频选段提取成纯音频（m4a），在 App 内像音乐软件一样管理播放。

## 核心流程
- 提取：系统文件选择器选视频 → 预览播放 → 双滑块选起止时间 → 提取 m4a 音频 → 入曲库 → 锁屏播放
- 导入：系统文件选择器直接选音频（mp3/m4a/wav/flac/ogg 等）→ 复制进曲库（不转码，原样保留）
- 收藏夹：像音乐 App 一样建分类，曲目可加入多个收藏夹，按收藏夹播放

## 功能清单
- **提取**：SAF 选视频；Media3 Player 全屏预览；时间轴双滑块（±1s 微调）；Media3 Transformer 提取音频（同编码快速拷贝，否则重编码 AAC 192kbps）
- **导入音频**：SAF 音频选择器（mime audio/*），原文件复制进 App 私有目录，自动读时长/标题
- **曲库**：深色底 + 渐变强调色卡片列表（封面缩略图、标题、时长）；空状态引导；长按菜单：加入收藏夹 / 重命名 / 保存到设备（SAF 导出）/ 删除
- **收藏夹**：创建 / 重命名 / 删除；收藏夹内曲目列表；点收藏夹按其中曲目顺序播放
- **播放器**：迷你播放条 + 全屏播放页；锁屏/后台播放（MediaSessionService 前台服务 + 通知栏媒体控制）；播放模式：列表循环 / 单曲循环 / 随机；定时关闭：15/30/45/60 分钟/自定义/关闭，到点暂停保留进度；**无倍速**（用户要求去掉）
- **视频素材不留存**：App 只持有 URI 引用，不复制视频文件；仅提取的音频存 App 私有目录

## 技术栈
- Kotlin + Jetpack Compose + Material 3（深色主题 + 渐变强调色）
- Media3：ExoPlayer（预览+播放）、Transformer（提取）、MediaSessionService（锁屏）
- minSdk 26 / targetSdk 34
- 权限：无存储权限（SAF + App 私有目录）；前台服务权限（FOREGROUND_SERVICE + mediaPlayback）

## 界面结构
1. 曲库页（首页）：Tab「曲目 / 收藏夹」；FAB 弹底部菜单：提取视频 / 导入音频；悬浮迷你播放条
2. 提取页：选文件 → 预览（时间轴双滑块）→ 提取进度 → 完成
3. 播放页：封面、进度条、控制按钮、模式切换、定时关闭、收藏夹添加、返回

## 目录结构
```
app/src/main/java/com/audioextractor/app/
  MainActivity.kt
  data/AudioLibrary.kt        # 曲库+收藏夹存储（JSON 元数据 + 私有目录音频文件）
  data/Models.kt              # AudioItem / Collection 数据模型
  extract/ExtractScreen.kt    # 选文件+预览+时间轴+提取
  extract/Extractor.kt        # Transformer 封装
  library/LibraryScreen.kt    # 曲库（Tab 曲目/收藏夹）+ 导入
  player/PlayerScreen.kt      # 播放页
  player/PlaybackService.kt   # MediaSessionService + 前台服务 + 定时关闭
  ui/theme/                   # 深色主题 + 渐变
```

## 交付
本机装 JDK17 + Android SDK + Gradle，`gradle assembleRelease` 产出 APK，用户安装到手机。
