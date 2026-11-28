package com.carrom.aimhelper;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;

import com.carrom.aimhelper.service.CarromAccessibilityService;
import com.carrom.aimhelper.service.FloatingOverlayService;
import com.carrom.aimhelper.state.AssistantStateHolder;
import com.google.android.material.button.MaterialButton;

public class MainActivity extends AppCompatActivity {

    private static final int REQ_POST_NOTIFICATIONS = 2001;

    private TextView tvOverlayStatus;
    private TextView tvAccessibilityStatus;
    private MaterialButton btnToggleOverlayService;

    private final AssistantStateHolder stateHolder = AssistantStateHolder.getInstance();
    private final AssistantStateHolder.OnStateChangedListener stateListener = this::refreshStatusUi;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        tvOverlayStatus = findViewById(R.id.tvOverlayStatus);
        tvAccessibilityStatus = findViewById(R.id.tvAccessibilityStatus);
        btnToggleOverlayService = findViewById(R.id.btnToggleOverlayService);

        findViewById(R.id.btnOverlayPermission).setOnClickListener(v -> {
            Intent intent = new Intent(
                    Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    Uri.parse("package:" + getPackageName())
            );
            startActivity(intent);
        });

        findViewById(R.id.btnAccessibilityPermission).setOnClickListener(v -> {
            Intent intent = new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS);
            startActivity(intent);
        });

        btnToggleOverlayService.setOnClickListener(v -> toggleOverlayService());

        findViewById(R.id.btnOpenTestBoard).setOnClickListener(v ->
                startActivity(new Intent(this, TestBoardActivity.class))
        );

        requestNotificationPermissionIfNeeded();
    }

    @Override
    protected void onResume() {
        super.onResume();
        stateHolder.addListener(stateListener);
        refreshStatusUi();
    }

    @Override
    protected void onPause() {
        super.onPause();
        stateHolder.removeListener(stateListener);
    }

    private void requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
                    != PackageManager.PERMISSION_GRANTED) {
                ActivityCompat.requestPermissions(
                        this,
                        new String[]{Manifest.permission.POST_NOTIFICATIONS},
                        REQ_POST_NOTIFICATIONS
                );
            }
        }
    }

    private void toggleOverlayService() {
        if (stateHolder.isOverlayServiceRunning()) {
            stopService(new Intent(this, FloatingOverlayService.class));
            return;
        }
        if (!Settings.canDrawOverlays(this)) {
            Toast.makeText(this, "Grant Display Over Other Apps permission first", Toast.LENGTH_SHORT).show();
            return;
        }
        Intent serviceIntent = new Intent(this, FloatingOverlayService.class);
        ContextCompat.startForegroundService(this, serviceIntent);
    }

    private void refreshStatusUi() {
        boolean hasOverlay = Settings.canDrawOverlays(this);
        boolean hasAccessibility = CarromAccessibilityService.getInstance() != null;

        tvOverlayStatus.setText(hasOverlay ? R.string.status_granted : R.string.status_missing);
        tvOverlayStatus.setTextColor(ContextCompat.getColor(
                this,
                hasOverlay ? R.color.accent_emerald : R.color.accent_amber
        ));

        tvAccessibilityStatus.setText(hasAccessibility ? R.string.status_granted : R.string.status_missing);
        tvAccessibilityStatus.setTextColor(ContextCompat.getColor(
                this,
                hasAccessibility ? R.color.accent_emerald : R.color.accent_amber
        ));

        boolean running = stateHolder.isOverlayServiceRunning();
        btnToggleOverlayService.setText(running ? R.string.btn_stop_bubble : R.string.btn_start_bubble);
        btnToggleOverlayService.setIconResource(running ? R.drawable.ic_stop : R.drawable.ic_play);
    }
}
