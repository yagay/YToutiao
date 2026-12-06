# YToutiao / Y头条

今日头条 Android 的 Modern LSPosed API 102 增强模块。

## 0.1.0-alpha

- 包名 com.yagay.ytoutiao；仅今日头条正式版 com.ss.android.article.news 主进程。
- 17.6.9 APK 签名候选：传统 CellRef / Article 与 KMP ItemCell 统一适配。
- 信息流广告、直播、视频、问答、标题关键词、作者昵称过滤；默认保留全命中的页面。
- 文章广告容器隐藏、底部导航过滤为实验功能，未确认实际覆盖率；关闭文章广告后重启宿主恢复。
- 统一异常隔离，Remote Preferences，单展开设置界面，配置诊断分享；宿主运行日志查 LSPosed 或 adb logcat -s YToutiao。
- 锁定公开 YCommon 0.1.10 源码及主题，公共 UI 控件与 Hook 注册中心的迁移尚未完成。

## 安装与测试

安装 Debug APK，在支持 API 102 的 LSPosed 启用并勾选今日头条。打开 YToutiao，确认框架连接，启用总开关和需要的功能，保存。首次注入需强制停止并重开今日头条。优先测试信息流，实验选项逐项启用。底部导航仅接受真实 Tab ID，尚未提供自动枚举。

## 构建

JDK 17、Gradle 9.4.1、AGP 9.2.1、Android SDK 37：
```sh
python3 tools/checkout_common.py
gradle :app:testDebugUnitTest :app:assembleDebug
```

GitHub Actions 自动构建 ARM64 Debug，未通过的构建不视为可安装版本。原始宿主 APK 不包含于仓库。

## 验证边界

静态签名匹配不能证明实际调用链或真机效果。开屏广告、短剧/商城过滤、频道管理、播放增强、动态 DexKit 扫描与持久缓存、完整运行时诊断仍未接入。详细见 [docs/STATUS.md](docs/STATUS.md)。
