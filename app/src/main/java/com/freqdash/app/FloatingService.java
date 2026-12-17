package com.freqdash.app;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.Service;
import android.content.Intent;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.TextView;

import androidx.core.app.NotificationCompat;

import java.util.Locale;

public class FloatingService extends Service {

    private static final String CH_ID = "freqdash_overlay";
    private static final int NOTIF_ID = 1001;
    private static final long POLL_MS = 1000;

    private WindowManager wm;
    private WindowManager.LayoutParams params;
    private View overlay;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final CpuGpuReader reader = new CpuGpuReader();

    private FrameLayout blockCpu;
    private FrameLayout blockGpu;
    private TextView cpuFreq;
    private TextView gpuFreq;
    private TextView modeLabel;

    private PowerMode currentMode = PowerMode.ECO;

    private final Runnable poll = new Runnable() {
        @Override
        public void run() {
            refresh();
            handler.postDelayed(this, POLL_MS);
        }
    };

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    @Override
    public void onCreate() {
        super.onCreate();
        wm = (WindowManager) getSystemService(WINDOW_SERVICE);
        createChannel();
        startForeground(NOTIF_ID, buildNotification());
        inflateOverlay();
        handler.postDelayed(poll, POLL_MS);
    }

    private void inflateOverlay() {
        overlay = View.inflate(this, R.layout.overlay, null);
        blockCpu = overlay.findViewById(R.id.blockCpu);
        blockGpu = overlay.findViewById(R.id.blockGpu);
        cpuFreq = overlay.findViewById(R.id.cpuFreq);
        gpuFreq = overlay.findViewById(R.id.gpuFreq);
        modeLabel = overlay.findViewById(R.id.modeLabel);

        params = new WindowManager.LayoutParams(
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.WRAP_CONTENT,
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.O
                        ? WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
                        : WindowManager.LayoutParams.TYPE_PHONE,
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL
                        | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
                android.graphics.PixelFormat.TRANSLUCENT);
        params.gravity = Gravity.TOP | Gravity.START;
        params.x = 40;
        params.y = 160;

        overlay.setOnTouchListener(dragTouch);
        applyMode();
        wm.addView(overlay, params);
    }

    private final View.OnTouchListener dragTouch = new View.OnTouchListener() {
        private int initialX, initialY;
        private float touchX, touchY;

        @Override
        public boolean onTouch(View v, MotionEvent e) {
            switch (e.getAction()) {
                case MotionEvent.ACTION_DOWN:
                    initialX = params.x;
                    initialY = params.y;
                    touchX = e.getRawX();
                    touchY = e.getRawY();
                    return true;
                case MotionEvent.ACTION_MOVE:
                    params.x = initialX + (int) (e.getRawX() - touchX);
                    params.y = initialY + (int) (e.getRawY() - touchY);
                    wm.updateViewLayout(overlay, params);
                    return true;
                case MotionEvent.ACTION_UP:
                    boolean tap = Math.abs(e.getRawX() - touchX) < 10
                            && Math.abs(e.getRawY() - touchY) < 10;
                    if (tap) {
                        currentMode = currentMode.next();
                        applyMode();
                    }
                    return true;
            }
            return false;
        }
    };

    private void applyMode() {
        modeLabel.setText(currentMode.label);
        modeLabel.setTextColor(currentMode.color);
        ((GradientDrawable) blockCpu.getBackground()).setStrokeColor(currentMode.color);
        ((GradientDrawable) blockGpu.getBackground()).setStrokeColor(currentMode.color);
    }

    private void refresh() {
        CpuGpuReader.Snapshot s = reader.read();
        cpuFreq.setText(s.cpuGHz != null
                ? String.format(Locale.US, "%.2f", s.cpuGHz) : "--.--");
        gpuFreq.setText(s.gpuMHz != null ? String.valueOf(s.gpuMHz) : "---");
    }

    private void createChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel ch = new NotificationChannel(
                    CH_ID, getString(R.string.notify_channel),
                    NotificationManager.IMPORTANCE_LOW);
            NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
            if (nm != null) nm.createNotificationChannel(ch);
        }
    }

    private Notification buildNotification() {
        return new NotificationCompat.Builder(this, CH_ID)
                .setContentTitle(getString(R.string.notify_title))
                .setContentText(getString(R.string.notify_text))
                .setSmallIcon(android.R.drawable.stat_sys_warning)
                .setOngoing(true)
                .build();
    }

    @Override
    public void onDestroy() {
        handler.removeCallbacks(poll);
        if (overlay != null) {
            wm.removeView(overlay);
            overlay = null;
        }
        super.onDestroy();
    }
}
