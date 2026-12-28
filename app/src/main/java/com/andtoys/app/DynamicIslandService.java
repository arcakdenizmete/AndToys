package com.andtoys.app;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.Service;
import android.content.Intent;
import android.graphics.PixelFormat;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.WindowManager;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.Nullable;
import androidx.core.app.NotificationCompat;

import java.util.Locale;

public class DynamicIslandService extends Service {

    private static final String CHANNEL_ID = "andtoys_island_channel";
    private static final int NOTIF_ID = 1001;

    private WindowManager windowManager;
    private WindowManager.LayoutParams layoutParams;
    private View overlayView;
    private View expandedPanel;
    private TextView statsView;
    private ImageView chevronView;
    private TextView toastView;
    private PanelController panelController;
    private boolean expanded = false;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable hideToastRunnable = new Runnable() {
        @Override
        public void run() {
            if (toastView != null) {
                toastView.setVisibility(View.GONE);
            }
        }
    };

    private final Runnable refreshRunnable = new Runnable() {
        @Override
        public void run() {
            refreshTelemetry();
            handler.postDelayed(this, 2000L);
        }
    };

    @Override
    public void onCreate() {
        super.onCreate();
        startForegroundNotification();
        attachDynamicIsland();
        handler.post(refreshRunnable);
    }

    private void startForegroundNotification() {
        NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && nm != null) {
            NotificationChannel ch = new NotificationChannel(
                    CHANNEL_ID, "AndToys Dynamic Island", NotificationManager.IMPORTANCE_LOW);
            nm.createNotificationChannel(ch);
        }
        Notification notif = new NotificationCompat.Builder(this, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_andtoys)
                .setContentTitle("AndToys")
                .setContentText("Active")
                .setOngoing(true)
                .build();
        startForeground(NOTIF_ID, notif);
    }

    private void attachDynamicIsland() {
        windowManager = (WindowManager) getSystemService(WINDOW_SERVICE);
        overlayView = LayoutInflater.from(this).inflate(R.layout.view_dynamic_island, null);

        View toggleArea = overlayView.findViewById(R.id.island_toggle_area);
        View redCloseDot = overlayView.findViewById(R.id.btn_red_close_dot);
        expandedPanel = overlayView.findViewById(R.id.expanded_panel);
        statsView = overlayView.findViewById(R.id.tv_island_stats);
        chevronView = overlayView.findViewById(R.id.iv_island_chevron);
        toastView = overlayView.findViewById(R.id.tv_panel_toast);
        LinearLayout tabBar = overlayView.findViewById(R.id.tab_bar);
        LinearLayout pageContainer = overlayView.findViewById(R.id.page_container);

        panelController = new PanelController(this, tabBar, pageContainer, new PanelController.ToastCallback() {
            @Override
            public void onToast(String message) {
                toastView.setText(message);
                toastView.setVisibility(View.VISIBLE);
                handler.removeCallbacks(hideToastRunnable);
                handler.postDelayed(hideToastRunnable, 3000L);
            }
        });

        // Tap anywhere on the Dynamic Island pill to expand/collapse the Wintoys menu
        toggleArea.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                toggleMenu();
            }
        });

        // Tap the red circle on the Dynamic Island to close AndToys immediately
        redCloseDot.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                stopSelf();
            }
        });

        int type = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O
                ? WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
                : WindowManager.LayoutParams.TYPE_PHONE;

        layoutParams = new WindowManager.LayoutParams(
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.WRAP_CONTENT,
                type,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                        | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSLUCENT);
        layoutParams.gravity = Gravity.TOP | Gravity.CENTER_HORIZONTAL;
        layoutParams.y = Math.round(8 * getResources().getDisplayMetrics().density);

        if (windowManager != null) {
            windowManager.addView(overlayView, layoutParams);
        }
    }

    private void toggleMenu() {
        expanded = !expanded;
        expandedPanel.setVisibility(expanded ? View.VISIBLE : View.GONE);
        chevronView.setImageResource(expanded ? R.drawable.ic_chevron_up : R.drawable.ic_chevron_down);
        if (expanded) {
            layoutParams.flags &= ~WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE;
            panelController.render(SystemStatsHelper.collect(this));
        } else {
            layoutParams.flags |= WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE;
        }
        if (windowManager != null && overlayView != null) {
            windowManager.updateViewLayout(overlayView, layoutParams);
        }
    }

    private void refreshTelemetry() {
        SystemStatsHelper.DeviceStats st = SystemStatsHelper.collect(this);
        if (statsView != null) {
            statsView.setText(String.format(Locale.US, "RAM %d%% · BAT %d%%", st.ramPercent, st.batteryPercent));
        }
        if (expanded && panelController != null) {
            panelController.render(st);
        }
    }

    @Override
    public void onDestroy() {
        YouTubeClientHelper.stopAudio(null);
        handler.removeCallbacks(refreshRunnable);
        handler.removeCallbacks(hideToastRunnable);
        if (windowManager != null && overlayView != null) {
            windowManager.removeView(overlayView);
            overlayView = null;
        }
        super.onDestroy();
    }

    @Nullable
    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }
}
