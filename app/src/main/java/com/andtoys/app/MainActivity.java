package com.andtoys.app;

import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.view.View;
import android.widget.Button;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import java.util.Locale;

public class MainActivity extends AppCompatActivity {

    private TextView tvPermissionStatus;
    private TextView tvDeviceSummary;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        tvPermissionStatus = findViewById(R.id.tv_permission_status);
        tvDeviceSummary = findViewById(R.id.tv_device_summary);
        Button btnOverlay = findViewById(R.id.btn_overlay_permission);
        Button btnStart = findViewById(R.id.btn_start_island);
        Button btnStop = findViewById(R.id.btn_stop_island);

        btnOverlay.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Intent intent = new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                        Uri.parse("package:" + getPackageName()));
                startActivity(intent);
            }
        });

        btnStart.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (!Settings.canDrawOverlays(MainActivity.this)) {
                    Toast.makeText(MainActivity.this,
                            "Please grant Overlay Permission first.", Toast.LENGTH_SHORT).show();
                    return;
                }
                Intent svc = new Intent(MainActivity.this, DynamicIslandService.class);
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    startForegroundService(svc);
                } else {
                    startService(svc);
                }
                Toast.makeText(MainActivity.this,
                        "Dynamic Island launched at the top of the screen.", Toast.LENGTH_SHORT).show();
            }
        });

        btnStop.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                stopService(new Intent(MainActivity.this, DynamicIslandService.class));
                Toast.makeText(MainActivity.this, "Dynamic Island stopped.", Toast.LENGTH_SHORT).show();
            }
        });
    }

    @Override
    protected void onResume() {
        super.onResume();
        boolean granted = Settings.canDrawOverlays(this);
        tvPermissionStatus.setText("Overlay permission: " + (granted ? "Granted ✓" : "Required"));

        SystemStatsHelper.DeviceStats st = SystemStatsHelper.collect(this);
        tvDeviceSummary.setText(String.format(Locale.US,
                "%s · %s\nRAM: %d%% (%.1f/%.1f GB) · Battery: %d%% (%.1f°C)",
                st.deviceModel, st.androidVersion, st.ramPercent,
                st.ramUsedGb, st.ramTotalGb, st.batteryPercent, st.batteryTempC));
    }
}
