package com.yourname.statuskeeper;

import android.app.Activity;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.widget.TextView;

final class Ui {
    static final int BG = Color.parseColor("#0E0E12");
    static final int CARD = Color.parseColor("#1A1A22");
    static final int GOLD = Color.parseColor("#E8C77B");
    static final int MUTED = Color.parseColor("#9A9AA8");

    static int dp(View v, int value) { return dp((Activity) v.getContext(), value); }

    static int dp(Activity a, int value) {
        return Math.round(value * a.getResources().getDisplayMetrics().density);
    }

    static GradientDrawable round(Activity a, int color) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color);
        d.setCornerRadius(dp(a, 16));
        return d;
    }

    static TextView text(Activity a, String value, int sp, int color) {
        TextView t = new TextView(a);
        t.setText(value);
        t.setTextSize(sp);
        t.setTextColor(color);
        return t;
    }

    static TextView button(Activity a, String label, boolean primary) {
        TextView t = text(a, label, 16, primary ? Color.BLACK : Color.WHITE);
        t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setGravity(Gravity.CENTER);
        t.setPadding(dp(a, 20), dp(a, 14), dp(a, 20), dp(a, 14));
        t.setBackground(round(a, primary ? GOLD : CARD));
        t.setClickable(true);
        t.setFocusable(true);
        return t;
    }

    /** Keeps content clear of the status and navigation bars (required when targeting Android 15+). */
    @SuppressWarnings("deprecation")
    static void fitSystemBars(View root) {
        root.setOnApplyWindowInsetsListener((v, insets) -> {
            v.setPadding(insets.getSystemWindowInsetLeft(), insets.getSystemWindowInsetTop(),
                    insets.getSystemWindowInsetRight(), insets.getSystemWindowInsetBottom());
            return insets;
        });
    }
}
