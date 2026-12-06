# YToutiao / Y头条
Modern API 102 Android module for 今日头条 17.6.9 (com.ss.android.article.news), package com.yagay.ytoutiao. ARM64, minSdk 31, SDK 37, pinned YCommon 0.1.10.
## 0.2.0-candidate
Seven development areas advanced, not feature-complete. Feed filters, experimental splash and article ad cleanup, series/novel/short-video filtering, exact tab/channel rules, native reading selection, background/video/search ad diagnostic probes, shared resolution and limited automatic hook repair, common theme and settings page. All modification switches default off. Read [STATUS](docs/STATUS.md) before testing.
Enable in LSPosed, select official host, enable module and desired switches in YToutiao, save, force-stop host once, then refresh feeds. Log tag YToutiao. Search/video ad blocking, background override, full media session, persistent mapping, precise drama/shop filters and full host diagnostic export are not implemented.
Build with JDK 17, SDK 37, Gradle 9.4.1: python3 tools/checkout_common.py; gradle :app:testDebugUnitTest :app:assembleDebug. No original APK redistributed.
