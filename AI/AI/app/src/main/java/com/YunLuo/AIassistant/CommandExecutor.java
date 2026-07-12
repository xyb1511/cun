package com.YunLuo.AIassistant;

import android.content.Context;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import java.util.List;

public class CommandExecutor {
    private Context context;

    public CommandExecutor(Context context) {
        this.context = context;
    }

    public String execute(String command, AccessibilityHelper helper) {
        if (helper == null) {
            return "无障碍服务未开启，请先在设置中开启";
        }

        String lower = command.toLowerCase().trim();

        // 打开应用
        if (lower.startsWith("打开") || lower.startsWith("启动")) {
            String appName = extractAppName(command);
            String pkg = getPackageNameByAppName(appName);
            if (pkg != null) {
                boolean success = helper.openApp(pkg);
                return success ? "已尝试打开 " + appName : "打开失败，请检查应用是否正常";
            } else {
                return "未找到应用：" + appName;
            }
        }

        // 回到主页
        if (lower.contains("主页") || lower.contains("桌面") || (lower.contains("返回") && lower.contains("主页"))) {
            helper.performHome();
            return "已返回主页";
        }

        // 返回（后退）
        if (lower.equals("返回") || lower.equals("后退")) {
            helper.performBack();
            return "已执行返回";
        }

        // 多任务
        if (lower.contains("多任务") || lower.contains("最近任务") || lower.contains("切换应用")) {
            helper.performRecents();
            return "已打开最近任务";
        }

        // 关闭后台进程（打开应用详情）
        if (lower.contains("关闭") && lower.contains("进程")) {
            String appName = extractAppName(command);
            String pkg = getPackageNameByAppName(appName);
            if (pkg != null) {
                helper.openAppDetails(pkg);
                return "已打开 " + appName + " 的应用详情页，请手动点击“强行停止”";
            } else {
                return "未找到应用：" + appName;
            }
        }

        // 通知栏
        if (lower.contains("通知栏") || lower.contains("通知")) {
            helper.performOpenNotifications();
            return "已打开通知栏";
        }

        // 点击文本（如确定、取消）
        if (lower.contains("点击") && (lower.contains("确定") || lower.contains("取消") || lower.contains("关闭"))) {
            String btnText = extractButtonText(command);
            boolean clicked = helper.clickByText(btnText);
            return clicked ? "已点击“" + btnText + "”" : "未找到“" + btnText + "”按钮";
        }

        return "无法识别的指令。支持：打开 [应用名]、返回主页、返回、多任务、关闭 [应用名] 进程、打开通知栏、点击 [确定/取消]";
    }

    private String extractAppName(String command) {
        int idx = command.indexOf("打开");
        if (idx == -1) idx = command.indexOf("启动");
        if (idx != -1) {
            String rest = command.substring(idx + 2).trim();
            // 去除常见标点符号
            rest = rest.replaceAll("[，,。！？]", "");
            return rest;
        }
        return "";
    }

    private String extractButtonText(String command) {
        if (command.contains("确定")) return "确定";
        if (command.contains("取消")) return "取消";
        if (command.contains("关闭")) return "关闭";
        return "";
    }

    /**
     * 根据应用名称（中文或英文）获取包名
     * 遍历手机所有已安装的应用，进行模糊匹配
     */
    private String getPackageNameByAppName(String appName) {
        if (appName == null || appName.isEmpty()) return null;

        PackageManager pm = context.getPackageManager();
        // 获取所有已安装的应用（包括系统应用，但过滤掉无图标的应用）
        List<ApplicationInfo> packages = pm.getInstalledApplications(PackageManager.GET_META_DATA);

        String bestMatch = null;
        int bestScore = 0;

        for (ApplicationInfo appInfo : packages) {
            // 获取应用名称（可能为中文）
            String label = pm.getApplicationLabel(appInfo).toString();
            String packageName = appInfo.packageName;

            // 完全匹配（中英文）
            if (label.equalsIgnoreCase(appName) || packageName.equalsIgnoreCase(appName)) {
                return packageName;
            }

            // 包含匹配（模糊）
            if (label.toLowerCase().contains(appName.toLowerCase())) {
                int score = appName.length(); // 匹配字符越多分数越高
                if (score > bestScore) {
                    bestScore = score;
                    bestMatch = packageName;
                }
            }
        }

        return bestMatch;
    }
}