package com.andtoys.app;

import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Build;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;

import java.util.List;
import java.util.Locale;

public final class PanelController {

    public interface ToastCallback {
        void onToast(String message);
    }

    private static final String[] TABS = {"Home", "Apps", "Services", "Boost", "Health", "Tweaks"};

    private final Context context;
    private final LinearLayout tabBar;
    private final LinearLayout pageContainer;
    private final ToastCallback toastCallback;
    private int currentTab = 0;

    public PanelController(Context context, LinearLayout tabBar, LinearLayout pageContainer, ToastCallback toastCallback) {
        this.context = context;
        this.tabBar = tabBar;
        this.pageContainer = pageContainer;
        this.toastCallback = toastCallback;
        buildTabs();
    }

    private void buildTabs() {
        tabBar.removeAllViews();
        for (int i = 0; i < TABS.length; i++) {
            final int idx = i;
            TextView tv = new TextView(context);
            tv.setText(TABS[i]);
            tv.setTextSize(12f);
            tv.setTypeface(null, Typeface.BOLD);
            tv.setPadding(dp(12), dp(7), dp(12), dp(7));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            lp.setMarginEnd(dp(6));
            tv.setLayoutParams(lp);
            tv.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    currentTab = idx;
                    render(SystemStatsHelper.collect(context));
                }
            });
            tabBar.addView(tv);
        }
    }

    public void render(SystemStatsHelper.DeviceStats st) {
        for (int i = 0; i < tabBar.getChildCount(); i++) {
            TextView tv = (TextView) tabBar.getChildAt(i);
            if (i == currentTab) {
                tv.setBackgroundColor(Color.parseColor("#333B82F6"));
                tv.setTextColor(Color.parseColor("#60A5FA"));
            } else {
                tv.setBackgroundColor(Color.TRANSPARENT);
                tv.setTextColor(Color.parseColor("#9CA3AF"));
            }
        }

        pageContainer.removeAllViews();
        switch (currentTab) {
            case 0:
                renderHome(st);
                break;
            case 1:
                renderApps();
                break;
            case 2:
                renderServices();
                break;
            case 3:
                renderBoost(st);
                break;
            case 4:
                renderHealth(st);
                break;
            default:
                renderTweaks();
                break;
        }
    }

    private void renderHome(SystemStatsHelper.DeviceStats st) {
        addMetricCard("Memory (RAM)",
                st.ramPercent + "%",
                String.format(Locale.US, "%.1f / %.1f GB used", st.ramUsedGb, st.ramTotalGb),
                st.ramPercent);
        addMetricCard("Internal Storage",
                st.storagePercent + "%",
                String.format(Locale.US, "%.1f / %.1f GB used", st.storageUsedGb, st.storageTotalGb),
                st.storagePercent);
        addMetricCard("Battery",
                st.batteryPercent + "%" + (st.batteryCharging ? " ⚡" : ""),
                String.format(Locale.US, "%.1f°C · Health: %s", st.batteryTempC, st.batteryHealth),
                st.batteryPercent);

        LinearLayout info = makeCard();
        addTitle(info, "Device Overview");
        addBody(info, "Model: " + st.deviceModel
                + "\nOS: " + st.androidVersion
                + "\nCPU Cores: " + st.cpuCores
                + "\nUptime: " + st.uptime);
        pageContainer.addView(info);
    }

    private void renderApps() {
        List<SystemStatsHelper.AppItem> apps = SystemStatsHelper.listInstalledApps(context, false);
        LinearLayout header = makeCard();
        addTitle(header, "User Apps (" + apps.size() + ")");
        addBody(header, "Tap Launch to open or Info to manage/uninstall.");
        pageContainer.addView(header);

        int limit = Math.min(apps.size(), 25);
        for (int i = 0; i < limit; i++) {
            final SystemStatsHelper.AppItem app = apps.get(i);
            LinearLayout card = makeCard();
            addTitle(card, app.label);
            addBody(card, app.packageName);

            LinearLayout row = new LinearLayout(context);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setPadding(0, dp(6), 0, 0);

            Button launchBtn = makeActionBtn("Launch", "#2563EB", new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    Intent launch = context.getPackageManager().getLaunchIntentForPackage(app.packageName);
                    if (launch != null) {
                        launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                        context.startActivity(launch);
                    } else {
                        toastCallback.onToast("No launcher activity for " + app.label);
                    }
                }
            });
            Button infoBtn = makeActionBtn("App Info", "#232736", new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    Intent intent = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                            Uri.parse("package:" + app.packageName));
                    intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                    context.startActivity(intent);
                }
            });
            row.addView(launchBtn);
            row.addView(infoBtn);
            card.addView(row);
            pageContainer.addView(card);
        }
    }

    private void renderServices() {
        addShortcutCard("Background & Running Apps",
                "Manage installed apps and background activity limits",
                "Open Apps Settings", Settings.ACTION_APPLICATION_SETTINGS);
        addShortcutCard("Battery Optimization",
                "Control which background services ignore Doze mode",
                "Open Battery Optimization", Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS);
        addShortcutCard("Accessibility Services",
                "Inspect active system accessibility services",
                "Open Accessibility", Settings.ACTION_ACCESSIBILITY_SETTINGS);
        addShortcutCard("Notification Listeners",
                "Review services reading system notifications",
                "Open Notification Access", Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS);
    }

    private void renderBoost(SystemStatsHelper.DeviceStats st) {
        LinearLayout animCard = makeCard();
        addTitle(animCard, "Animation Scales");
        addBody(animCard, String.format(Locale.US,
                "Window: %.1fx · Transition: %.1fx · Animator: %.1fx\nReduce to 0.5x in Developer Options for snappier UI.",
                st.windowAnimScale, st.transitionAnimScale, st.animatorScale));
        animCard.addView(makeActionBtn("Open Developer Options", "#2563EB", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                openSettings(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS);
            }
        }));
        pageContainer.addView(animCard);

        LinearLayout memCard = makeCard();
        addTitle(memCard, "Power & Memory Boost");
        addBody(memCard, "Battery Saver: " + (st.powerSaveMode ? "Active" : "Off")
                + "\nFree up AndToys runtime memory & open Battery Saver settings.");
        LinearLayout row = new LinearLayout(context);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setPadding(0, dp(6), 0, 0);
        row.addView(makeActionBtn("Trim Memory", "#2563EB", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                System.gc();
                toastCallback.onToast("Memory trim requested");
            }
        }));
        row.addView(makeActionBtn("Battery Saver", "#232736", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                openSettings(Settings.ACTION_BATTERY_SAVER_SETTINGS);
            }
        }));
        memCard.addView(row);
        pageContainer.addView(memCard);
    }

    private void renderHealth(SystemStatsHelper.DeviceStats st) {
        LinearLayout diag = makeCard();
        addTitle(diag, "Thermal & Battery Diagnostics");
        addBody(diag, String.format(Locale.US,
                "Thermal Status: %s\nBattery Temp: %.1f°C\nBattery Health: %s",
                st.thermalStatus, st.batteryTempC, st.batteryHealth));
        pageContainer.addView(diag);

        LinearLayout clean = makeCard();
        addTitle(clean, "Cache & Storage Health");
        addBody(clean, "Clear AndToys cache or open Android Storage Manager.");
        LinearLayout row = new LinearLayout(context);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setPadding(0, dp(6), 0, 0);
        row.addView(makeActionBtn("Clear App Cache", "#B91C1C", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                long freed = SystemStatsHelper.clearAppOwnCache(context);
                toastCallback.onToast("Cleared " + (freed / 1024L) + " KB of cache");
            }
        }));
        row.addView(makeActionBtn("Storage Settings", "#232736", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                openSettings(Settings.ACTION_INTERNAL_STORAGE_SETTINGS);
            }
        }));
        clean.addView(row);
        pageContainer.addView(clean);
    }

    private void renderTweaks() {
        addShortcutCard("Display & Dark Theme",
                "Switch dark mode, refresh rate, and screen timeout",
                "Open Display Settings", Settings.ACTION_DISPLAY_SETTINGS);
        addShortcutCard("Network & Private DNS",
                "Configure Private DNS (DoT) and network preferences",
                "Open Network Settings", Settings.ACTION_WIRELESS_SETTINGS);
        addShortcutCard("Privacy & Permissions",
                "Review camera, microphone, and location permissions",
                "Open Privacy Settings",
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q
                        ? Settings.ACTION_PRIVACY_SETTINGS
                        : Settings.ACTION_SECURITY_SETTINGS);
        addShortcutCard("System & Developer Tweaks",
                "USB Debugging, GPU rendering, and system controls",
                "Open System Settings", Settings.ACTION_SETTINGS);
    }

    private void addMetricCard(String title, String value, String sub, int progress) {
        LinearLayout card = makeCard();
        addTitle(card, title);
        TextView val = new TextView(context);
        val.setText(value);
        val.setTextSize(20f);
        val.setTypeface(null, Typeface.BOLD);
        val.setTextColor(Color.WHITE);
        card.addView(val);

        ProgressBar pb = new ProgressBar(context, null, android.R.attr.progressBarStyleHorizontal);
        pb.setMax(100);
        pb.setProgress(Math.max(0, Math.min(100, progress)));
        card.addView(pb);

        addBody(card, sub);
        pageContainer.addView(card);
    }

    private void addShortcutCard(String title, String desc, String btnLabel, final String action) {
        LinearLayout card = makeCard();
        addTitle(card, title);
        addBody(card, desc);
        card.addView(makeActionBtn(btnLabel, "#2563EB", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                openSettings(action);
            }
        }));
        pageContainer.addView(card);
    }

    private void openSettings(String action) {
        try {
            Intent intent = new Intent(action);
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            context.startActivity(intent);
        } catch (Exception e) {
            toastCallback.onToast("Settings screen unavailable on this device");
        }
    }

    private LinearLayout makeCard() {
        LinearLayout card = new LinearLayout(context);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackgroundResource(R.drawable.bg_card);
        card.setPadding(dp(12), dp(10), dp(12), dp(10));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = dp(8);
        card.setLayoutParams(lp);
        return card;
    }

    private void addTitle(LinearLayout parent, String text) {
        TextView tv = new TextView(context);
        tv.setText(text);
        tv.setTextSize(13f);
        tv.setTypeface(null, Typeface.BOLD);
        tv.setTextColor(Color.parseColor("#EEF2FF"));
        parent.addView(tv);
    }

    private void addBody(LinearLayout parent, String text) {
        TextView tv = new TextView(context);
        tv.setText(text);
        tv.setTextSize(11.5f);
        tv.setTextColor(Color.parseColor("#9CA3AF"));
        tv.setPadding(0, dp(3), 0, dp(4));
        parent.addView(tv);
    }

    private Button makeActionBtn(String label, String hexBg, View.OnClickListener listener) {
        Button b = new Button(context);
        b.setText(label);
        b.setAllCaps(false);
        b.setTextSize(11.5f);
        b.setTextColor(Color.WHITE);
        b.setBackgroundColor(Color.parseColor(hexBg));
        b.setGravity(Gravity.CENTER);
        b.setPadding(dp(12), dp(4), dp(12), dp(4));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, dp(34));
        lp.setMarginEnd(dp(8));
        lp.topMargin = dp(4);
        b.setLayoutParams(lp);
        b.setOnClickListener(listener);
        return b;
    }

    private int dp(int value) {
        return Math.round(value * context.getResources().getDisplayMetrics().density);
    }
}
