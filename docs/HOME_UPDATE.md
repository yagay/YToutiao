# Shared homepage and official module updates

YToutiao 0.20.0 uses YCommon 0.2.14 detailedDashboardHome rather than a private UI copy. Client install status, actual version, package, static reference 17.6.9, runtime evidence, open/restart/export, refresh and update status use the existing settings shell. Right-top refresh retains the unsaved-draft protection. The reference is not a device-tested support claim.

The common module updater checks the public yagay/YToutiao repository release channel when the settings Activity starts (six-hour throttle per Activity instance) and on manual request. It never starts a host service or silently installs. A missing or invalid release manifest cannot authorize downloading an APK.

A formal release must contain both:
- YToutiao-release.apk (non-debuggable, signed with the installed release signing certificate)
- latest.json (generated from the same signed file)

Use `python3 tools/generate_update_manifest.py YToutiao-release.apk --aapt /path/to/aapt --apksigner /path/to/apksigner --notes changelog.txt`. The tag must be v followed by the manifest versionName. Publish both assets together as a normal release, not a prerelease or draft. No signing credentials or publishing action are needed to build Debug. Never invent a manifest or distribute a Debug file through the formal channel.

Downloads follow only allowlisted HTTPS release hosts, require a newer versionCode, verify size, SHA-256, package, version and installed signer before handing the APK to Android's installer. Signature mismatch and missing install permission block installation. FileProvider exposes only module-update cache. No formal release was created by the homepage refactor; the update channel is usable once signed release assets are published. Device validation and CI are separate.
