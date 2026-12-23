package com.zoo.jdclean;

import android.content.Context;
import android.content.SharedPreferences;

import java.io.File;

/**
 * 模块设置与 Hook 端共享的键名/默认值。
 * 该类不依赖 Xposed API，可以同时在模块 UI 与宿主进程中使用。
 */
public final class SettingsStore {

    private SettingsStore() {
    }

    public static final String MODULE_PACKAGE = "com.zoo.jdclean";
    public static final String PREFS_NAME = "jdclean_settings";

    public static final String KEY_MASTER = "master_enabled";
    public static final String KEY_HIDE_ALL_BADGES = "hide_all_badges";

    public static final String SEC_DEAL = "deal";
    public static final String SEC_HOME = "home";
    public static final String SEC_INSTANT = "instant";
    public static final String SEC_NEW = "new";

    public static final Section[] SECTIONS = new Section[]{
            new Section(SEC_DEAL, "特价", "隐藏底部导航中的「特价」分区"),
            new Section(SEC_HOME, "首页", "隐藏底部导航中的「首页」分区"),
            new Section(SEC_INSTANT, "秒送", "隐藏底部导航中的「秒送」分区"),
            new Section(SEC_NEW, "新品", "隐藏底部导航中的「新品」分区")
    };

    public static final class Section {
        public final String key;
        public final String title;
        public final String subtitle;

        public Section(String key, String title, String subtitle) {
            this.key = key;
            this.title = title;
            this.subtitle = subtitle;
        }
    }

    public static String hideTabKey(String sectionKey) {
        return "hide_tab_" + sectionKey;
    }

    public static String hideBadgeKey(String sectionKey) {
        return "hide_badge_" + sectionKey;
    }

    public static boolean isMasterEnabled(SharedPreferences sp) {
        return sp.getBoolean(KEY_MASTER, true);
    }

    public static boolean isHideAllBadges(SharedPreferences sp) {
        return sp.getBoolean(KEY_HIDE_ALL_BADGES, false);
    }

    public static boolean isHideTab(SharedPreferences sp, String sectionKey) {
        return sp.getBoolean(hideTabKey(sectionKey), false);
    }

    public static boolean isHideBadge(SharedPreferences sp, String sectionKey) {
        return sp.getBoolean(hideBadgeKey(sectionKey), false);
    }

    /**
     * 模块 UI 侧打开设置。优先尝试降低文件权限以便旧版 XSharedPreferences 读取，
     * 高版本 Android 上会回退到 MODE_PRIVATE（LSPosed 会代理读取）。
     */
    @SuppressWarnings("deprecation")
    public static SharedPreferences openModulePrefs(Context context) {
        try {
            return context.getSharedPreferences(PREFS_NAME, Context.MODE_WORLD_READABLE);
        } catch (Throwable ignored) {
            return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        }
    }

    public static void makePrefsReadable(Context context) {
        try {
            File prefs = new File(context.getApplicationInfo().dataDir,
                    "shared_prefs/" + PREFS_NAME + ".xml");
            if (prefs.exists()) {
                //noinspection ResultOfMethodCallIgnored
                prefs.setReadable(true, false);
            }
        } catch (Throwable ignored) {
        }
    }
}
