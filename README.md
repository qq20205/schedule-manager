# 日程管家

直接读写 **系统日历**（CalendarProvider）的 Android 日程管理 App，零第三方依赖。

## 功能

- 读取手机里所有日历账户已有的日程（含重复日程展开）
- 新建 / 编辑 / 删除，全部写回系统日历，其他日历 App 同步可见
- 按日期分组：今天 / 今天 / 昨天 / 具体日期
- 全天日程、跨天显示
- 标题 + 备注搜索
- 完成标记（仅本 App 内，不改系统数据）
- 选择写入的目标日历（记住上次选择）
- 深色 UI，适配 Android 15 edge-to-edge

## 权限

`READ_CALENDAR` / `WRITE_CALENDAR`，首次启动时申请。

## 构建

GitHub Actions 自动构建（`.github/workflows/android.yml`），产物在 Actions artifact 里。

```bash
gradle :app:assembleDebug
```

## 签名

固定签名 `keystore/schedule.jks`，debug 与 release 共用，保证后续版本可覆盖安装。
