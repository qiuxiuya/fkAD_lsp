package com.zoo.adtools;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Bundle;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowInsets;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/** ADTools 首页：应用列表（目前只有京东，后续继续追加）。 */
public class MainActivity extends Activity {

    private TextView serviceStatusView;
    private Runnable serviceListener;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(UiKit.color(this, R.color.bg_page));
        setContentView(root);
        applyWindowInsets(root);

        root.addView(buildHeader());
        root.addView(UiKit.divider(this));

        ScrollView scrollView = new ScrollView(this);
        scrollView.setFillViewport(true);
        scrollView.setClipToPadding(false);
        root.addView(scrollView, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(UiKit.dp(this, 16), UiKit.dp(this, 16),
                UiKit.dp(this, 16), UiKit.dp(this, 28));
        scrollView.addView(content, new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        UiKit.addSectionHeader(content, this,
                getString(R.string.apps_section_title),
                getString(R.string.apps_section_subtitle));

        content.addView(buildJdCard(), cardParams(10));

        UiKit.addSectionHeader(content, this,
                getString(R.string.about_title), null);
        content.addView(buildAboutCard(), cardParams(10));

        TextView footer = new TextView(this);
        footer.setText(R.string.main_footer);
        footer.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        footer.setTextColor(UiKit.color(this, R.color.text_tertiary));
        footer.setLineSpacing(UiKit.dp(this, 3), 1f);
        footer.setGravity(Gravity.CENTER_HORIZONTAL);
        LinearLayout.LayoutParams footerLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        footerLp.topMargin = UiKit.dp(this, 18);
        content.addView(footer, footerLp);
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
                        updateServiceStatus();
                    }
                });
            }
        };
        AdToolsApp.addServiceListener(serviceListener);
        updateServiceStatus();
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
                int bottom;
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
        header.setBackgroundColor(UiKit.color(this, R.color.bg_header));
        header.setPadding(UiKit.dp(this, 24), UiKit.dp(this, 22),
                UiKit.dp(this, 24), UiKit.dp(this, 18));

        ImageView icon = new ImageView(this);
        icon.setImageResource(R.mipmap.ic_launcher);
        int iconSize = UiKit.dp(this, 64);
        header.addView(icon, new LinearLayout.LayoutParams(iconSize, iconSize));

        TextView title = new TextView(this);
        title.setText(R.string.app_name);
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 25);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setTextColor(UiKit.color(this, R.color.text_primary));
        LinearLayout.LayoutParams titleLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        titleLp.topMargin = UiKit.dp(this, 12);
        header.addView(title, titleLp);

        TextView subtitle = new TextView(this);
        subtitle.setText(R.string.app_subtitle);
        subtitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        subtitle.setTextColor(UiKit.color(this, R.color.text_secondary));
        LinearLayout.LayoutParams subLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        subLp.topMargin = UiKit.dp(this, 4);
        header.addView(subtitle, subLp);

        serviceStatusView = new TextView(this);
        serviceStatusView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        serviceStatusView.setPadding(UiKit.dp(this, 10), UiKit.dp(this, 4),
                UiKit.dp(this, 10), UiKit.dp(this, 4));
        LinearLayout.LayoutParams statusLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        statusLp.topMargin = UiKit.dp(this, 10);
        header.addView(serviceStatusView, statusLp);

        TextView version = new TextView(this);
        version.setText(getString(R.string.version_format, getString(R.string.module_version_name)));
        version.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        version.setTextColor(UiKit.color(this, R.color.text_tertiary));
        LinearLayout.LayoutParams versionLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        versionLp.topMargin = UiKit.dp(this, 6);
        header.addView(version, versionLp);

        return header;
    }

    private void updateServiceStatus() {
        if (serviceStatusView == null) {
            return;
        }
        boolean connected = AdToolsApp.isServiceConnected();
        if (connected) {
            serviceStatusView.setText(R.string.service_connected);
            serviceStatusView.setTextColor(UiKit.color(this, R.color.status_ok_fg));
            serviceStatusView.setBackground(UiKit.rounded(
                    UiKit.color(this, R.color.status_ok_bg), UiKit.dp(this, 20)));
        } else {
            serviceStatusView.setText(R.string.service_disconnected);
            serviceStatusView.setTextColor(UiKit.color(this, R.color.status_warn_fg));
            serviceStatusView.setBackground(UiKit.rounded(
                    UiKit.color(this, R.color.status_warn_bg), UiKit.dp(this, 20)));
        }
    }

    private View buildJdCard() {
        LinearLayout card = UiKit.createCard(this);
        card.setClickable(true);
        card.setFocusable(true);

        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(UiKit.dp(this, 16), UiKit.dp(this, 16),
                UiKit.dp(this, 12), UiKit.dp(this, 16));

        TextView appIcon = new TextView(this);
        appIcon.setText("京");
        appIcon.setTextSize(TypedValue.COMPLEX_UNIT_SP, 20);
        appIcon.setTypeface(Typeface.DEFAULT_BOLD);
        appIcon.setTextColor(UiKit.color(this, R.color.icon_fg));
        appIcon.setGravity(Gravity.CENTER);
        GradientDrawable iconBg = UiKit.rounded(UiKit.color(this, R.color.icon_bg), UiKit.dp(this, 12));
        appIcon.setBackground(iconBg);
        int size = UiKit.dp(this, 46);
        row.addView(appIcon, new LinearLayout.LayoutParams(size, size));

        LinearLayout texts = new LinearLayout(this);
        texts.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams textsLp = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        textsLp.leftMargin = UiKit.dp(this, 14);
        row.addView(texts, textsLp);

        TextView title = new TextView(this);
        title.setText(R.string.jd_app_name);
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 18);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setTextColor(UiKit.color(this, R.color.text_primary));
        texts.addView(title);

        TextView pkg = new TextView(this);
        pkg.setText(SettingsStore.TARGET_JD);
        pkg.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        pkg.setLetterSpacing(0.03f);
        pkg.setTextColor(UiKit.color(this, R.color.text_tertiary));
        LinearLayout.LayoutParams pkgLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        pkgLp.topMargin = UiKit.dp(this, 2);
        texts.addView(pkg, pkgLp);

        TextView desc = new TextView(this);
        desc.setText(R.string.jd_app_desc);
        desc.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        desc.setTextColor(UiKit.color(this, R.color.text_secondary));
        LinearLayout.LayoutParams descLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        descLp.topMargin = UiKit.dp(this, 6);
        texts.addView(desc, descLp);

        TextView arrow = new TextView(this);
        arrow.setText("›");
        arrow.setTextSize(TypedValue.COMPLEX_UNIT_SP, 26);
        arrow.setTextColor(UiKit.color(this, R.color.text_tertiary));
        arrow.setPadding(UiKit.dp(this, 6), 0, 0, 0);
        row.addView(arrow);

        card.addView(row);
        card.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startActivity(new Intent(MainActivity.this, JdSettingsActivity.class));
            }
        });
        return card;
    }

    private View buildAboutCard() {
        LinearLayout card = UiKit.createCard(this);
        TextView body = new TextView(this);
        body.setText(getString(R.string.about_body, getString(R.string.module_version_name)));
        body.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        body.setTextColor(UiKit.color(this, R.color.text_secondary));
        body.setLineSpacing(UiKit.dp(this, 3), 1f);
        body.setPadding(UiKit.dp(this, 16), UiKit.dp(this, 14),
                UiKit.dp(this, 16), UiKit.dp(this, 14));
        card.addView(body);
        return card;
    }

    private LinearLayout.LayoutParams cardParams(int topMarginDp) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = UiKit.dp(this, topMarginDp);
        return lp;
    }
}
