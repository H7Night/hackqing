# AGENTS.md

## Android 打包版本

- 每次打包由 `app/build.gradle.kts` 按上海时区（Asia/Shanghai）的构建日期自动设置版本，Debug 和 Release 共用此规则。
- `versionName` 使用 `vYYYY.MM.DD`，`versionCode` 使用整数 `YYYYMMDD`。例如 2026 年 12 月 26 日打包为 `v2026.12.26` 和 `20261226`。
- 同一天重复打包沿用当日版本，跨日重新构建时自动更新。不要手改固定版本或从分支名推算版本。打包后核对产物中的版本名和版本码。
