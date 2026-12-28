package com.andtoys.app;

import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.media.AudioManager;
import android.net.Uri;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.GridLayout;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Random;

public final class PanelController {

    public interface ToastCallback {
        void onToast(String message);
    }

    private static final String[] TABS = {
            "Home", "Apps", "Services", "Boost", "Health", "Tweaks",
            "Editor", "Media", "Games"
    };

    private final Context context;
    private final LinearLayout tabBar;
    private final LinearLayout pageContainer;
    private final ToastCallback toastCallback;
    private int currentTab = 0;
    private boolean showSystemApps = false;
    private final Random random = new Random();
    private final Handler gameHandler = new Handler(Looper.getMainLooper());
    private final char[] tttBoard = new char[9];
    private boolean tttOver = false;
    private String tttStatusText = "Your turn (X)";
    private int guessTarget = 42;
    private int guessTries = 0;
    private String guessHint = "Guess a number between 1 and 100";
    private int reactState = 0;
    private long reactStartMs = 0L;
    private String reactText = "Tap Start to test reaction speed";
    private List<YouTubeClientHelper.YtItem> ytFeed = new ArrayList<>();
    private String ytLastVideoId = null;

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
            case 5:
                renderTweaks(st);
                break;
            case 6:
                renderEditor();
                break;
            case 7:
                renderMediaAndYouTube();
                break;
            default:
                renderGames();
                break;
        }
    }

    private void renderHome(SystemStatsHelper.DeviceStats st) {
        LinearLayout scoreCard = makeCard();
        addTitle(scoreCard, "Performance & Health Score: " + st.healthScore + " / 100");
        addBody(scoreCard, "Network: " + st.networkType + " · Thermal: " + st.thermalStatus);
        pageContainer.addView(scoreCard);

        addMetricCard("Memory (RAM)",
                st.ramPercent + "%" + (st.lowMemory ? " (Low)" : ""),
                String.format(Locale.US, "%.1f / %.1f GB used", st.ramUsedGb, st.ramTotalGb),
                st.ramPercent);
        addMetricCard("Internal Storage",
                st.storagePercent + "%",
                String.format(Locale.US, "%.1f / %.1f GB used", st.storageUsedGb, st.storageTotalGb),
                st.storagePercent);
        addMetricCard("Battery",
                st.batteryPercent + "%" + (st.batteryCharging ? " (Charging)" : ""),
                String.format(Locale.US, "%.1f°C · %dmV · %s",
                        st.batteryTempC, st.batteryVoltageMv, st.batteryHealth),
                st.batteryPercent);

        LinearLayout info = makeCard();
        addTitle(info, "Hardware & OS Overview");
        addBody(info, "Model: " + st.deviceModel
                + "\nSoC / Board: " + st.hardwareSoc
                + "\nOS: " + st.androidVersion
                + "\nCPU Cores: " + st.cpuCores
                + "\nUptime: " + st.uptime);
        pageContainer.addView(info);
    }

    private void renderApps() {
        List<SystemStatsHelper.AppItem> apps = SystemStatsHelper.listInstalledApps(context, showSystemApps);
        LinearLayout header = makeCard();
        addTitle(header, (showSystemApps ? "System / Bloatware Apps (" : "User Apps (") + apps.size() + ")");
        addBody(header, "Switch between User & System apps, launch, inspect, or uninstall.");

        LinearLayout filterRow = new LinearLayout(context);
        filterRow.setOrientation(LinearLayout.HORIZONTAL);
        filterRow.addView(makeActionBtn("User Apps", showSystemApps ? "#232736" : "#2563EB", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showSystemApps = false;
                render(SystemStatsHelper.collect(context));
            }
        }));
        filterRow.addView(makeActionBtn("System Apps", showSystemApps ? "#2563EB" : "#232736", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showSystemApps = true;
                render(SystemStatsHelper.collect(context));
            }
        }));
        header.addView(filterRow);
        pageContainer.addView(header);

        int limit = Math.min(apps.size(), 25);
        for (int i = 0; i < limit; i++) {
            final SystemStatsHelper.AppItem app = apps.get(i);
            LinearLayout card = makeCard();
            addTitle(card, app.label);
            addBody(card, app.packageName);

            LinearLayout row = new LinearLayout(context);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setPadding(0, dp(4), 0, 0);

            row.addView(makeActionBtn("Launch", "#2563EB", new View.OnClickListener() {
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
            }));
            row.addView(makeActionBtn("Info", "#232736", new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    Intent intent = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                            Uri.parse("package:" + app.packageName));
                    intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                    context.startActivity(intent);
                }
            }));
            if (!app.isSystem) {
                row.addView(makeActionBtn("Uninstall", "#B91C1C", new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        Intent del = new Intent(Intent.ACTION_DELETE, Uri.parse("package:" + app.packageName));
                        del.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                        context.startActivity(del);
                    }
                }));
            }
            card.addView(row);
            pageContainer.addView(card);
        }
    }

    private void renderServices() {
        addShortcutCard("Running & Background Apps",
                "Inspect installed apps, force stop, and restrict background usage",
                "Open Apps Manager", Settings.ACTION_APPLICATION_SETTINGS);
        addShortcutCard("Battery Optimization (Doze)",
                "Control which background services stay awake or sleep in Doze",
                "Open Battery Optimization", Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS);
        addShortcutCard("Usage Access Services",
                "Review apps monitoring system usage statistics",
                "Open Usage Access", Settings.ACTION_USAGE_ACCESS_SETTINGS);
        addShortcutCard("Accessibility Services",
                "Inspect active system accessibility services",
                "Open Accessibility", Settings.ACTION_ACCESSIBILITY_SETTINGS);
        addShortcutCard("Notification Listeners",
                "Review services reading system notifications",
                "Open Notification Access", Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS);
    }

    private void renderBoost(SystemStatsHelper.DeviceStats st) {
        LinearLayout animCard = makeCard();
        addTitle(animCard, "UI Animations & Input Latency");
        addBody(animCard, String.format(Locale.US,
                "Window: %.1fx · Transition: %.1fx · Animator: %.1fx\nSet to 0.5x or Off in Developer Options for faster response.",
                st.windowAnimScale, st.transitionAnimScale, st.animatorScale));
        animCard.addView(makeActionBtn("Open Developer Options", "#2563EB", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                openSettings(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS);
            }
        }));
        pageContainer.addView(animCard);

        LinearLayout memCard = makeCard();
        addTitle(memCard, "Performance, Power & Memory Boost");
        addBody(memCard, "Battery Saver: " + (st.powerSaveMode ? "Active" : "Off")
                + " · Low RAM State: " + (st.lowMemory ? "Yes" : "No")
                + "\nTrigger runtime memory trim or adjust power plan.");
        LinearLayout row = new LinearLayout(context);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setPadding(0, dp(4), 0, 0);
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
        addTitle(diag, "Thermal, Battery & Network Diagnostics");
        addBody(diag, String.format(Locale.US,
                "Thermal Status: %s\nBattery Temp: %.1f°C · Voltage: %dmV\nBattery Health: %s\nActive Network: %s",
                st.thermalStatus, st.batteryTempC, st.batteryVoltageMv, st.batteryHealth, st.networkType));
        pageContainer.addView(diag);

        LinearLayout clean = makeCard();
        addTitle(clean, "Junk Cleaner, Storage & Updates");
        addBody(clean, "Clear AndToys cache, inspect Android Storage Manager, or check system updates.");
        LinearLayout row = new LinearLayout(context);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setPadding(0, dp(4), 0, 0);
        row.addView(makeActionBtn("Clear Cache", "#B91C1C", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                long freed = SystemStatsHelper.clearAppOwnCache(context);
                toastCallback.onToast("Cleared " + (freed / 1024L) + " KB of cache");
            }
        }));
        row.addView(makeActionBtn("Storage", "#232736", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                openSettings(Settings.ACTION_INTERNAL_STORAGE_SETTINGS);
            }
        }));
        row.addView(makeActionBtn("Updates", "#2563EB", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                openSettings("android.settings.SYSTEM_UPDATE_SETTINGS");
            }
        }));
        clean.addView(row);
        pageContainer.addView(clean);
    }

    private void renderTweaks(final SystemStatsHelper.DeviceStats st) {
        LinearLayout uiCard = makeCard();
        addTitle(uiCard, "Display & UI Status");
        addBody(uiCard, "Screen Timeout: " + st.screenTimeoutSec + "s · Auto-Rotate: " + (st.autoRotate ? "On" : "Off"));
        uiCard.addView(makeActionBtn("Open Display Settings", "#2563EB", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                openSettings(Settings.ACTION_DISPLAY_SETTINGS);
            }
        }));
        pageContainer.addView(uiCard);

        addShortcutCard("Network & Private DNS (DoT)",
                "Configure Private DNS and wireless preferences",
                "Open Network Settings", Settings.ACTION_WIRELESS_SETTINGS);
        addShortcutCard("Privacy, Telemetry & Permissions",
                "Review camera, microphone, location & diagnostics permissions",
                "Open Privacy Dashboard",
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q
                        ? Settings.ACTION_PRIVACY_SETTINGS
                        : Settings.ACTION_SECURITY_SETTINGS);

        LinearLayout profCard = makeCard();
        addTitle(profCard, "Configuration Profile (Wintoys Mode)");
        addBody(profCard, "Export or inspect your current AndToys device configuration snapshot.");
        LinearLayout prow = new LinearLayout(context);
        prow.setOrientation(LinearLayout.HORIZONTAL);
        prow.addView(makeActionBtn("Export Profile", "#2563EB", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                toastCallback.onToast(SystemStatsHelper.exportProfile(context, st));
            }
        }));
        prow.addView(makeActionBtn("Inspect Profile", "#232736", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                toastCallback.onToast(SystemStatsHelper.inspectSavedProfile(context));
            }
        }));
        profCard.addView(prow);
        pageContainer.addView(profCard);
    }

    private void renderEditor() {
        LinearLayout card = makeCard();
        addTitle(card, "File Editor");
        addBody(card, "Edit and save notes or text files in app storage.");

        final EditText etName = makeInput("note.txt", "File name (e.g. note.txt)");
        final EditText etContent = makeInput("", "Type file contents here...");
        etContent.setMinLines(6);
        etContent.setGravity(Gravity.TOP | Gravity.START);

        LinearLayout row = new LinearLayout(context);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.addView(makeActionBtn("Open", "#232736", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                String fn = etName.getText().toString().trim();
                if (fn.isEmpty()) fn = "note.txt";
                File f = fn.startsWith("/") ? new File(fn) : new File(context.getFilesDir(), fn);
                if (!f.exists()) {
                    toastCallback.onToast("File not found: " + f.getName());
                    return;
                }
                try (FileInputStream fis = new FileInputStream(f)) {
                    byte[] data = new byte[(int) Math.min(f.length(), 256 * 1024)];
                    int n = fis.read(data);
                    etContent.setText(n > 0 ? new String(data, 0, n, StandardCharsets.UTF_8) : "");
                    toastCallback.onToast("Opened " + f.getName());
                } catch (Exception e) {
                    toastCallback.onToast("Read error: " + e.getMessage());
                }
            }
        }));
        row.addView(makeActionBtn("Save", "#2563EB", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                String fn = etName.getText().toString().trim();
                if (fn.isEmpty()) fn = "note.txt";
                File f = fn.startsWith("/") ? new File(fn) : new File(context.getFilesDir(), fn);
                try (FileOutputStream fos = new FileOutputStream(f)) {
                    fos.write(etContent.getText().toString().getBytes(StandardCharsets.UTF_8));
                    toastCallback.onToast("Saved " + f.getName());
                } catch (Exception e) {
                    toastCallback.onToast("Save error: " + e.getMessage());
                }
            }
        }));

        card.addView(etName);
        card.addView(row);
        card.addView(etContent);
        pageContainer.addView(card);
    }

    private void renderMediaAndYouTube() {
        final AudioManager am = (AudioManager) context.getSystemService(Context.AUDIO_SERVICE);
        LinearLayout volCard = makeCard();
        int cur = am != null ? am.getStreamVolume(AudioManager.STREAM_MUSIC) : 0;
        int max = am != null ? am.getStreamMaxVolume(AudioManager.STREAM_MUSIC) : 15;
        int pct = max > 0 ? (cur * 100) / max : 0;
        addTitle(volCard, "Media Volume: " + pct + "%");
        addBody(volCard, "Adjust device media volume or mute directly from the Dynamic Island.");

        LinearLayout vrow = new LinearLayout(context);
        vrow.setOrientation(LinearLayout.HORIZONTAL);
        vrow.addView(makeActionBtn("Vol -", "#232736", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (am != null) am.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_LOWER, 0);
                render(SystemStatsHelper.collect(context));
            }
        }));
        vrow.addView(makeActionBtn("Vol +", "#232736", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (am != null) am.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_RAISE, 0);
                render(SystemStatsHelper.collect(context));
            }
        }));
        vrow.addView(makeActionBtn("Mute / Unmute", "#B91C1C", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (am != null) am.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_TOGGLE_MUTE, 0);
                toastCallback.onToast("Media mute toggled");
                render(SystemStatsHelper.collect(context));
            }
        }));
        volCard.addView(vrow);
        pageContainer.addView(volCard);

        LinearLayout ytCard = makeCard();
        addTitle(ytCard, "YouTube");
        final EditText etYt = makeInput("", "Search or URL");
        ytCard.addView(etYt);

        LinearLayout discRow = new LinearLayout(context);
        discRow.setOrientation(LinearLayout.HORIZONTAL);
        discRow.addView(makeIconActionBtn(R.drawable.ic_search, "Search", "#2563EB", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                String q = etYt.getText().toString().trim();
                if (q.isEmpty()) {
                    toastCallback.onToast("Enter a search query");
                    return;
                }
                toastCallback.onToast("Searching...");
                YouTubeClientHelper.fetchSearch(q, new YouTubeClientHelper.ListCallback() {
                    @Override
                    public void onResult(List<YouTubeClientHelper.YtItem> items, String statusMsg) {
                        ytFeed = items;
                        toastCallback.onToast(statusMsg);
                        render(SystemStatsHelper.collect(context));
                    }
                });
            }
        }));
        discRow.addView(makeIconActionBtn(R.drawable.ic_home, "Home", "#232736", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                toastCallback.onToast("Loading Home...");
                YouTubeClientHelper.fetchHomeFeed(new YouTubeClientHelper.ListCallback() {
                    @Override
                    public void onResult(List<YouTubeClientHelper.YtItem> items, String statusMsg) {
                        ytFeed = items;
                        toastCallback.onToast(statusMsg);
                        render(SystemStatsHelper.collect(context));
                    }
                });
            }
        }));
        discRow.addView(makeIconActionBtn(R.drawable.ic_related, "Related", "#232736", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                toastCallback.onToast("Loading Related...");
                YouTubeClientHelper.fetchRecommended(ytLastVideoId, new YouTubeClientHelper.ListCallback() {
                    @Override
                    public void onResult(List<YouTubeClientHelper.YtItem> items, String statusMsg) {
                        ytFeed = items;
                        toastCallback.onToast(statusMsg);
                        render(SystemStatsHelper.collect(context));
                    }
                });
            }
        }));
        ytCard.addView(discRow);

        LinearLayout yrow = new LinearLayout(context);
        yrow.setOrientation(LinearLayout.HORIZONTAL);
        yrow.addView(makeIconActionBtn(R.drawable.ic_play, "Video", "#2563EB", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                YouTubeClientHelper.play(context, etYt.getText().toString(), false, new YouTubeClientHelper.StatusCallback() {
                    @Override
                    public void onStatus(String message) {
                        toastCallback.onToast(message);
                    }
                });
            }
        }));
        yrow.addView(makeIconActionBtn(R.drawable.ic_music, "Music", "#232736", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                YouTubeClientHelper.play(context, etYt.getText().toString(), true, new YouTubeClientHelper.StatusCallback() {
                    @Override
                    public void onStatus(String message) {
                        toastCallback.onToast(message);
                    }
                });
            }
        }));
        yrow.addView(makeIconActionBtn(R.drawable.ic_stop, "Stop", "#B91C1C", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                YouTubeClientHelper.stopAudio(new YouTubeClientHelper.StatusCallback() {
                    @Override
                    public void onStatus(String message) {
                        toastCallback.onToast(message);
                    }
                });
            }
        }));
        ytCard.addView(yrow);
        pageContainer.addView(ytCard);

        for (final YouTubeClientHelper.YtItem item : ytFeed) {
            LinearLayout vCard = makeCard();
            addTitle(vCard, item.title);
            addBody(vCard, item.channel + " · " + item.duration);
            LinearLayout act = new LinearLayout(context);
            act.setOrientation(LinearLayout.HORIZONTAL);
            act.addView(makeIconActionBtn(R.drawable.ic_play, "Video", "#2563EB", new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    ytLastVideoId = item.id;
                    YouTubeClientHelper.play(context, item.id, false, new YouTubeClientHelper.StatusCallback() {
                        @Override
                        public void onStatus(String message) {
                            toastCallback.onToast(message);
                        }
                    });
                }
            }));
            act.addView(makeIconActionBtn(R.drawable.ic_music, "Music", "#232736", new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    ytLastVideoId = item.id;
                    YouTubeClientHelper.play(context, item.id, true, new YouTubeClientHelper.StatusCallback() {
                        @Override
                        public void onStatus(String message) {
                            toastCallback.onToast(message);
                        }
                    });
                }
            }));
            act.addView(makeIconActionBtn(R.drawable.ic_related, "Related", "#232736", new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    ytLastVideoId = item.id;
                    toastCallback.onToast("Loading related...");
                    YouTubeClientHelper.fetchRecommended(item.id, new YouTubeClientHelper.ListCallback() {
                        @Override
                        public void onResult(List<YouTubeClientHelper.YtItem> items, String statusMsg) {
                            ytFeed = items;
                            toastCallback.onToast(statusMsg);
                            render(SystemStatsHelper.collect(context));
                        }
                    });
                }
            }));
            vCard.addView(act);
            pageContainer.addView(vCard);
        }
    }

    private char checkTttWinner() {
        int[][] lines = {{0,1,2},{3,4,5},{6,7,8},{0,3,6},{1,4,7},{2,5,8},{0,4,8},{2,4,6}};
        for (int[] l : lines) {
            if (tttBoard[l[0]] != 0 && tttBoard[l[0]] == tttBoard[l[1]] && tttBoard[l[0]] == tttBoard[l[2]]) {
                return tttBoard[l[0]];
            }
        }
        return 0;
    }

    private void renderGames() {
        /* 1. Tic-Tac-Toe (XOX) */
        LinearLayout tCard = makeCard();
        addTitle(tCard, "Tic-Tac-Toe (XOX) — " + tttStatusText);
        GridLayout grid = new GridLayout(context);
        grid.setColumnCount(3);
        grid.setRowCount(3);
        for (int i = 0; i < 9; i++) {
            final int idx = i;
            Button cell = new Button(context);
            cell.setText(tttBoard[idx] == 0 ? " " : String.valueOf(tttBoard[idx]));
            cell.setTextColor(Color.WHITE);
            cell.setBackgroundColor(Color.parseColor("#232736"));
            GridLayout.LayoutParams glp = new GridLayout.LayoutParams();
            glp.width = dp(60);
            glp.height = dp(44);
            glp.setMargins(dp(3), dp(3), dp(3), dp(3));
            cell.setLayoutParams(glp);
            cell.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    if (tttOver || tttBoard[idx] != 0) return;
                    tttBoard[idx] = 'X';
                    if (checkTttWinner() == 'X') {
                        tttOver = true;
                        tttStatusText = "You Win";
                    } else {
                        int[] empty = new int[9];
                        int ec = 0;
                        for (int k = 0; k < 9; k++) if (tttBoard[k] == 0) empty[ec++] = k;
                        if (ec == 0) {
                            tttOver = true;
                            tttStatusText = "Draw!";
                        } else {
                            tttBoard[empty[random.nextInt(ec)]] = 'O';
                            if (checkTttWinner() == 'O') {
                                tttOver = true;
                                tttStatusText = "CPU Wins!";
                            }
                        }
                    }
                    render(SystemStatsHelper.collect(context));
                }
            });
            grid.addView(cell);
        }
        tCard.addView(grid);
        tCard.addView(makeActionBtn("Reset XOX", "#232736", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                for (int i = 0; i < 9; i++) tttBoard[i] = 0;
                tttOver = false;
                tttStatusText = "Your turn (X)";
                render(SystemStatsHelper.collect(context));
            }
        }));
        pageContainer.addView(tCard);

        /* 2. Number Guess (1-100) */
        LinearLayout gCard = makeCard();
        addTitle(gCard, "Number Guess (1–100)");
        addBody(gCard, guessHint);
        final EditText etGuess = makeInput("", "Enter 1 - 100");
        gCard.addView(etGuess);
        gCard.addView(makeActionBtn("Guess", "#2563EB", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                try {
                    int val = Integer.parseInt(etGuess.getText().toString().trim());
                    guessTries++;
                    if (val == guessTarget) {
                        guessHint = "Correct! " + val + " in " + guessTries + " tries! New number ready.";
                        guessTarget = random.nextInt(100) + 1;
                        guessTries = 0;
                    } else if (val < guessTarget) {
                        guessHint = "Higher (Tries: " + guessTries + ")";
                    } else {
                        guessHint = "Lower (Tries: " + guessTries + ")";
                    }
                } catch (Exception e) {
                    guessHint = "Enter a valid number 1–100";
                }
                render(SystemStatsHelper.collect(context));
            }
        }));
        pageContainer.addView(gCard);

        /* 3. Reaction Speed Test */
        LinearLayout rCard = makeCard();
        addTitle(rCard, "Reaction Speed Test");
        addBody(rCard, reactText);
        String rLabel = reactState == 0 ? "Start" : (reactState == 1 ? "Wait..." : "TAP NOW");
        String rBg = reactState == 2 ? "#16A34A" : "#2563EB";
        rCard.addView(makeActionBtn(rLabel, rBg, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (reactState == 0) {
                    reactState = 1;
                    reactText = "Ready...";
                    render(SystemStatsHelper.collect(context));
                    gameHandler.postDelayed(new Runnable() {
                        @Override
                        public void run() {
                            if (reactState == 1) {
                                reactState = 2;
                                reactStartMs = SystemClock.elapsedRealtime();
                                reactText = "GO";
                                render(SystemStatsHelper.collect(context));
                            }
                        }
                    }, 1200 + random.nextInt(1800));
                } else if (reactState == 1) {
                    reactState = 0;
                    reactText = "Too early";
                    render(SystemStatsHelper.collect(context));
                } else {
                    long ms = SystemClock.elapsedRealtime() - reactStartMs;
                    reactState = 0;
                    reactText = ms + " ms";
                    render(SystemStatsHelper.collect(context));
                }
            }
        }));
        pageContainer.addView(rCard);
    }

    private EditText makeInput(String initial, String hint) {
        EditText et = new EditText(context);
        et.setText(initial);
        et.setHint(hint);
        et.setTextColor(Color.WHITE);
        et.setHintTextColor(Color.parseColor("#6B7280"));
        et.setBackgroundColor(Color.parseColor("#11131B"));
        et.setTextSize(12f);
        et.setPadding(dp(8), dp(6), dp(8), dp(6));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(4);
        lp.bottomMargin = dp(4);
        et.setLayoutParams(lp);
        return et;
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

    private Button makeIconActionBtn(int iconRes, String label, String hexBg, View.OnClickListener listener) {
        Button b = makeActionBtn(label, hexBg, listener);
        b.setCompoundDrawablesWithIntrinsicBounds(iconRes, 0, 0, 0);
        b.setCompoundDrawablePadding(dp(5));
        return b;
    }

    private Button makeActionBtn(String label, String hexBg, View.OnClickListener listener) {
        Button b = new Button(context);
        b.setText(label);
        b.setAllCaps(false);
        b.setTextSize(11.5f);
        b.setTextColor(Color.WHITE);
        b.setBackgroundColor(Color.parseColor(hexBg));
        b.setGravity(Gravity.CENTER);
        b.setPadding(dp(10), dp(4), dp(10), dp(4));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, dp(34));
        lp.setMarginEnd(dp(6));
        lp.topMargin = dp(4);
        b.setLayoutParams(lp);
        b.setOnClickListener(listener);
        return b;
    }

    private int dp(int value) {
        return Math.round(value * context.getResources().getDisplayMetrics().density);
    }
}
