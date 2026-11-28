package com.carrom.aimhelper.service;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.content.res.ColorStateList;
import android.graphics.PixelFormat;
import android.graphics.Point;
import android.graphics.RectF;
import android.os.Build;
import android.os.IBinder;
import android.view.ContextThemeWrapper;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.ImageButton;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.Nullable;
import androidx.core.app.NotificationCompat;
import androidx.core.app.ServiceCompat;
import androidx.core.view.ViewCompat;

import com.carrom.aimhelper.R;
import com.carrom.aimhelper.model.AimConfig;
import com.carrom.aimhelper.model.BoardPiece;
import com.carrom.aimhelper.state.AssistantStateHolder;
import com.carrom.aimhelper.state.ScreenMetricsHelper;
import com.carrom.aimhelper.ui.AimOverlayView;
import com.google.android.material.materialswitch.MaterialSwitch;

public class FloatingOverlayService extends Service {

    private static final String CHANNEL_ID = "carrom_overlay_channel";
    private static final int NOTIFICATION_ID = 1042;
    private static final float PASS_THROUGH_ALPHA = 0.72f;

    private WindowManager windowManager;
    private Context themedContext;
    private AimOverlayView aimOverlayView;
    private WindowManager.LayoutParams overlayParams;

    private View bubbleView;
    private WindowManager.LayoutParams bubbleParams;

    private View controlPanelView;
    private WindowManager.LayoutParams panelParams;

    private boolean isPanelExpanded = false;
    private boolean suppressUiEvents = false;

    private final AssistantStateHolder stateHolder = AssistantStateHolder.getInstance();
    private final AssistantStateHolder.OnStateChangedListener stateListener = this::syncUiWithState;

    @Nullable
    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    @Override
    public void onCreate() {
        super.onCreate();
        startForegroundNotification();
        windowManager = (WindowManager) getSystemService(WINDOW_SERVICE);
        themedContext = new ContextThemeWrapper(this, R.style.Theme_CarromAimAssistant);

        setupAimOverlayCanvas();
        setupFloatingBubble();
        setupControlPanel();

        stateHolder.addListener(stateListener);
        stateHolder.setOverlayServiceRunning(true);
        syncUiWithState();
    }

    private void startForegroundNotification() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel channel = new NotificationChannel(
                    CHANNEL_ID,
                    getString(R.string.notification_channel_name),
                    NotificationManager.IMPORTANCE_LOW
            );
            NotificationManager manager = getSystemService(NotificationManager.class);
            if (manager != null) {
                manager.createNotificationChannel(channel);
            }
        }
        Notification notification = new NotificationCompat.Builder(this, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_bubble_aim)
                .setContentTitle(getString(R.string.notification_title))
                .setContentText(getString(R.string.notification_text))
                .setOngoing(true)
                .build();

        int serviceType = Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE
                ? ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
                : 0;
        ServiceCompat.startForeground(this, NOTIFICATION_ID, notification, serviceType);
    }

    private void setupAimOverlayCanvas() {
        aimOverlayView = new AimOverlayView(this);
        Point screen = ScreenMetricsHelper.getRealScreenSize(this);
        RectF boardRect = stateHolder.computeBoardRectPx(screen.x, screen.y);

        overlayParams = new WindowManager.LayoutParams(
                Math.round(boardRect.width()),
                Math.round(boardRect.height()),
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                        | WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
                        | WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL
                        | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
                        | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
                PixelFormat.TRANSLUCENT
        );
        overlayParams.gravity = Gravity.TOP | Gravity.START;
        overlayParams.x = Math.round(boardRect.left);
        overlayParams.y = Math.round(boardRect.top);
        // Keep alpha strictly under 0.80f so Android 12+ never blocks touches underneath
        overlayParams.alpha = PASS_THROUGH_ALPHA;
        aimOverlayView.setBoardScopedWindow(true);
        windowManager.addView(aimOverlayView, overlayParams);
    }

    private void setupFloatingBubble() {
        bubbleView = LayoutInflater.from(themedContext).inflate(R.layout.view_floating_bubble, null);
        bubbleParams = new WindowManager.LayoutParams(
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                        | WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
                PixelFormat.TRANSLUCENT
        );
        bubbleParams.gravity = Gravity.TOP | Gravity.START;
        bubbleParams.x = 24;
        bubbleParams.y = 180;

        attachDraggableListener(bubbleView, bubbleParams, true);
        windowManager.addView(bubbleView, bubbleParams);
    }

    private void setupControlPanel() {
        controlPanelView = LayoutInflater.from(themedContext).inflate(R.layout.view_floating_control_panel, null);
        panelParams = new WindowManager.LayoutParams(
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                        | WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
                PixelFormat.TRANSLUCENT
        );
        panelParams.gravity = Gravity.TOP | Gravity.START;
        panelParams.x = 24;
        panelParams.y = 160;

        View dragHeader = controlPanelView.findViewById(R.id.panelHeaderDragHandle);
        attachDraggableListener(dragHeader, panelParams, false);

        ImageButton btnMinimize = controlPanelView.findViewById(R.id.btnMinimizePanel);
        btnMinimize.setOnClickListener(v -> collapseToBubble());

        MaterialSwitch switchAimLine = controlPanelView.findViewById(R.id.switchAimLine);
        MaterialSwitch switchAutoPlay = controlPanelView.findViewById(R.id.switchAutoPlay);
        MaterialSwitch switchCalibration = controlPanelView.findViewById(R.id.switchCalibration);

        switchAimLine.setOnCheckedChangeListener((buttonView, isChecked) -> {
            if (suppressUiEvents) return;
            stateHolder.updateConfig(cfg -> cfg.setAimLineEnabled(isChecked));
        });

        switchAutoPlay.setOnCheckedChangeListener((buttonView, isChecked) -> {
            if (suppressUiEvents) return;
            if (isChecked && CarromAccessibilityService.getInstance() == null) {
                suppressUiEvents = true;
                switchAutoPlay.setChecked(false);
                suppressUiEvents = false;
                Toast.makeText(this, "Enable Accessibility Gesture Service first", Toast.LENGTH_SHORT).show();
                return;
            }
            stateHolder.updateConfig(cfg -> {
                cfg.setAutoPlayEnabled(isChecked);
                if (isChecked) {
                    cfg.setCalibrationMode(false);
                }
            });
            if (!isChecked && CarromAccessibilityService.getInstance() != null) {
                CarromAccessibilityService.getInstance().stopAutoPlayImmediately();
            }
        });

        switchCalibration.setOnCheckedChangeListener((buttonView, isChecked) -> {
            if (suppressUiEvents) return;
            stateHolder.updateConfig(cfg -> {
                cfg.setCalibrationMode(isChecked);
                if (isChecked) {
                    cfg.setAutoPlayEnabled(false);
                }
            });
        });

        SeekBar seekStrikerPos = controlPanelView.findViewById(R.id.seekStrikerPos);
        TextView tvStrikerPosValue = controlPanelView.findViewById(R.id.tvStrikerPosValue);
        seekStrikerPos.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                float normX = 0.18f + (progress / 100f) * (0.82f - 0.18f);
                tvStrikerPosValue.setText(Math.round(normX * 100f) + "%");
                if (fromUser) {
                    stateHolder.updateStrikerBaselineX(normX);
                }
            }

            @Override
            public void onStartTrackingTouch(SeekBar seekBar) {
            }

            @Override
            public void onStopTrackingTouch(SeekBar seekBar) {
            }
        });

        SeekBar seekAngle = controlPanelView.findViewById(R.id.seekAngle);
        TextView tvAngleValue = controlPanelView.findViewById(R.id.tvAngleValue);
        seekAngle.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                float angle = progress - 180f;
                tvAngleValue.setText(Math.round(angle) + " deg");
                if (fromUser) {
                    stateHolder.updateConfig(cfg -> cfg.setAngleDegrees(angle));
                }
            }

            @Override
            public void onStartTrackingTouch(SeekBar seekBar) {
            }

            @Override
            public void onStopTrackingTouch(SeekBar seekBar) {
            }
        });

        SeekBar seekPower = controlPanelView.findViewById(R.id.seekPower);
        TextView tvPowerValue = controlPanelView.findViewById(R.id.tvPowerValue);
        seekPower.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                int clamped = Math.max(5, progress);
                tvPowerValue.setText(clamped + "%");
                if (fromUser) {
                    stateHolder.updateConfig(cfg -> cfg.setPowerPercent(clamped));
                }
            }

            @Override
            public void onStartTrackingTouch(SeekBar seekBar) {
            }

            @Override
            public void onStopTrackingTouch(SeekBar seekBar) {
            }
        });

        Button btnStep1 = controlPanelView.findViewById(R.id.btnStep1);
        Button btnStep2 = controlPanelView.findViewById(R.id.btnStep2);
        Button btnStep3 = controlPanelView.findViewById(R.id.btnStep3);
        btnStep1.setOnClickListener(v -> stateHolder.updateConfig(cfg -> cfg.setMaxChainSteps(1)));
        btnStep2.setOnClickListener(v -> stateHolder.updateConfig(cfg -> cfg.setMaxChainSteps(2)));
        btnStep3.setOnClickListener(v -> stateHolder.updateConfig(cfg -> cfg.setMaxChainSteps(3)));

        controlPanelView.findViewById(R.id.btnShootOnce).setOnClickListener(v -> {
            CarromAccessibilityService svc = CarromAccessibilityService.getInstance();
            if (svc == null) {
                Toast.makeText(this, "Accessibility Gesture Service not active", Toast.LENGTH_SHORT).show();
                return;
            }
            stateHolder.updateConfig(cfg -> cfg.setCalibrationMode(false));
            svc.executeConfiguredShot();
        });

        controlPanelView.findViewById(R.id.btnFitCarromPool).setOnClickListener(v -> {
            stateHolder.updateConfig(cfg -> {
                cfg.resetToCarromPoolPreset();
                cfg.setCalibrationMode(false);
            });
            Toast.makeText(this, "Board aligned to Carrom Pool", Toast.LENGTH_SHORT).show();
        });

        controlPanelView.findViewById(R.id.btnCloseService).setOnClickListener(v -> stopSelf());
    }

    private void attachDraggableListener(View handleView, WindowManager.LayoutParams targetParams, boolean openOnTap) {
        handleView.setOnTouchListener(new View.OnTouchListener() {
            private int initialX;
            private int initialY;
            private float initialTouchX;
            private float initialTouchY;
            private boolean moved;

            @Override
            public boolean onTouch(View v, MotionEvent event) {
                switch (event.getActionMasked()) {
                    case MotionEvent.ACTION_DOWN:
                        initialX = targetParams.x;
                        initialY = targetParams.y;
                        initialTouchX = event.getRawX();
                        initialTouchY = event.getRawY();
                        moved = false;
                        return true;

                    case MotionEvent.ACTION_MOVE:
                        int dx = Math.round(event.getRawX() - initialTouchX);
                        int dy = Math.round(event.getRawY() - initialTouchY);
                        if (Math.abs(dx) > 8 || Math.abs(dy) > 8) {
                            moved = true;
                        }
                        targetParams.x = initialX + dx;
                        targetParams.y = initialY + dy;
                        View viewToUpdate = openOnTap ? bubbleView : controlPanelView;
                        if (viewToUpdate.getWindowToken() != null) {
                            windowManager.updateViewLayout(viewToUpdate, targetParams);
                        }
                        return true;

                    case MotionEvent.ACTION_UP:
                        if (!moved && openOnTap) {
                            expandToPanel();
                        }
                        return true;
                }
                return false;
            }
        });
    }

    private void expandToPanel() {
        if (isPanelExpanded) {
            return;
        }
        isPanelExpanded = true;
        if (bubbleView.getWindowToken() != null) {
            windowManager.removeView(bubbleView);
        }
        panelParams.x = bubbleParams.x;
        panelParams.y = bubbleParams.y;
        windowManager.addView(controlPanelView, panelParams);
        syncUiWithState();
    }

    private void collapseToBubble() {
        if (!isPanelExpanded) {
            return;
        }
        isPanelExpanded = false;
        if (controlPanelView.getWindowToken() != null) {
            windowManager.removeView(controlPanelView);
        }
        bubbleParams.x = panelParams.x;
        bubbleParams.y = panelParams.y;
        windowManager.addView(bubbleView, bubbleParams);
    }

    private void syncUiWithState() {
        AimConfig cfg = stateHolder.getConfigSnapshot();
        updateOverlayWindowGeometry(cfg);

        if (controlPanelView == null) {
            return;
        }

        suppressUiEvents = true;
        MaterialSwitch switchAimLine = controlPanelView.findViewById(R.id.switchAimLine);
        MaterialSwitch switchAutoPlay = controlPanelView.findViewById(R.id.switchAutoPlay);
        MaterialSwitch switchCalibration = controlPanelView.findViewById(R.id.switchCalibration);
        switchAimLine.setChecked(cfg.isAimLineEnabled());
        switchAutoPlay.setChecked(cfg.isAutoPlayEnabled());
        switchCalibration.setChecked(cfg.isCalibrationMode());

        BoardPiece striker = stateHolder.getStrikerSnapshot();
        int strikerProgress = Math.round(((striker.getNormX() - 0.18f) / (0.82f - 0.18f)) * 100f);
        strikerProgress = Math.max(0, Math.min(100, strikerProgress));
        SeekBar seekStrikerPos = controlPanelView.findViewById(R.id.seekStrikerPos);
        TextView tvStrikerPosValue = controlPanelView.findViewById(R.id.tvStrikerPosValue);
        seekStrikerPos.setProgress(strikerProgress);
        tvStrikerPosValue.setText(Math.round(striker.getNormX() * 100f) + "%");

        SeekBar seekAngle = controlPanelView.findViewById(R.id.seekAngle);
        SeekBar seekPower = controlPanelView.findViewById(R.id.seekPower);
        TextView tvAngleValue = controlPanelView.findViewById(R.id.tvAngleValue);
        TextView tvPowerValue = controlPanelView.findViewById(R.id.tvPowerValue);

        seekAngle.setProgress(Math.round(cfg.getAngleDegrees() + 180f));
        seekPower.setProgress(cfg.getPowerPercent());
        tvAngleValue.setText(Math.round(cfg.getAngleDegrees()) + " deg");
        tvPowerValue.setText(cfg.getPowerPercent() + "%");
        suppressUiEvents = false;

        highlightStepButton(controlPanelView.findViewById(R.id.btnStep1), cfg.getMaxChainSteps() == 1);
        highlightStepButton(controlPanelView.findViewById(R.id.btnStep2), cfg.getMaxChainSteps() == 2);
        highlightStepButton(controlPanelView.findViewById(R.id.btnStep3), cfg.getMaxChainSteps() == 3);
    }

    private void updateOverlayWindowGeometry(AimConfig cfg) {
        if (aimOverlayView == null || aimOverlayView.getWindowToken() == null) {
            return;
        }
        boolean shouldShow = cfg.isAimLineEnabled() || cfg.isCalibrationMode();
        if (!shouldShow) {
            aimOverlayView.setVisibility(View.GONE);
            overlayParams.width = 0;
            overlayParams.height = 0;
            overlayParams.flags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                    | WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
                    | WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL;
            windowManager.updateViewLayout(aimOverlayView, overlayParams);
            return;
        }

        aimOverlayView.setVisibility(View.VISIBLE);
        if (cfg.isCalibrationMode()) {
            aimOverlayView.setBoardScopedWindow(false);
            overlayParams.x = 0;
            overlayParams.y = 0;
            overlayParams.width = WindowManager.LayoutParams.MATCH_PARENT;
            overlayParams.height = WindowManager.LayoutParams.MATCH_PARENT;
            overlayParams.alpha = 0.90f;
            overlayParams.flags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                    | WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL
                    | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
                    | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS;
        } else {
            Point screen = ScreenMetricsHelper.getRealScreenSize(this);
            RectF boardRect = stateHolder.computeBoardRectPx(screen.x, screen.y);
            aimOverlayView.setBoardScopedWindow(true);
            overlayParams.x = Math.round(boardRect.left);
            overlayParams.y = Math.round(boardRect.top);
            overlayParams.width = Math.max(1, Math.round(boardRect.width()));
            overlayParams.height = Math.max(1, Math.round(boardRect.height()));
            overlayParams.alpha = PASS_THROUGH_ALPHA;
            overlayParams.flags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                    | WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
                    | WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL
                    | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
                    | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS;
        }
        windowManager.updateViewLayout(aimOverlayView, overlayParams);
        aimOverlayView.invalidate();
    }

    private void highlightStepButton(Button button, boolean selected) {
        int bgColor = selected ? 0xFF22D3EE : 0xFF2D3643;
        ViewCompat.setBackgroundTintList(button, ColorStateList.valueOf(bgColor));
        button.setTextColor(selected ? 0xFF0E1116 : 0xFFF3F6FA);
    }

    @Override
    public void onDestroy() {
        super.onDestroy();
        stateHolder.removeListener(stateListener);
        stateHolder.updateConfig(cfg -> {
            cfg.setAutoPlayEnabled(false);
            cfg.setCalibrationMode(false);
        });
        stateHolder.setOverlayServiceRunning(false);

        if (CarromAccessibilityService.getInstance() != null) {
            CarromAccessibilityService.getInstance().stopAutoPlayImmediately();
        }
        if (aimOverlayView != null && aimOverlayView.getWindowToken() != null) {
            windowManager.removeView(aimOverlayView);
        }
        if (bubbleView != null && bubbleView.getWindowToken() != null) {
            windowManager.removeView(bubbleView);
        }
        if (controlPanelView != null && controlPanelView.getWindowToken() != null) {
            windowManager.removeView(controlPanelView);
        }
    }
}
