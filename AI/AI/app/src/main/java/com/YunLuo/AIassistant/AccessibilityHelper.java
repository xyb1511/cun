package com.YunLuo.AIassistant;

import android.accessibilityservice.AccessibilityService;
import android.accessibilityservice.AccessibilityServiceInfo;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.Toast;
import java.util.List;

public class AccessibilityHelper extends AccessibilityService {
    private static AccessibilityHelper instance = null;

    public static AccessibilityHelper getInstance() {
        return instance;
    }

    @Override
    public void onCreate() {
        super.onCreate();
        instance = this;
    }

    @Override
    public void onDestroy() {
        instance = null;
        super.onDestroy();
    }

    @Override
    public void onAccessibilityEvent(AccessibilityEvent event) {
        // 可以监听事件，但此处不需要
    }

    @Override
    public void onInterrupt() {
        // 服务被中断时调用
    }

    @Override
    protected void onServiceConnected() {
        super.onServiceConnected();
        AccessibilityServiceInfo info = new AccessibilityServiceInfo();
        info.eventTypes = AccessibilityEvent.TYPES_ALL_MASK;
        info.feedbackType = AccessibilityServiceInfo.FEEDBACK_GENERIC;
        info.flags = AccessibilityServiceInfo.FLAG_RETRIEVE_INTERACTIVE_WINDOWS;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            info.flags |= AccessibilityServiceInfo.FLAG_REQUEST_TOUCH_EXPLORATION_MODE;
        }
        setServiceInfo(info);
    }

    // 执行操作：返回主页
    public void performHome() {
        performGlobalAction(GLOBAL_ACTION_HOME);
    }

    // 执行操作：返回（后退）
    public void performBack() {
        performGlobalAction(GLOBAL_ACTION_BACK);
    }

    // 执行操作：打开最近任务（多任务）
    public void performRecents() {
        performGlobalAction(GLOBAL_ACTION_RECENTS);
    }

    // 执行操作：打开通知栏
    public void performOpenNotifications() {
        performGlobalAction(GLOBAL_ACTION_NOTIFICATIONS);
    }

    // 执行操作：快速设置
    public void performOpenQuickSettings() {
        performGlobalAction(GLOBAL_ACTION_QUICK_SETTINGS);
    }

    // 执行操作：锁定屏幕（需要系统权限，大多数情况不可用）
    public void performLockScreen() {
        performGlobalAction(GLOBAL_ACTION_LOCK_SCREEN);
    }

    // 执行操作：根据应用包名打开应用
    public boolean openApp(String packageName) {
        try {
            Intent launchIntent = getPackageManager().getLaunchIntentForPackage(packageName);
            if (launchIntent != null) {
                launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                startActivity(launchIntent);
                return true;
            }
        } catch (Exception e) {
            return false;
        }
        return false;
    }

    // 关闭后台进程（通过打开应用详情页并强制停止，需要用户确认或使用root）
    // 此方法演示打开应用详情，让用户手动停止（安全方式）
    public void openAppDetails(String packageName) {
        Intent intent = new Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS);
        intent.setData(android.net.Uri.parse("package:" + packageName));
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        startActivity(intent);
    }

    // 根据文本点击按钮（如“确定”“取消”）
    public boolean clickByText(String text) {
        AccessibilityNodeInfo root = getRootInActiveWindow();
        if (root == null) return false;
        List<AccessibilityNodeInfo> nodes = root.findAccessibilityNodeInfosByText(text);
        for (AccessibilityNodeInfo node : nodes) {
            if (node.isClickable()) {
                node.performAction(AccessibilityNodeInfo.ACTION_CLICK);
                return true;
            } else {
                // 尝试点击父节点
                AccessibilityNodeInfo parent = node.getParent();
                while (parent != null) {
                    if (parent.isClickable()) {
                        parent.performAction(AccessibilityNodeInfo.ACTION_CLICK);
                        return true;
                    }
                    parent = parent.getParent();
                }
            }
        }
        return false;
    }
}