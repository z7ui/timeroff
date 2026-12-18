package com.z7ui.timeroff;

import android.util.Log;

import java.lang.reflect.Method;

import io.github.libxposed.api.XposedInterface;
import io.github.libxposed.api.XposedModule;
import io.github.libxposed.api.XposedModuleInterface;

/**
 * TimerOff —— 最小 libxposed API 102 模块。
 *
 * <p>只做一件事：在 system_server 中拦截
 * {@code com.android.server.locksettings.LockSettingsStrongAuth#rescheduleStrongAuthTimeoutAlarm}，
 * 让系统不再调度「72 小时强认证」闹钟（STRONG_AUTH_REQUIRED_AFTER_TIMEOUT）。</p>
 *
 * <p>已确认的签名差异（2026-12，SM-S9380 / One UI 8 / Android 16 / SDK 36）：</p>
 * <ul>
 *   <li>三星 One UI 8 实际字节码：{@code public final rescheduleStrongAuthTimeoutAlarm(int userId, long strongAuthTime)}</li>
 *   <li>AOSP Android 11–16（含 android16-release）：{@code private void rescheduleStrongAuthTimeoutAlarm(long strongAuthTime, int userId)}</li>
 * </ul>
 * <p>因此这里按「参数类型」反射查找，两种顺序都尝试；找不到就只记日志、不安装任何 hook。</p>
 *
 * <p>原方法职责：取消该用户旧的 StrongAuthTimeoutAlarmListener，计算
 * {@code nextAlarmTime = strongAuthTime + DevicePolicyManager.getRequiredStrongAuthTimeout(null, userId)}，
 * 然后 {@code AlarmManager.setExact(ELAPSED_REALTIME_WAKEUP, nextAlarmTime, "LockSettingsStrongAuth.timeoutForUser", alarm, mHandler)}；
 * 闹钟到点后只会调用 {@code requireStrongAuth(STRONG_AUTH_REQUIRED_AFTER_TIMEOUT, userId)}。
 * 这里直接吞掉该调用（返回 null 即 void 返回），定时器从源头消失。</p>
 *
 * <p>开关完全由 LSPosed 管理器负责：取消勾选模块并重启即恢复原生行为，模块自身不注册广播、不写文件、不申请权限。</p>
 */
public final class ModuleEntry extends XposedModule {

    private static final String TAG = "TimerOff";
    private static final String TARGET_CLASS = "com.android.server.locksettings.LockSettingsStrongAuth";
    private static final String TARGET_METHOD = "rescheduleStrongAuthTimeoutAlarm";
    /** API 102：稳定的 hook id，热重载/替换时按 id 原子替换。 */
    private static final String HOOK_ID = "timeroff.rescheduleStrongAuthTimeoutAlarm";

    @Override
    public void onSystemServerStarting(XposedModuleInterface.SystemServerStartingParam param) {
        try {
            Class<?> targetClass = loadTargetClass(param.getClassLoader());
            if (targetClass == null) {
                log(Log.ERROR, TAG, "target class not found: " + TARGET_CLASS);
                return;
            }

            Method targetMethod = findTargetMethod(targetClass);
            if (targetMethod == null) {
                log(Log.ERROR, TAG, "target method not found: " + TARGET_CLASS + "#" + TARGET_METHOD);
                return;
            }

            // 该方法是 boot classpath 中的方法，调用方可能已内联/预编译；显式去优化，尽力而为。
            try {
                deoptimize(targetMethod);
            } catch (Throwable t) {
                log(Log.WARN, TAG, "deoptimize failed, continue anyway", t);
            }

            hook(targetMethod)
                    .setPriority(XposedInterface.PRIORITY_DEFAULT)
                    .setExceptionMode(XposedInterface.ExceptionMode.PROTECTIVE)
                    .setId(HOOK_ID)
                    .intercept(chain -> {
                        // 不再 cancel 旧闹钟、也不再 setExact 新闹钟。
                        // 注意：这里绝不能抛异常（PROTECTIVE 会把异常当作「未 hook」继续执行原方法）。
                        log(Log.INFO, TAG, "blocked " + TARGET_METHOD + " args=" + chain.getArgs());
                        return null;
                    });

            log(Log.INFO, TAG, "hook installed: " + targetMethod);
        } catch (Throwable t) {
            // 安装失败只影响本模块自身效果，不影响 system_server。
            log(Log.ERROR, TAG, "install failed", t);
        }
    }

    private static Class<?> loadTargetClass(ClassLoader fromParam) {
        ClassLoader[] candidates = new ClassLoader[] {
                fromParam,
                Thread.currentThread().getContextClassLoader(),
                ClassLoader.getSystemClassLoader(),
                ModuleEntry.class.getClassLoader()
        };
        for (ClassLoader cl : candidates) {
            if (cl == null) {
                continue;
            }
            try {
                return Class.forName(TARGET_CLASS, false, cl);
            } catch (Throwable ignored) {
                // 尝试下一个 ClassLoader
            }
        }
        return null;
    }

    private static Method findTargetMethod(Class<?> targetClass) {
        // 三星 One UI 8 / Android 16（SM-S9380 实测）：(int userId, long strongAuthTime)
        try {
            return targetClass.getDeclaredMethod(TARGET_METHOD, int.class, long.class);
        } catch (NoSuchMethodException ignored) {
        }
        // AOSP Android 11–16：(long strongAuthTime, int userId)
        try {
            return targetClass.getDeclaredMethod(TARGET_METHOD, long.class, int.class);
        } catch (NoSuchMethodException ignored) {
        }
        return null;
    }
}
