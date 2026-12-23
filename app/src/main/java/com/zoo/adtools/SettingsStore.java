package com.zoo.adtools;

/**
 * 全局设置键名与结构定义。
 * 模块 UI 与 Hook 端通过 LSPosed Remote Preferences（同名 group）共享这些键。
 */
public final class SettingsStore {

    private SettingsStore() {
    }

    /** LSPosed Remote Preferences 分组名。 */
    public static final String PREFS_GROUP = "adtools_settings";

    public static final String TARGET_JD = "com.jingdong.app.mall";

    public static final String KEY_MASTER = "master_enabled";
    public static final String KEY_HIDE_ALL_BADGES = "hide_all_badges";

    // 京东模块设置键（后续接入其他应用时按应用前缀扩展）
    public static final String SEC_DEAL = "deal";
    public static final String SEC_HOME = "home";
    public static final String SEC_INSTANT = "instant";
    public static final String SEC_NEW = "new";

    public static final Section[] JD_SECTIONS = new Section[]{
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

    public static String jdHideTabKey(String sectionKey) {
        return "jd.hide_tab." + sectionKey;
    }

    public static String jdHideBadgeKey(String sectionKey) {
        return "jd.hide_badge." + sectionKey;
    }

    public static boolean isMasterEnabled(android.content.SharedPreferences sp) {
        return sp.getBoolean(KEY_MASTER, true);
    }

    public static boolean isHideAllBadges(android.content.SharedPreferences sp) {
        return sp.getBoolean(KEY_HIDE_ALL_BADGES, false);
    }

    public static boolean isJdHideTab(android.content.SharedPreferences sp, String sectionKey) {
        return sp.getBoolean(jdHideTabKey(sectionKey), false);
    }

    public static boolean isJdHideBadge(android.content.SharedPreferences sp, String sectionKey) {
        return sp.getBoolean(jdHideBadgeKey(sectionKey), false);
    }
}
