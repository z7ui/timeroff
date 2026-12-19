# 72h 计时器关闭 · TimerOff

**只关掉 Android「72 小时强认证」计时器的 LSPosed 模块。**

当前版本：1.0.2 / versionCode 3（App 页面显示版本号，内置检查更新、源码/博客/更多应用和 LSPosed 管理器入口）。

三星 One UI 8 实测适配；同时兼容 AOSP 的参数顺序。适用于 Android 11+（API 31+，取决于 LSPosed）。

## 它做什么

Android 默认要求：如果 72 小时内没有用 PIN / 图案 / 混合密码解锁过，就必须重新输一次主密码，指纹/人脸会被临时停用。  
这个模块在 `system_server` 里拦截：

```text
com.android.server.locksettings.LockSettingsStrongAuth
  rescheduleStrongAuthTimeoutAlarm(...)
```

不调用原方法，系统就不会 `AlarmManager.setExact(..., "LockSettingsStrongAuth.timeoutForUser", ...)`，72h 到点不再触发 `requireStrongAuth(STRONG_AUTH_REQUIRED_AFTER_TIMEOUT /* 0x10 */, userId)`。

**首次开机/重启后的密码解锁仍然保留**；DPM、企业策略、Secure Lock Device、指纹变更等其它强认证来源也不动。只取消“72 小时没输密码就强制再输一次”这条超时。

## 为什么不是直接装原版 FreeUnlock

One UI 8 (SM-S9380 / Android 16 / SDK 36) 上方法签名为：

```java
public final void rescheduleStrongAuthTimeoutAlarm(int userId, long strongAuthTime)
```

AOSP Android 11–16 是：

```java
private void rescheduleStrongAuthTimeoutAlarm(long strongAuthTime, int userId)
```

参数顺序相反。原版 FreeUnlock 按 `(long, int)` 写死参数，在 One UI 8 上解析不到方法，注入会失败。本模块按参数类型反射查找，先试 `(int, long)`，再试 `(long, int)`。

## 安装

1. 需要 **LSPosed（支持 libxposed API 102；实测 LSPosed 2.2.1）**，模块已声明 `scope.list = system`。
2. 安装 Release APK。
3. LSPosed 管理器里启用「72h 计时器关闭」；作用域固定为「系统框架」。
4. 重启手机，解锁一次。
5. LSPosed 日志过滤 tag `TimerOff` 应看到：
   - `hook installed: ... rescheduleStrongAuthTimeoutAlarm(int,long)`
   - `blocked rescheduleStrongAuthTimeoutAlarm args=[0, ...]`
6. 验证：解锁后（不再出现约 72 小时后的到期闹钟）

```bash
adb shell "dumpsys alarm | grep -c LockSettingsStrongAuth.timeoutForUser"
```

应为 `0`。

## 回滚

- LSPosed 管理器取消勾选本模块 → 重启；
- 或卸载 APK → 重启；
- 极端情况：KernelSU 开机安全模式禁用模块。模块不改系统文件、不写持久化配置、不申请任何权限。

## 代价

它确实降低了安全性：只要设备一直用指纹/人脸解锁，就可以无限期不输入主密码。手机被盗且处于解锁状态时，生物识别保护比主密码弱。  
不要在不接受这个取舍的设备上装。

## 构建

```bash
./gradlew --offline :app:assembleRelease
```

正式包使用 `keystore/keystore.properties` + `keystore/*.jks`（都不入库）；没有 keystore 时会自动退回 debug 签名，**debug 签名只用于本地测试，不要分发**。

## 文件

- `app/src/main/java/com/z7ui/timeroff/ModuleEntry.java`：唯一的 hook
- `app/src/main/res/values/strings.xml`：模块说明
- `META-INF/xposed/{module.prop,scope.list,java_init.list}`：libxposed 102 模块清单

作者：z7ui · 许可证：WTFPL
