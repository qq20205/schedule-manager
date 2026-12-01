# 日程管家

纯本地 Android 日程管理 App，零第三方依赖（原生 View + SQLite）。

## 功能

- 新建 / 编辑 / 删除日程
- 完成标记（点右侧圆圈切换，完成后灰色划线）
- 按日期分组，今天 / 明天 / 昨天 / 具体日期
- 全天日程
- 标题 + 备注搜索
- 显示 / 隐藏已完成，一键清空已完成
- 深色 UI，适配 Android 15 edge-to-edge

## 构建

GitHub Actions 自动构建（`.github/workflows/android.yml`），产物在 Actions artifact 里。

本地构建需 Android SDK + Gradle 8.9：

```bash
gradle :app:assembleDebug
```

## 签名

固定签名 `keystore/schedule.jks`，debug 与 release 共用，保证后续版本可覆盖安装。
