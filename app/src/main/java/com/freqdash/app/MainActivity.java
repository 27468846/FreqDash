package com.freqdash.app;

import android.Manifest;
import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.widget.Button;
import android.widget.TextView;
import android.widget.Toast;

public class MainActivity extends Activity {

    private Button toggle;
    private TextView status;
    private boolean running = false;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        setContentView(R.layout.activity_main);
        toggle = findViewById(R.id.toggle);
        status = findViewById(R.id.status);

        if (Build.VERSION.SDK_INT >= 33
                && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 10);
        }

        toggle.setOnClickListener(v -> {
            if (!canOverlay()) {
                requestOverlay();
                return;
            }
            Intent svc = new Intent(this, FloatingService.class);
            if (running) {
                stopService(svc);
                running = false;
            } else {
                startService(svc);
                running = true;
            }
            sync();
        });
        sync();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (canOverlay() && !running) {
            startService(new Intent(this, FloatingService.class));
            running = true;
        }
        sync();
    }

    private boolean canOverlay() {
        return Build.VERSION.SDK_INT < Build.VERSION_CODES.O
                || Settings.canDrawOverlays(this);
    }

    private void requestOverlay() {
        Intent i = new Intent(
                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                Uri.parse("package:" + getPackageName()));
        startActivity(i);
        Toast.makeText(this, "请先授予悬浮窗权限", Toast.LENGTH_SHORT).show();
    }

    private void sync() {
        status.setText(running
                ? "悬浮窗运行中 · 点按悬浮条切换性能配色，拖动可移动"
                : "悬浮窗未开启");
        toggle.setText(running ? "关闭悬浮窗" : "开启悬浮窗");
    }
}
