package com.zoo.jdclean;

import android.app.Activity;
import android.content.SharedPreferences;
import android.os.SystemClock;
import android.view.View;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

import de.robv.android.xposed.IXposedHookLoadPackage;
import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XSharedPreferences;
import de.robv.android.xposed.XposedBridge;
import de.robv.android.xposed.XposedHelpers;
import de.robv.android.xposed.callbacks.XC_LoadPackage;

/**
 * 京东底部导航分区隐藏模块。
 *
 * 逆向分析（京东 16.2.85 / versionCode 103215）：
 *  - 底部一级分区由 com.jingdong.common.unification.navigationbar.newbar.NavigationGroup 承载；
 *  - 每个分区是一个 NavigationButton，label 来自 NavigationInfo.labelName（服务端下发，如 特价/首页/秒送/新品）；
 *  - refactor/view/d（普通导航栏）、refactor/view/m / AiNavigationGroup（AI 导航栏）最终都会调用
 *    NavigationGroup.setNavigationButton(List<NavigationButton>, INavigationShow, Activity)；
 *  - 角标/红点由 NavigationButton 持有的 RedPointView 负责（AiRedPointView 继承自它）。
 *
 * 因此只 Hook 这两个类即可覆盖新旧两套导航栏：在 setNavigationButton 前过滤掉被隐藏的分区按钮，
 * 让剩余按钮重新均分宽度；同时记录需要隐藏角标的 RedPointView，在其显示时强制隐藏。
 */
public class XposedEntry implements IXposedHookLoadPackage {

    private static final String TAG = "[JDClean]";
    private static final String TARGET_PACKAGE = "com.jingdong.app.mall";

    private static final String CLS_NAV_GROUP =
            "com.jingdong.common.unification.navigationbar.newbar.NavigationGroup";
    private static final String CLS_RED_POINT =
            "com.jingdong.common.unification.navigationbar.newbar.RedPointView";

    private static final long PREFS_RELOAD_INTERVAL_MS = 500L;

    private static XSharedPreferences sPrefs;
    private static long sLastReloadElapsed;

    /** 需要隐藏角标的 RedPointView 实例集合（在 setNavigationButton 时建立映射）。 */
    private static final Map<View, Boolean> sHiddenBadgeViews =
            Collections.synchronizedMap(new WeakHashMap<View, Boolean>());

    private static final class Config {
        boolean master;
        boolean hideDeal;
        boolean hideHome;
        boolean hideInstant;
        boolean hideNew;
        boolean badgeDeal;
        boolean badgeHome;
        boolean badgeInstant;
        boolean badgeNew;
        boolean hideAllBadges;

        boolean shouldHideTab(String section) {
            if (SectionMatcher.DEAL.equals(section)) return hideDeal;
            if (SectionMatcher.HOME.equals(section)) return hideHome;
            if (SectionMatcher.INSTANT.equals(section)) return hideInstant;
            if (SectionMatcher.NEW.equals(section)) return hideNew;
            return false;
        }

        boolean shouldHideBadge(String section) {
            if (hideAllBadges) return true;
            if (section == null) return false;
            if (SectionMatcher.DEAL.equals(section)) return badgeDeal;
            if (SectionMatcher.HOME.equals(section)) return badgeHome;
            if (SectionMatcher.INSTANT.equals(section)) return badgeInstant;
            if (SectionMatcher.NEW.equals(section)) return badgeNew;
            return false;
        }
    }

    @Override
    public void handleLoadPackage(XC_LoadPackage.LoadPackageParam lpparam) throws Throwable {
        if (lpparam == null || !TARGET_PACKAGE.equals(lpparam.packageName)) {
            return;
        }

        ensurePrefs();
        log("loaded in " + lpparam.packageName + " (process=" + lpparam.processName + ")");

        hookNavigationGroup(lpparam);
        hookRedPoint(lpparam);
    }

    private static synchronized void ensurePrefs() {
        if (sPrefs != null) return;
        try {
            sPrefs = new XSharedPreferences(
                    SettingsStore.MODULE_PACKAGE, SettingsStore.PREFS_NAME);
            sPrefs.reload();
            sLastReloadElapsed = SystemClock.elapsedRealtime();
        } catch (Throwable t) {
            log("init XSharedPreferences failed: " + t);
        }
    }

    private static void reloadPrefsIfNeeded() {
        ensurePrefs();
        XSharedPreferences prefs = sPrefs;
        if (prefs == null) return;
        long now = SystemClock.elapsedRealtime();
        if (now - sLastReloadElapsed < PREFS_RELOAD_INTERVAL_MS) {
            return;
        }
        sLastReloadElapsed = now;
        try {
            prefs.reload();
        } catch (Throwable t) {
            log("reload prefs failed: " + t);
        }
    }

    private static boolean getBool(String key, boolean defValue) {
        XSharedPreferences prefs = sPrefs;
        if (prefs == null) return defValue;
        try {
            return prefs.getBoolean(key, defValue);
        } catch (Throwable t) {
            return defValue;
        }
    }

    private static Config loadConfig() {
        reloadPrefsIfNeeded();
        Config c = new Config();
        c.master = getBool(SettingsStore.KEY_MASTER, true);
        c.hideDeal = getBool(SettingsStore.hideTabKey(SettingsStore.SEC_DEAL), false);
        c.hideHome = getBool(SettingsStore.hideTabKey(SettingsStore.SEC_HOME), false);
        c.hideInstant = getBool(SettingsStore.hideTabKey(SettingsStore.SEC_INSTANT), false);
        c.hideNew = getBool(SettingsStore.hideTabKey(SettingsStore.SEC_NEW), false);
        c.badgeDeal = getBool(SettingsStore.hideBadgeKey(SettingsStore.SEC_DEAL), false);
        c.badgeHome = getBool(SettingsStore.hideBadgeKey(SettingsStore.SEC_HOME), false);
        c.badgeInstant = getBool(SettingsStore.hideBadgeKey(SettingsStore.SEC_INSTANT), false);
        c.badgeNew = getBool(SettingsStore.hideBadgeKey(SettingsStore.SEC_NEW), false);
        c.hideAllBadges = getBool(SettingsStore.KEY_HIDE_ALL_BADGES, false);
        return c;
    }

    private static void hookNavigationGroup(XC_LoadPackage.LoadPackageParam lpparam) {
        try {
            Class<?> navShowClass = XposedHelpers.findClass(
                    "com.jingdong.common.unification.navigationbar.newbar.INavigationShow",
                    lpparam.classLoader);
            XposedHelpers.findAndHookMethod(
                    CLS_NAV_GROUP,
                    lpparam.classLoader,
                    "setNavigationButton",
                    List.class,
                    navShowClass,
                    Activity.class,
                    new XC_MethodHook() {
                        @Override
                        protected void beforeHookedMethod(MethodHookParam param) {
                            try {
                                filterNavigationButtons(param);
                            } catch (Throwable t) {
                                log("filterNavigationButtons error: " + t);
                            }
                        }
                    });
            log("hooked " + CLS_NAV_GROUP + "#setNavigationButton");
        } catch (Throwable t) {
            log("hook NavigationGroup failed: " + t);
        }
    }

    private static void filterNavigationButtons(XC_MethodHook.MethodHookParam param) {
        Config cfg = loadConfig();
        if (!cfg.master) {
            return;
        }
        Object arg0 = param.args[0];
        if (!(arg0 instanceof List)) {
            return;
        }

        List<?> original = (List<?>) arg0;
        if (original.isEmpty()) {
            return;
        }

        List<Object> visible = new ArrayList<>(original.size());
        int hiddenTabs = 0;
        StringBuilder debug = new StringBuilder();

        synchronized (sHiddenBadgeViews) {
            sHiddenBadgeViews.clear();
        }

        for (Object item : original) {
            if (item == null) continue;
            String section = SectionMatcher.match(item);
            boolean hideTab = section != null && cfg.shouldHideTab(section);
            if (debug.length() > 0) debug.append(" | ");
            debug.append(describeButton(item)).append(" => ").append(section == null ? "?" : section);
            if (hideTab) {
                hiddenTabs++;
                debug.append(" (hidden)");
                continue;
            }
            visible.add(item);
            boolean hideBadge = cfg.hideAllBadges
                    || (section != null && cfg.shouldHideBadge(section));
            if (hideBadge) {
                View redPoint = getRedPointView(item);
                if (redPoint != null) {
                    sHiddenBadgeViews.put(redPoint, Boolean.TRUE);
                    if (redPoint.getVisibility() != View.GONE) {
                        redPoint.setVisibility(View.GONE);
                    }
                }
            }
        }

        if (hiddenTabs == 0) {
            return;
        }

        // 避免全部隐藏导致导航栏空掉：至少保留第一个分区
        if (visible.isEmpty()) {
            visible.add(original.get(0));
            log("all tabs matched hide rules, keeping first tab to avoid empty navigation bar");
        }

        param.args[0] = new ArrayList<>(visible);
        log("tabs: " + debug + " ; removed=" + hiddenTabs + ", remaining=" + visible.size());
    }

    private static void hookRedPoint(XC_LoadPackage.LoadPackageParam lpparam) {
        try {
            Class<?> redPointClass = XposedHelpers.findClassIfExists(CLS_RED_POINT, lpparam.classLoader);
            if (redPointClass == null) {
                log("RedPointView class not found, skip badge hooks");
                return;
            }

            // setVisibility 继承自 View，不能直接 Hook（会污染整个进程）；改为 Hook RedPointView
            // 自己重写的 onVisibilityChanged，在它被设为可见后立刻强制隐藏。
            XposedHelpers.findAndHookMethod(redPointClass, "onVisibilityChanged",
                    View.class, int.class, new XC_MethodHook() {
                        @Override
                        protected void afterHookedMethod(MethodHookParam param) {
                            try {
                                Object self = param.thisObject;
                                if (self instanceof View) {
                                    View view = (View) self;
                                    if (view.getVisibility() != View.GONE && shouldHideBadge(view)) {
                                        view.setVisibility(View.GONE);
                                    }
                                }
                            } catch (Throwable ignored) {
                            }
                        }
                    });

            hookBooleanMethod(redPointClass, "showRedPoint");
            hookBooleanMethod(redPointClass, "setShowRedPoint");

            log("hooked " + CLS_RED_POINT + "#onVisibilityChanged/showRedPoint/setShowRedPoint");
        } catch (Throwable t) {
            log("hook RedPointView failed: " + t);
        }
    }

    private static void hookBooleanMethod(Class<?> clazz, String methodName) {
        try {
            XposedHelpers.findAndHookMethod(clazz, methodName, boolean.class, new XC_MethodHook() {
                @Override
                protected void beforeHookedMethod(MethodHookParam param) {
                    try {
                        Object self = param.thisObject;
                        if (self instanceof View && shouldHideBadge((View) self)) {
                            param.args[0] = Boolean.FALSE;
                        }
                    } catch (Throwable ignored) {
                    }
                }
            });
        } catch (Throwable t) {
            log("hook " + methodName + " failed: " + t);
        }
    }

    private static boolean shouldHideBadge(View redPointView) {
        if (redPointView == null) return false;
        Config cfg = loadConfig();
        if (!cfg.master) return false;
        if (cfg.hideAllBadges) return true;
        return Boolean.TRUE.equals(sHiddenBadgeViews.get(redPointView));
    }

    private static View getRedPointView(Object button) {
        try {
            Object value = XposedHelpers.getObjectField(button, "redPoint");
            if (value instanceof View) {
                return (View) value;
            }
        } catch (Throwable ignored) {
        }
        return null;
    }

    private static String describeButton(Object button) {
        String label = null;
        String navLabel = null;
        String functionId = null;
        int navId = -1;
        try {
            Object l = XposedHelpers.callMethod(button, "getLabel");
            if (l instanceof String) label = (String) l;
        } catch (Throwable ignored) {
        }
        try {
            Object info = XposedHelpers.callMethod(button, "getNavigationInfo");
            if (info != null) {
                Object nl = XposedHelpers.getObjectField(info, "labelName");
                if (nl instanceof String) navLabel = (String) nl;
                Object fid = XposedHelpers.getObjectField(info, "functionId");
                if (fid instanceof String) functionId = (String) fid;
            }
        } catch (Throwable ignored) {
        }
        try {
            Object id = XposedHelpers.callMethod(button, "getNavigationId");
            if (id instanceof Integer) navId = (Integer) id;
        } catch (Throwable ignored) {
        }
        return "{label=" + label + ", navLabel=" + navLabel
                + ", functionId=" + functionId + ", id=" + navId + "}";
    }

    private static String readLabel(Object button) {
        StringBuilder sb = new StringBuilder();
        try {
            Object label = XposedHelpers.callMethod(button, "getLabel");
            if (label instanceof String) sb.append((String) label);
        } catch (Throwable ignored) {
        }
        try {
            Object info = XposedHelpers.callMethod(button, "getNavigationInfo");
            if (info != null) {
                Object navLabel = XposedHelpers.getObjectField(info, "labelName");
                if (navLabel instanceof String) sb.append(' ').append((String) navLabel);
                Object cutLabel = XposedHelpers.getObjectField(info, "cutLabelName");
                if (cutLabel instanceof String) sb.append(' ').append((String) cutLabel);
                Object selectedLabel = XposedHelpers.getObjectField(info, "tabNameSelected");
                if (selectedLabel instanceof String) sb.append(' ').append((String) selectedLabel);
            }
        } catch (Throwable ignored) {
        }
        return sb.toString();
    }

    private static String readFunctionId(Object button) {
        try {
            Object info = XposedHelpers.callMethod(button, "getNavigationInfo");
            if (info != null) {
                Object fid = XposedHelpers.getObjectField(info, "functionId");
                if (fid instanceof String) return (String) fid;
            }
        } catch (Throwable ignored) {
        }
        return "";
    }

    private static int readNavigationId(Object button) {
        try {
            Object id = XposedHelpers.callMethod(button, "getNavigationId");
            if (id instanceof Integer) return (Integer) id;
        } catch (Throwable ignored) {
        }
        return -1;
    }

    private static final class SectionMatcher {
        static final String DEAL = SettingsStore.SEC_DEAL;
        static final String HOME = SettingsStore.SEC_HOME;
        static final String INSTANT = SettingsStore.SEC_INSTANT;
        static final String NEW = SettingsStore.SEC_NEW;

        static String match(Object button) {
            String rawLabel = readLabel(button);
            String label = rawLabel == null ? "" : rawLabel.replace(" ", "").toLowerCase();
            String fid = readFunctionId(button);
            fid = fid == null ? "" : fid.trim().toLowerCase();
            int navId = readNavigationId(button);

            // 特价 / 京东特价
            if (label.contains("特价")
                    || fid.contains("price")
                    || fid.contains("bargain")
                    || fid.contains("special")
                    || fid.contains("deal")
                    || fid.contains("discount")) {
                return DEAL;
            }

            // 秒送 / 京东秒送
            if (label.contains("秒送")
                    || label.contains("秒达")
                    || fid.contains("miao")
                    || fid.contains("instant")
                    || fid.contains("delivery")
                    || fid.contains("express")) {
                return INSTANT;
            }

            // 新品（默认 id 8=new，10=newh5）
            if (label.contains("新品")
                    || fid.equals("new")
                    || fid.equals("newh5")
                    || navId == 8
                    || navId == 10) {
                return NEW;
            }

            // 首页（默认 id 0=index；注意 functionId=home 实际是「我的」）
            if (label.contains("首页")
                    || fid.equals("index")
                    || navId == 0) {
                return HOME;
            }

            return null;
        }
    }

    private static void log(String msg) {
        try {
            XposedBridge.log(TAG + " " + msg);
        } catch (Throwable ignored) {
        }
    }
}
