package com.zoo.adtools;

import android.app.Activity;
import android.content.SharedPreferences;
import android.graphics.Typeface;
import android.os.Build;
import android.os.Bundle;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowInsets;
import android.widget.CompoundButton;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

/** 京东专属设置页：分区主开关与二级选项。 */
public class JdSettingsActivity extends Activity {

    private Switch masterSwitch;
    private final List<View> protectedContainers = new ArrayList<>();
    private final List<Runnable> refreshers = new ArrayList<>();
    private boolean updating;
    private Runnable serviceListener;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(UiKit.color(this, R.color.bg_page));
        setContentView(root);
        applyWindowInsets(root);

        root.addView(buildTopBar());
        root.addView(UiKit.divider(this));

        ScrollView scrollView = new ScrollView(this);
        scrollView.setFillViewport(true);
        scrollView.setClipToPadding(false);
        root.addView(scrollView, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(UiKit.dp(this, 16), UiKit.dp(this, 4),
                UiKit.dp(this, 16), UiKit.dp(this, 28));
        scrollView.addView(content, new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        buildMasterCard(content);
        buildSections(content);
        buildCommonCard(content);
        buildFooter(content);

        updateProtectedState(masterSwitch.isChecked());
    }

    @Override
    protected void onResume() {
        super.onResume();
        serviceListener = new Runnable() {
            @Override
            public void run() {
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        refreshFromPrefs();
                    }
                });
            }
        };
        AdToolsApp.addServiceListener(serviceListener);
        refreshFromPrefs();
    }

    @Override
    protected void onPause() {
        if (serviceListener != null) {
            AdToolsApp.removeServiceListener(serviceListener);
            serviceListener = null;
        }
        super.onPause();
    }

    private void applyWindowInsets(final View root) {
        root.setOnApplyWindowInsetsListener(new View.OnApplyWindowInsetsListener() {
            @Override
            public WindowInsets onApplyWindowInsets(View v, WindowInsets insets) {
                int top;
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    android.graphics.Insets bars = insets.getInsets(WindowInsets.Type.systemBars());
                    top = bars.top;
                } else {
                    top = insets.getSystemWindowInsetTop();
                }
                v.setPadding(0, top, 0, 0);
                return insets;
            }
        });
        root.requestApplyInsets();
    }

    private View buildTopBar() {
        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setBackgroundColor(UiKit.color(this, R.color.bg_header));
        bar.setPadding(UiKit.dp(this, 8), UiKit.dp(this, 10),
                UiKit.dp(this, 16), UiKit.dp(this, 10));

        TextView back = new TextView(this);
        back.setText("‹");
        back.setTextSize(TypedValue.COMPLEX_UNIT_SP, 30);
        back.setTextColor(UiKit.color(this, R.color.text_primary));
        back.setGravity(Gravity.CENTER);
        back.setPadding(UiKit.dp(this, 12), 0, UiKit.dp(this, 12), UiKit.dp(this, 2));
        back.setClickable(true);
        back.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                finish();
            }
        });
        bar.addView(back, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        LinearLayout texts = new LinearLayout(this);
        texts.setOrientation(LinearLayout.VERTICAL);
        bar.addView(texts, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView title = new TextView(this);
        title.setText(R.string.jd_app_name);
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 19);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setTextColor(UiKit.color(this, R.color.text_primary));
        texts.addView(title);

        TextView pkg = new TextView(this);
        pkg.setText(SettingsStore.TARGET_JD);
        pkg.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        pkg.setLetterSpacing(0.03f);
        pkg.setTextColor(UiKit.color(this, R.color.text_tertiary));
        texts.addView(pkg);

        return bar;
    }

    private void buildMasterCard(LinearLayout parent) {
        LinearLayout card = UiKit.createCard(this);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = UiKit.dp(this, 12);
        parent.addView(card, lp);

        masterSwitch = UiKit.newSwitch(this, true);
        bindSwitch(masterSwitch, SettingsStore.KEY_MASTER, true, true);
        UiKit.addSwitchRow(card, this,
                getString(R.string.master_title),
                getString(R.string.master_subtitle),
                masterSwitch, null, 16, 16);
    }

    private void buildSections(LinearLayout parent) {
        UiKit.addSectionHeader(parent, this,
                getString(R.string.sections_title),
                getString(R.string.sections_subtitle));

        for (SettingsStore.Section section : SettingsStore.JD_SECTIONS) {
            LinearLayout card = UiKit.createCard(this);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.topMargin = UiKit.dp(this, 10);
            parent.addView(card, lp);

            Switch mainSwitch = UiKit.newSwitch(this, false);
            bindSwitch(mainSwitch, SettingsStore.jdHideTabKey(section.key), false, false);
            UiKit.addSwitchRow(card, this, section.title, section.subtitle,
                    mainSwitch, null, 16, 14);
            protectedContainers.add(mainSwitch);

            View line = new View(this);
            line.setBackgroundColor(UiKit.color(this, R.color.divider));
            LinearLayout.LayoutParams lineLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, UiKit.dp(this, 1));
            lineLp.leftMargin = UiKit.dp(this, 16);
            lineLp.rightMargin = UiKit.dp(this, 16);
            card.addView(line, lineLp);

            LinearLayout secondary = new LinearLayout(this);
            secondary.setOrientation(LinearLayout.VERTICAL);
            secondary.setBackground(UiKit.rounded(
                    UiKit.color(this, R.color.bg_card_secondary), UiKit.dp(this, 10)));
            LinearLayout.LayoutParams secLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            secLp.leftMargin = UiKit.dp(this, 12);
            secLp.rightMargin = UiKit.dp(this, 12);
            secLp.topMargin = UiKit.dp(this, 10);
            secLp.bottomMargin = UiKit.dp(this, 12);
            card.addView(secondary, secLp);
            protectedContainers.add(secondary);

            Switch badgeSwitch = UiKit.newSwitch(this, false);
            bindSwitch(badgeSwitch, SettingsStore.jdHideBadgeKey(section.key), false, false);
            UiKit.addSwitchRow(secondary, this,
                    getString(R.string.switch_hide_badge),
                    getString(R.string.switch_hide_badge_subtitle, section.title),
                    badgeSwitch, null, 12, 10);
            protectedContainers.add(badgeSwitch);
        }
    }

    private void buildCommonCard(LinearLayout parent) {
        UiKit.addSectionHeader(parent, this, getString(R.string.common_title), null);

        LinearLayout card = UiKit.createCard(this);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = UiKit.dp(this, 10);
        parent.addView(card, lp);

        Switch allBadges = UiKit.newSwitch(this, false);
        bindSwitch(allBadges, SettingsStore.KEY_HIDE_ALL_BADGES, false, false);
        UiKit.addSwitchRow(card, this,
                getString(R.string.hide_all_badges_title),
                getString(R.string.hide_all_badges_subtitle),
                allBadges, null, 16, 14);
        protectedContainers.add(allBadges);
    }

    private void buildFooter(LinearLayout parent) {
        TextView footer = new TextView(this);
        footer.setText(getString(R.string.jd_footer_note, getString(R.string.module_version_name)));
        footer.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        footer.setTextColor(UiKit.color(this, R.color.text_tertiary));
        footer.setLineSpacing(UiKit.dp(this, 3), 1f);
        footer.setGravity(Gravity.CENTER_HORIZONTAL);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = UiKit.dp(this, 18);
        parent.addView(footer, lp);
    }

    /**
     * 将 Switch 绑定到 Remote Preferences 键。
     * master=true 的开关会联动控制其他开关的可用状态。
     */
    private void bindSwitch(final Switch sw, final String key, boolean defaultValue, final boolean master) {
        sw.setChecked(AdToolsApp.getPrefs().getBoolean(key, defaultValue));
        sw.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
            @Override
            public void onCheckedChanged(CompoundButton buttonView, boolean isChecked) {
                if (updating) {
                    return;
                }
                saveBoolean(key, isChecked);
                if (master) {
                    updateProtectedState(isChecked);
                }
            }
        });
        refreshers.add(new Runnable() {
            @Override
            public void run() {
                sw.setChecked(AdToolsApp.getPrefs().getBoolean(key, defaultValue));
            }
        });
    }

    private void refreshFromPrefs() {
        updating = true;
        try {
            for (Runnable refresher : refreshers) {
                refresher.run();
            }
        } finally {
            updating = false;
        }
        if (masterSwitch != null) {
            updateProtectedState(masterSwitch.isChecked());
        }
    }

    private void saveBoolean(String key, boolean value) {
        SharedPreferences prefs = AdToolsApp.getPrefs();
        prefs.edit().putBoolean(key, value).apply();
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
}
