package com.zoo.adtools;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.CompoundButton;
import android.widget.LinearLayout;
import android.widget.Switch;
import android.widget.TextView;

/** 原生 View 形式的 UI 小工具，不依赖 AndroidX。 */
final class UiKit {

    private UiKit() {
    }

    static int dp(Context context, float value) {
        return Math.round(TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP, value, context.getResources().getDisplayMetrics()));
    }

    static int color(Context context, int resId) {
        return context.getColor(resId);
    }

    static GradientDrawable rounded(int fillColor, float radius) {
        GradientDrawable drawable = new GradientDrawable();
        drawable.setShape(GradientDrawable.RECTANGLE);
        drawable.setColor(fillColor);
        drawable.setCornerRadius(radius);
        return drawable;
    }

    static LinearLayout createCard(Context context) {
        LinearLayout card = new LinearLayout(context);
        card.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable bg = rounded(color(context, R.color.bg_card), dp(context, 16));
        bg.setStroke(dp(context, 1), color(context, R.color.card_stroke));
        card.setBackground(bg);
        card.setElevation(dp(context, 1));
        card.setClipToOutline(true);
        return card;
    }

    static Switch newSwitch(Context context, boolean checked) {
        Switch sw = new Switch(context);
        sw.setShowText(false);
        sw.setChecked(checked);
        int[][] states = new int[][]{
                {android.R.attr.state_checked},
                {}
        };
        ColorStateList thumb = new ColorStateList(states, new int[]{
                color(context, R.color.switch_thumb_on),
                color(context, R.color.switch_thumb_off)});
        ColorStateList track = new ColorStateList(states, new int[]{
                color(context, R.color.switch_track_on),
                color(context, R.color.switch_track_off)});
        sw.setThumbTintList(thumb);
        sw.setTrackTintList(track);
        sw.setMinWidth(dp(context, 48));
        sw.setMinimumWidth(dp(context, 48));
        return sw;
    }

    static void addSwitchRow(LinearLayout parent,
                             Context context,
                             String title,
                             String subtitle,
                             final Switch sw,
                             final CompoundButton.OnCheckedChangeListener listener,
                             int paddingH,
                             int paddingV) {
        LinearLayout row = new LinearLayout(context);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(context, paddingH), dp(context, paddingV),
                dp(context, paddingH), dp(context, paddingV));
        row.setClickable(true);

        LinearLayout textWrap = new LinearLayout(context);
        textWrap.setOrientation(LinearLayout.VERTICAL);
        row.addView(textWrap, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView titleView = new TextView(context);
        titleView.setText(title);
        titleView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        titleView.setTextColor(color(context, R.color.text_primary));
        textWrap.addView(titleView);

        if (subtitle != null && !subtitle.isEmpty()) {
            TextView subtitleView = new TextView(context);
            subtitleView.setText(subtitle);
            subtitleView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
            subtitleView.setTextColor(color(context, R.color.text_secondary));
            LinearLayout.LayoutParams subLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            subLp.topMargin = dp(context, 2);
            textWrap.addView(subtitleView, subLp);
        }

        LinearLayout.LayoutParams swLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        swLp.leftMargin = dp(context, 10);
        row.addView(sw, swLp);

        if (listener != null) {
            sw.setOnCheckedChangeListener(listener);
        }
        row.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (sw.isEnabled()) {
                    sw.toggle();
                }
            }
        });

        parent.addView(row, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
    }

    static void addSectionHeader(LinearLayout parent, Context context, String title, String subtitle) {
        TextView tv = new TextView(context);
        tv.setText(title);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        tv.setTypeface(Typeface.DEFAULT_BOLD);
        tv.setTextColor(color(context, R.color.text_secondary));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.leftMargin = dp(context, 4);
        lp.topMargin = dp(context, 22);
        parent.addView(tv, lp);

        if (subtitle != null && !subtitle.isEmpty()) {
            TextView sub = new TextView(context);
            sub.setText(subtitle);
            sub.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
            sub.setTextColor(color(context, R.color.text_tertiary));
            LinearLayout.LayoutParams subLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            subLp.leftMargin = dp(context, 4);
            subLp.topMargin = dp(context, 2);
            parent.addView(sub, subLp);
        }
    }

    static View divider(Context context) {
        View divider = new View(context);
        divider.setBackgroundColor(color(context, R.color.divider));
        divider.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(context, 1)));
        return divider;
    }
}
