# GIF Drop · 1.0.0

Android 原生轻量工具，面向 X / Twitter 的公开 GIF 动图。无需账户、无广告、无第三方解析服务；程序直接向 X 的公开嵌入接口和媒体 CDN 发起请求。

## 使用流程
1. 在 X 中复制帖子链接，打开 GIF Drop 粘贴（或在分享菜单选择 GIF Drop）。
2. 默认选 GIF 动图，选择画质；点击“下载并保存”。
3. 完成后从相册打开 / 分享。GIF 保存到 Pictures/GIF Drop，原始 MP4 保存到 Movies/GIF Drop。

支持 https://x.com/用户名/status/数字、https://twitter.com/用户名/status/数字、/i/status/数字、/i/web/status/数字及 video.twimg.com MP4 / pbs.twimg.com GIF 直链。分享文字中提取第一个受支持链接。
帖子解析只选择第一份有可用下载版本的 animated_gif，优先其最高码率 MP4。普通视频帖不会被当作 GIF；直接 MP4 链接可根据用户选择转换。
X 往往把 GIF 作为 MP4 传输，因此 GIF 是本地重新编码而不是恢复上传者原始文件。原始文件选项保留 CDN 返回的格式与内容。GIF 默认 480 px 最长边、12 fps、RGB332 256 色、循环播放。高清 640 px / 15fps，省空间 320 px / 10fps。原始 GIF 直接保留，不重新编码。

## 构建
- Android Studio（支持 AGP 8.7.3）、JDK 17、Android SDK Platform 35
- Gradle 8.9
- 最低 Android 10（API 29）
- 首次安装开发依赖需要连接 Google Maven、Maven Central 和 Gradle 官方分发站。

解压后在 Android Studio 中打开本目录（settings.gradle 所在目录），同步 Gradle，选择 Build → Build APK(s)。
或使用已安装的 Gradle 8.9：
```bash
gradle :app:assembleDebug
```
APK 输出: app/build/outputs/apk/debug/app-debug.apk
这是未发布项目；正式版需另行保管签名密钥、配置 release 签名并测试。
项目未附带 Gradle Wrapper 二进制、Android SDK 或编译好的 APK。

## 模块
- MainActivity：原生中文单页、分享入口、格式及画质设置、进度、取消、打开和分享。
- Links：链接提取、域名限制、文件头识别。
- Downloader：公开嵌入元数据解析、限流/超时/大小控制、MediaMetadataRetriever 解码、MediaStore 保存与失败清理。
- GifEncoder：无第三方依赖的 GIF89a 编码器、LZW、无限循环。
- tests/CoreTest.java：可在 JDK 环境独立执行的核心测试。

## 边界
- 公开嵌入接口属于 X 的非稳定接口，公开帖子也可能返回空数据、限流或地区限制；不绕过登录、权限、隐私和付费访问。
- 需要设备网络能直接连接 X / twimg；当前版没有代理设置、批量下载、后台任务、t.co 短链或登录模块。
- 64 MB 文件限制，MP4 转 GIF 的最长时长 20 秒；更长原始视频可选原始格式。GIF 为有损 256 色重编码，转换可能耗时。
- 请保持应用在前台直至完成。旋转屏幕不主动重建页面；若系统杀死进程，任务不可恢复。
- 仅下载用户有权保存的媒体。尊重版权和平台规则。

## 已验证与待验证
独立 Java 核心测试实际执行通过；Pillow 解码生成的三帧 GIF，验证分辨率、帧数、循环和帧时长。Android SDK 与 Gradle 未安装且官方下载返回 403，未生成 APK、未安装真机测试。X 在线解析同样未在本环境请求验证；不应把此项目视为经过正式发布测试的版本。
