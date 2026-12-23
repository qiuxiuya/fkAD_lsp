package com.zoo.adtools;

import android.app.Activity;
import android.content.SharedPreferences;
import android.os.SystemClock;
import android.util.Log;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

import io.github.libxposed.api.XposedInterface;
import io.github.libxposed.api.XposedModule;
import io.github.libxposed.api.XposedModuleInterface;

/**
 * ADTools 模块入口（现代 libxposed API 102）。
 *
 * 京东 16.2.85 逆向结论：
 * - 底部一级分区容器：com.jingdong.common.unification.navigationbar.newbar.NavigationGroup
 * - 添加/刷新分区：setNavigationButton(List<NavigationButton>, INavigationShow, Activity)
 * - 普通导航（refactor/view/d）、AI 导航（refactor/view/m、AiNavigationGroup）最终都会调用该方法
 * - 每个分区是 NavigationButton，label/labelName 来自服务端配置；红点/角标是 RedPointView
 *
 * 后续接入其他软件时，在 onPackageReady 中按包名分发到各自 Hook 类即可。
 */
public class XposedEntry extends XposedModule {

    private static final String TAG = "ADTools";
    private static final String JD_PACKAGE = SettingsStore.TARGET_JD;

    private static final String CLS_NAV_GROUP =
            "com.jingdong.common.unification.navigationbar.newbar.NavigationGroup";
    private static final String CLS_NAV_SHOW =
            "com.jingdong.common.unification.navigationbar.newbar.INavigationShow";
    private static final String CLS_RED_POINT =
            "com.jingdong.common.unification.navigationbar.newbar.RedPointView";

    private final Map<View, Boolean> hiddenBadgeViews =
            Collections.synchronizedMap(new WeakHashMap<View, Boolean>());

    private volatile SharedPreferences remotePrefs;
    private volatile long lastPrefsFetchElapsed;
    private volatile String lastConfigSignature = "";

    @Override
    public void onModuleLoaded(ModuleLoadedParam param) {
        log(Log.INFO, TAG, "onModuleLoaded process=" + param.getProcessName()
                + " api=" + getApiVersion()
                + " framework=" + getFrameworkName() + " " + getFrameworkVersion()
                + " props=" + getFrameworkProperties());
    }

    @Override
    public void onPackageReady(PackageReadyParam param) {
        try {
            String pkg = param.getPackageName();
            log(Log.INFO, TAG, "onPackageReady pkg=" + pkg
                    + " first=" + param.isFirstPackage()
                    + " loader=" + param.getClassLoader());
            if (!JD_PACKAGE.equals(pkg)) {
                return;
            }
            Config cfg = loadConfig();
            logConfig(cfg, true);
            hookJdNavigation(param.getClassLoader());
            hookJdRedPoint(param.getClassLoader());
        } catch (Throwable t) {
            log(Log.ERROR, TAG, "onPackageReady failed", t);
        }
    }

    private void hookJdNavigation(ClassLoader cl) {
        try {
            Class<?> groupClass = Class.forName(CLS_NAV_GROUP, false, cl);
            Class<?> showClass = Class.forName(CLS_NAV_SHOW, false, cl);
            Method method = groupClass.getDeclaredMethod(
                    "setNavigationButton", List.class, showClass, Activity.class);
            hook(method)
                    .setExceptionMode(XposedInterface.ExceptionMode.PROTECTIVE)
                    .intercept(chain -> {
                        try {
                            Object arg0 = chain.getArg(0);
                            if (arg0 instanceof List) {
                                List<Object> filtered = filterButtons((List<?>) arg0);
                                if (filtered != null) {
                                    return chain.proceed(new Object[]{
                                            filtered, chain.getArg(1), chain.getArg(2)});
                                }
                            }
                        } catch (Throwable t) {
                            log(Log.ERROR, TAG, "filter NavigationButton failed", t);
                        }
                        return chain.proceed();
                    });
            log(Log.INFO, TAG, "hooked " + CLS_NAV_GROUP + "#setNavigationButton");
        } catch (Throwable t) {
            log(Log.ERROR, TAG, "hook NavigationGroup failed", t);
        }
    }

    private List<Object> filterButtons(List<?> original) {
        Config cfg = loadConfig();
        logConfig(cfg, false);
        if (!cfg.master || original == null || original.isEmpty()) {
            return null;
        }

        hiddenBadgeViews.clear();
        List<Object> visible = new ArrayList<>(original.size());
        int removed = 0;
        StringBuilder debug = new StringBuilder();

        for (Object button : original) {
            if (button == null) {
                continue;
            }
            String section = matchSection(button);
            boolean hideTab = section != null && cfg.hideTab(section);
            if (debug.length() > 0) {
                debug.append(" | ");
            }
            debug.append(describe(button))
                    .append(" => ").append(section == null ? "?" : section)
                    .append(hideTab ? " [HIDE]" : "");
            if (hideTab) {
                removed++;
                continue;
            }
            visible.add(button);
            boolean hideBadge = cfg.hideAllBadges
                    || (section != null && cfg.hideBadge(section));
            if (hideBadge) {
                Object rp = getField(button, "redPoint");
                if (rp instanceof View) {
                    View redPoint = (View) rp;
                    hiddenBadgeViews.put(redPoint, Boolean.TRUE);
                    if (redPoint.getVisibility() != View.GONE) {
                        redPoint.setVisibility(View.GONE);
                    }
                }
            }
        }

        log(Log.INFO, TAG, "buttons: " + debug + " ; removed=" + removed
                + ", remaining=" + visible.size());

        if (removed == 0) {
            return null;
        }
        if (visible.isEmpty()) {
            visible.add(original.get(0));
            log(Log.WARN, TAG, "all tabs matched, keep first tab to avoid empty navigation bar");
        }
        return visible;
    }

    private void hookJdRedPoint(ClassLoader cl) {
        try {
            Class<?> rpClass = Class.forName(CLS_RED_POINT, false, cl);

            try {
                Method onVisibilityChanged = rpClass.getDeclaredMethod(
                        "onVisibilityChanged", View.class, int.class);
                hook(onVisibilityChanged)
                        .setExceptionMode(XposedInterface.ExceptionMode.PROTECTIVE)
                        .intercept(chain -> {
                            Object result = chain.proceed();
                            try {
                                Object self = chain.getThisObject();
                                if (self instanceof View) {
                                    View view = (View) self;
                                    if (view.getVisibility() != View.GONE && shouldHideBadge(view)) {
                                        view.setVisibility(View.GONE);
                                    }
                                }
                            } catch (Throwable t) {
                                log(Log.ERROR, TAG, "hide RedPoint onVisibilityChanged failed", t);
                            }
                            return result;
                        });
            } catch (Throwable t) {
                log(Log.ERROR, TAG, "hook RedPointView#onVisibilityChanged failed", t);
            }

            hookRedPointBoolean(rpClass, "showRedPoint");
            hookRedPointBoolean(rpClass, "setShowRedPoint");

            log(Log.INFO, TAG, "hooked " + CLS_RED_POINT
                    + "#onVisibilityChanged/showRedPoint/setShowRedPoint");
        } catch (Throwable t) {
            log(Log.ERROR, TAG, "hook RedPointView failed", t);
        }
    }

    private void hookRedPointBoolean(Class<?> rpClass, String methodName) {
        try {
            Method method = rpClass.getDeclaredMethod(methodName, boolean.class);
            hook(method)
                    .setExceptionMode(XposedInterface.ExceptionMode.PROTECTIVE)
                    .intercept(chain -> {
                        Object self = chain.getThisObject();
                        if (self instanceof View && shouldHideBadge((View) self)) {
                            return chain.proceed(new Object[]{Boolean.FALSE});
                        }
                        return chain.proceed();
                    });
        } catch (Throwable t) {
            log(Log.ERROR, TAG, "hook RedPointView#" + methodName + " failed", t);
        }
    }

    private boolean shouldHideBadge(View view) {
        if (view == null) {
            return false;
        }
        if (Boolean.TRUE.equals(hiddenBadgeViews.get(view))) {
            return true;
        }
        Config cfg = loadConfig();
        return cfg.master && cfg.hideAllBadges;
    }

    private Config loadConfig() {
        long now = SystemClock.elapsedRealtime();
        SharedPreferences prefs = remotePrefs;
        if (prefs == null || now - lastPrefsFetchElapsed >= 1000L) {
            try {
                prefs = getRemotePreferences(SettingsStore.PREFS_GROUP);
                remotePrefs = prefs;
                lastPrefsFetchElapsed = now;
            } catch (Throwable t) {
                log(Log.ERROR, TAG, "getRemotePreferences failed", t);
            }
        }
        return Config.from(prefs);
    }

    private void logConfig(Config cfg, boolean force) {
        String sig = cfg.signature();
        if (force || !sig.equals(lastConfigSignature)) {
            lastConfigSignature = sig;
            log(Log.INFO, TAG, "config " + sig);
        }
    }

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

        static Config from(SharedPreferences sp) {
            Config c = new Config();
            if (sp == null) {
                c.master = true;
                return c;
            }
            try {
                c.master = sp.getBoolean(SettingsStore.KEY_MASTER, true);
                c.hideDeal = sp.getBoolean(
                        SettingsStore.jdHideTabKey(SettingsStore.SEC_DEAL), false);
                c.hideHome = sp.getBoolean(
                        SettingsStore.jdHideTabKey(SettingsStore.SEC_HOME), false);
                c.hideInstant = sp.getBoolean(
                        SettingsStore.jdHideTabKey(SettingsStore.SEC_INSTANT), false);
                c.hideNew = sp.getBoolean(
                        SettingsStore.jdHideTabKey(SettingsStore.SEC_NEW), false);
                c.badgeDeal = sp.getBoolean(
                        SettingsStore.jdHideBadgeKey(SettingsStore.SEC_DEAL), false);
                c.badgeHome = sp.getBoolean(
                        SettingsStore.jdHideBadgeKey(SettingsStore.SEC_HOME), false);
                c.badgeInstant = sp.getBoolean(
                        SettingsStore.jdHideBadgeKey(SettingsStore.SEC_INSTANT), false);
                c.badgeNew = sp.getBoolean(
                        SettingsStore.jdHideBadgeKey(SettingsStore.SEC_NEW), false);
                c.hideAllBadges = sp.getBoolean(SettingsStore.KEY_HIDE_ALL_BADGES, false);
            } catch (Throwable t) {
                c.master = true;
            }
            return c;
        }

        String signature() {
            return "master=" + master
                    + ", hide={deal=" + hideDeal + ",home=" + hideHome
                    + ",instant=" + hideInstant + ",new=" + hideNew + "}"
                    + ", badge={deal=" + badgeDeal + ",home=" + badgeHome
                    + ",instant=" + badgeInstant + ",new=" + badgeNew + "}"
                    + ", allBadges=" + hideAllBadges;
        }

        boolean hideTab(String section) {
            if (SettingsStore.SEC_DEAL.equals(section)) return hideDeal;
            if (SettingsStore.SEC_HOME.equals(section)) return hideHome;
            if (SettingsStore.SEC_INSTANT.equals(section)) return hideInstant;
            if (SettingsStore.SEC_NEW.equals(section)) return hideNew;
            return false;
        }

        boolean hideBadge(String section) {
            if (hideAllBadges) return true;
            if (section == null) return false;
            if (SettingsStore.SEC_DEAL.equals(section)) return badgeDeal;
            if (SettingsStore.SEC_HOME.equals(section)) return badgeHome;
            if (SettingsStore.SEC_INSTANT.equals(section)) return badgeInstant;
            if (SettingsStore.SEC_NEW.equals(section)) return badgeNew;
            return false;
        }
    }

    // ---------------- 京东按钮识别 ----------------

    private static String matchSection(Object button) {
        String label = readLabel(button);
        String fid = readFunctionId(button);
        int navId = readInt(invoke(button, "getNavigationId"), -1);

        // 特价 / 京东特价
        if (label.contains("特价")
                || fid.contains("price")
                || fid.contains("bargain")
                || fid.contains("special")
                || fid.contains("deal")
                || fid.contains("discount")
                || fid.contains("tejia")) {
            return SettingsStore.SEC_DEAL;
        }

        // 秒送 / 京东秒送
        if (label.contains("秒送")
                || label.contains("秒达")
                || fid.contains("miao")
                || fid.contains("instant")
                || fid.contains("delivery")
                || fid.contains("express")
                || fid.contains("quick")
                || fid.contains("send")) {
            return SettingsStore.SEC_INSTANT;
        }

        // 新品（默认 id 8=new，10=newh5）
        if (label.contains("新品")
                || fid.equals("new")
                || fid.equals("newh5")
                || fid.contains("newproduct")
                || fid.contains("xinpin")
                || navId == 8
                || navId == 10) {
            return SettingsStore.SEC_NEW;
        }

        // 首页（默认 id 0=index；注意 functionId=home 实际是「我的」）
        if (label.contains("首页")
                || fid.equals("index")
                || fid.contains("shouye")
                || navId == 0) {
            return SettingsStore.SEC_HOME;
        }

        return null;
    }

    private static String readLabel(Object button) {
        StringBuilder sb = new StringBuilder();
        append(sb, invoke(button, "getLabel"));
        append(sb, getField(button, "label"));
        Object info = invoke(button, "getNavigationInfo");
        if (info != null) {
            append(sb, getField(info, "labelName"));
            append(sb, getField(info, "cutLabelName"));
            append(sb, getField(info, "tabNameSelected"));
        }
        Object tabText = invoke(button, "getTabText");
        if (tabText instanceof View) {
            collectText((View) tabText, sb, 0);
        }
        return sb.toString().replace(" ", "").toLowerCase();
    }

    private static void collectText(View view, StringBuilder sb, int depth) {
        if (view == null || depth > 4) return;
        if (view instanceof TextView) {
            CharSequence text = ((TextView) view).getText();
            if (text != null) append(sb, text.toString());
        }
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) {
                collectText(group.getChildAt(i), sb, depth + 1);
            }
        }
    }

    private static String readFunctionId(Object button) {
        Object info = invoke(button, "getNavigationInfo");
        Object fid = info != null ? getField(info, "functionId") : null;
        return fid == null ? "" : String.valueOf(fid).trim().toLowerCase();
    }

    private static String describe(Object button) {
        String label = stringOf(invoke(button, "getLabel"));
        Object info = invoke(button, "getNavigationInfo");
        String navLabel = info != null ? stringOf(getField(info, "labelName")) : "";
        String fid = info != null ? stringOf(getField(info, "functionId")) : "";
        int navId = readInt(invoke(button, "getNavigationId"), -1);
        return "{label=" + label + ", navLabel=" + navLabel
                + ", fid=" + fid + ", id=" + navId + "}";
    }

    private static Object invoke(Object target, String methodName) {
        if (target == null) return null;
        Class<?> clazz = target.getClass();
        while (clazz != null) {
            try {
                Method method = clazz.getDeclaredMethod(methodName);
                method.setAccessible(true);
                return method.invoke(target);
            } catch (NoSuchMethodException e) {
                clazz = clazz.getSuperclass();
            } catch (Throwable t) {
                return null;
            }
        }
        return null;
    }

    private static Object getField(Object target, String fieldName) {
        if (target == null) return null;
        Class<?> clazz = target.getClass();
        while (clazz != null) {
            try {
                Field field = clazz.getDeclaredField(fieldName);
                field.setAccessible(true);
                return field.get(target);
            } catch (NoSuchFieldException e) {
                clazz = clazz.getSuperclass();
            } catch (Throwable t) {
                return null;
            }
        }
        return null;
    }

    private static void append(StringBuilder sb, Object value) {
        if (value instanceof CharSequence) {
            if (sb.length() > 0) sb.append(' ');
            sb.append(value);
        }
    }

    private static String stringOf(Object value) {
        return value == null ? "" : String.valueOf(value);
    }

    private static int readInt(Object value, int def) {
        return value instanceof Integer ? (Integer) value : def;
    }
}
