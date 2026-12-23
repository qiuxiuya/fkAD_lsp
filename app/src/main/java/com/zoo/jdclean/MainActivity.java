package com.zoo.jdclean;

import android.app.Activity;
import android.content.SharedPreferences;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Bundle;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowInsets;
import android.widget.CompoundButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

/**
 * 模块设置界面：应用名称 + 包名，四个顶部分区（特价 / 首页 / 秒送 / 新品）各带主开关与二级选项。
 */
public class MainActivity extends Activity {

    private SharedPreferences prefs;
    private Switch masterSwitch;
    private final List<View> protectedContainers = new ArrayList<>();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        prefs = SettingsStore.openModulePrefs(this);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(color(R.color.bg_page));
        setContentView(root);
        applyWindowInsets(root);

        root.addView(buildHeader());
        root.addView(buildDivider());

        ScrollView scrollView = new ScrollView(this);
        scrollView.setFillViewport(true);
        scrollView.setClipToPadding(false);
        LinearLayout.LayoutParams scrollLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f);
        root.addView(scrollView, scrollLp);

        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        int pad = dp(16);
        content.setPadding(pad, dp(16), pad, dp(28));
        scrollView.addView(content, new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        buildMasterCard(content);
        buildSections(content);
        buildCommonCard(content);
        buildAboutCard(content);
        buildFooter(content);

        updateProtectedState(masterSwitch.isChecked());
    }

    private void applyWindowInsets(final View root) {
        root.setOnApplyWindowInsetsListener(new View.OnApplyWindowInsetsListener() {
            @Override
            public WindowInsets onApplyWindowInsets(View v, WindowInsets insets) {
                int top = 0;
                int bottom = 0;
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    android.graphics.Insets bars = insets.getInsets(WindowInsets.Type.systemBars());
                    top = bars.top;
                    bottom = bars.bottom;
                } else {
                    top = insets.getSystemWindowInsetTop();
                    bottom = insets.getSystemWindowInsetBottom();
                }
                v.setPadding(0, top, 0, bottom);
                return insets;
            }
        });
        root.requestApplyInsets();
    }

    private View buildHeader() {
        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.VERTICAL);
        header.setGravity(Gravity.CENTER_HORIZONTAL);
        header.setBackgroundColor(color(R.color.bg_header));
        header.setPadding(dp(24), dp(22), dp(24), dp(18));

        ImageView icon = new ImageView(this);
        icon.setImageResource(R.mipmap.ic_launcher);
        int iconSize = dp(64);
        header.addView(icon, new LinearLayout.LayoutParams(iconSize, iconSize));

        TextView title = new TextView(this);
        title.setText(R.string.app_name);
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 24);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setTextColor(color(R.color.text_primary));
        LinearLayout.LayoutParams titleLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        titleLp.topMargin = dp(12);
        header.addView(title, titleLp);

        TextView pkg = new TextView(this);
        pkg.setText(R.string.target_package_name);
        pkg.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        pkg.setLetterSpacing(0.04f);
        pkg.setTextColor(color(R.color.text_tertiary));
        LinearLayout.LayoutParams pkgLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        pkgLp.topMargin = dp(4);
        header.addView(pkg, pkgLp);

        TextView badge = new TextView(this);
        badge.setText(R.string.module_badge);
        badge.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        badge.setTextColor(color(R.color.accent));
        badge.setBackground(rounded(color(R.color.accent_soft), dp(20)));
        badge.setPadding(dp(10), dp(4), dp(10), dp(4));
        LinearLayout.LayoutParams badgeLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        badgeLp.topMargin = dp(10);
        header.addView(badge, badgeLp);

        TextView version = new TextView(this);
        version.setText(getString(R.string.version_format, getString(R.string.module_version_name)));
        version.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        version.setTextColor(color(R.color.text_tertiary));
        LinearLayout.LayoutParams versionLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        versionLp.topMargin = dp(6);
        header.addView(version, versionLp);

        return header;
    }

    private View buildDivider() {
        View divider = new View(this);
        divider.setBackgroundColor(color(R.color.divider));
        divider.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(1)));
        return divider;
    }

    private void buildMasterCard(LinearLayout parent) {
        LinearLayout card = createCard();
        LinearLayout.LayoutParams lp = cardLayoutParams();
        parent.addView(card, lp);

        masterSwitch = newSwitch(SettingsStore.isMasterEnabled(prefs));
        addSwitchRow(card,
                getString(R.string.master_title),
                getString(R.string.master_subtitle),
                masterSwitch,
                new CompoundButton.OnCheckedChangeListener() {
                    @Override
                    public void onCheckedChanged(CompoundButton buttonView, boolean isChecked) {
                        saveBoolean(SettingsStore.KEY_MASTER, isChecked);
                        updateProtectedState(isChecked);
                    }
                },
                16, 16);
    }

    private void buildSections(LinearLayout parent) {
        addSectionHeader(parent, getString(R.string.sections_title),
                getString(R.string.sections_subtitle));

        for (final SettingsStore.Section section : SettingsStore.SECTIONS) {
            LinearLayout card = createCard();
            LinearLayout.LayoutParams lp = cardLayoutParams();
            lp.topMargin = dp(10);
            parent.addView(card, lp);

            Switch mainSwitch = newSwitch(SettingsStore.isHideTab(prefs, section.key));
            addSwitchRow(card, section.title, section.subtitle, mainSwitch,
                    new CompoundButton.OnCheckedChangeListener() {
                        @Override
                        public void onCheckedChanged(CompoundButton buttonView, boolean isChecked) {
                            saveBoolean(SettingsStore.hideTabKey(section.key), isChecked);
                        }
                    }, 16, 14);
            protectedContainers.add(mainSwitch);

            View line = new View(this);
            line.setBackgroundColor(color(R.color.divider));
            LinearLayout.LayoutParams lineLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, dp(1));
            lineLp.leftMargin = dp(16);
            lineLp.rightMargin = dp(16);
            card.addView(line, lineLp);

            LinearLayout secondary = new LinearLayout(this);
            secondary.setOrientation(LinearLayout.HORIZONTAL);
            secondary.setGravity(Gravity.CENTER_VERTICAL);
            secondary.setBackground(rounded(color(R.color.bg_card_secondary), dp(10)));
            LinearLayout.LayoutParams secLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            secLp.leftMargin = dp(12);
            secLp.rightMargin = dp(12);
            secLp.topMargin = dp(10);
            secLp.bottomMargin = dp(12);
            card.addView(secondary, secLp);
            protectedContainers.add(secondary);

            Switch badgeSwitch = newSwitch(SettingsStore.isHideBadge(prefs, section.key));
            addSwitchRow(secondary, getString(R.string.switch_hide_badge),
                    "隐藏该分区上的红点与数字角标", badgeSwitch,
                    new CompoundButton.OnCheckedChangeListener() {
                        @Override
                        public void onCheckedChanged(CompoundButton buttonView, boolean isChecked) {
                            saveBoolean(SettingsStore.hideBadgeKey(section.key), isChecked);
                        }
                    }, 12, 10);
            protectedContainers.add(badgeSwitch);
        }
    }

    private void buildCommonCard(LinearLayout parent) {
        addSectionHeader(parent, getString(R.string.common_title), null);

        LinearLayout card = createCard();
        LinearLayout.LayoutParams lp = cardLayoutParams();
        lp.topMargin = dp(10);
        parent.addView(card, lp);

        Switch allBadges = newSwitch(SettingsStore.isHideAllBadges(prefs));
        addSwitchRow(card,
                getString(R.string.hide_all_badges_title),
                getString(R.string.hide_all_badges_subtitle),
                allBadges,
                new CompoundButton.OnCheckedChangeListener() {
                    @Override
                    public void onCheckedChanged(CompoundButton buttonView, boolean isChecked) {
                        saveBoolean(SettingsStore.KEY_HIDE_ALL_BADGES, isChecked);
                    }
                }, 16, 14);
        protectedContainers.add(allBadges);
    }

    private void buildAboutCard(LinearLayout parent) {
        addSectionHeader(parent, getString(R.string.about_title), null);

        LinearLayout card = createCard();
        LinearLayout.LayoutParams lp = cardLayoutParams();
        lp.topMargin = dp(10);
        parent.addView(card, lp);

        TextView body = new TextView(this);
        body.setText(R.string.about_body);
        body.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        body.setTextColor(color(R.color.text_secondary));
        body.setLineSpacing(dp(3), 1f);
        body.setPadding(dp(16), dp(14), dp(16), dp(14));
        card.addView(body);
    }

    private void buildFooter(LinearLayout parent) {
        TextView footer = new TextView(this);
        footer.setText(R.string.footer_note);
        footer.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        footer.setTextColor(color(R.color.text_tertiary));
        footer.setLineSpacing(dp(3), 1f);
        footer.setGravity(Gravity.CENTER_HORIZONTAL);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(18);
        parent.addView(footer, lp);
    }

    private void addSectionHeader(LinearLayout parent, String title, String subtitle) {
        TextView tv = new TextView(this);
        tv.setText(title);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        tv.setTypeface(Typeface.DEFAULT_BOLD);
        tv.setTextColor(color(R.color.text_secondary));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.leftMargin = dp(4);
        lp.topMargin = dp(22);
        parent.addView(tv, lp);

        if (subtitle != null && !subtitle.isEmpty()) {
            TextView sub = new TextView(this);
            sub.setText(subtitle);
            sub.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
            sub.setTextColor(color(R.color.text_tertiary));
            LinearLayout.LayoutParams subLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            subLp.leftMargin = dp(4);
            subLp.topMargin = dp(2);
            parent.addView(sub, subLp);
        }
    }

    private void addSwitchRow(LinearLayout parent,
                              String title,
                              String subtitle,
                              final Switch sw,
                              final CompoundButton.OnCheckedChangeListener listener,
                              int paddingH,
                              int paddingV) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(paddingH), dp(paddingV), dp(paddingH), dp(paddingV));
        row.setClickable(true);

        LinearLayout textWrap = new LinearLayout(this);
        textWrap.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams textLp = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        row.addView(textWrap, textLp);

        TextView titleView = new TextView(this);
        titleView.setText(title);
        titleView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        titleView.setTextColor(color(R.color.text_primary));
        textWrap.addView(titleView);

        if (subtitle != null && !subtitle.isEmpty()) {
            TextView subtitleView = new TextView(this);
            subtitleView.setText(subtitle);
            subtitleView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
            subtitleView.setTextColor(color(R.color.text_secondary));
            LinearLayout.LayoutParams subLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            subLp.topMargin = dp(2);
            textWrap.addView(subtitleView, subLp);
        }

        LinearLayout.LayoutParams swLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        swLp.leftMargin = dp(10);
        row.addView(sw, swLp);

        sw.setOnCheckedChangeListener(listener);
        row.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (sw.isEnabled()) {
                    sw.toggle();
                }
            }
        });

        if (parent instanceof LinearLayout) {
            LinearLayout.LayoutParams rowLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            parent.addView(row, rowLp);
        }
    }

    private void updateProtectedState(boolean enabled) {
        float alpha = enabled ? 1f : 0.45f;
        for (View v : protectedContainers) {
            v.setEnabled(enabled);
            v.setAlpha(alpha);
            if (v instanceof ViewGroup) {
                setChildrenEnabled((ViewGroup) v, enabled);
            }
        }
    }

    private void setChildrenEnabled(ViewGroup group, boolean enabled) {
        for (int i = 0; i < group.getChildCount(); i++) {
            View child = group.getChildAt(i);
            child.setEnabled(enabled);
            if (child instanceof ViewGroup) {
                setChildrenEnabled((ViewGroup) child, enabled);
            }
        }
    }

    private LinearLayout createCard() {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable bg = rounded(color(R.color.bg_card), dp(16));
        bg.setStroke(dp(1), color(R.color.card_stroke));
        card.setBackground(bg);
        card.setElevation(dp(1));
        card.setClipToOutline(true);
        return card;
    }

    private LinearLayout.LayoutParams cardLayoutParams() {
        return new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
    }

    private Switch newSwitch(boolean checked) {
        Switch sw = new Switch(this);
        sw.setShowText(false);
        sw.setChecked(checked);
        int[][] states = new int[][]{
                {android.R.attr.state_checked},
                {}
        };
        ColorStateList thumb = new ColorStateList(states, new int[]{
                color(R.color.switch_thumb_on), color(R.color.switch_thumb_off)});
        ColorStateList track = new ColorStateList(states, new int[]{
                color(R.color.switch_track_on), color(R.color.switch_track_off)});
        sw.setThumbTintList(thumb);
        sw.setTrackTintList(track);
        sw.setMinWidth(dp(48));
        sw.setMinimumWidth(dp(48));
        return sw;
    }

    private GradientDrawable rounded(int fillColor, float radius) {
        GradientDrawable drawable = new GradientDrawable();
        drawable.setShape(GradientDrawable.RECTANGLE);
        drawable.setColor(fillColor);
        drawable.setCornerRadius(radius);
        return drawable;
    }

    private void saveBoolean(String key, boolean value) {
        prefs.edit().putBoolean(key, value).commit();
        SettingsStore.makePrefsReadable(this);
    }

    private int color(int resId) {
        return getColor(resId);
    }

    private int dp(float value) {
        return Math.round(TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP, value, getResources().getDisplayMetrics()));
    }
}
