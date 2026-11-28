package com.carrom.aimhelper.service;

import android.accessibilityservice.AccessibilityService;
import android.accessibilityservice.GestureDescription;
import android.graphics.Path;
import android.graphics.Point;
import android.graphics.RectF;
import android.os.Handler;
import android.os.Looper;
import android.view.accessibility.AccessibilityEvent;

import com.carrom.aimhelper.model.AimConfig;
import com.carrom.aimhelper.model.BoardPiece;
import com.carrom.aimhelper.state.AssistantStateHolder;
import com.carrom.aimhelper.state.ScreenMetricsHelper;

public class CarromAccessibilityService extends AccessibilityService {

    private static volatile CarromAccessibilityService instance;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final AssistantStateHolder stateHolder = AssistantStateHolder.getInstance();
    private volatile boolean isAutoPlayLoopRunning = false;
    private volatile boolean isDispatchingGesture = false;

    private final AssistantStateHolder.OnStateChangedListener stateListener = this::syncAutoPlayLoop;

    private final Runnable autoPlayRunnable = new Runnable() {
        @Override
        public void run() {
            AimConfig cfg = stateHolder.getConfigSnapshot();
            if (!cfg.isAutoPlayEnabled() || cfg.isCalibrationMode()) {
                isAutoPlayLoopRunning = false;
                return;
            }
            executeConfiguredShot();
            handler.postDelayed(this, cfg.getAutoPlayCooldownMs());
        }
    };

    public static CarromAccessibilityService getInstance() {
        return instance;
    }

    @Override
    protected void onServiceConnected() {
        super.onServiceConnected();
        instance = this;
        stateHolder.addListener(stateListener);
        syncAutoPlayLoop();
    }

    @Override
    public void onAccessibilityEvent(AccessibilityEvent event) {
    }

    @Override
    public void onInterrupt() {
        stopAutoPlayImmediately();
    }

    @Override
    public void onDestroy() {
        super.onDestroy();
        stopAutoPlayImmediately();
        stateHolder.removeListener(stateListener);
        instance = null;
    }

    private void syncAutoPlayLoop() {
        AimConfig cfg = stateHolder.getConfigSnapshot();
        boolean shouldRun = cfg.isAutoPlayEnabled() && !cfg.isCalibrationMode();
        if (shouldRun && !isAutoPlayLoopRunning) {
            isAutoPlayLoopRunning = true;
            handler.removeCallbacks(autoPlayRunnable);
            handler.postDelayed(autoPlayRunnable, 450L);
        } else if (!shouldRun && isAutoPlayLoopRunning) {
            stopAutoPlayImmediately();
        }
    }

    public void stopAutoPlayImmediately() {
        isAutoPlayLoopRunning = false;
        handler.removeCallbacks(autoPlayRunnable);
    }

    public void executeConfiguredShot() {
        if (isDispatchingGesture) {
            return;
        }
        Point screen = ScreenMetricsHelper.getRealScreenSize(this);
        int screenW = screen.x;
        int screenH = screen.y;

        AimConfig config = stateHolder.getConfigSnapshot();
        RectF boardRect = stateHolder.computeBoardRectPx(screenW, screenH);
        BoardPiece striker = stateHolder.getStrikerSnapshot();

        float startX = boardRect.left + striker.getNormX() * boardRect.width();
        float startY = boardRect.top + striker.getNormY() * boardRect.height();

        double rad = Math.toRadians(config.getAngleDegrees());
        float pullDistance = 35f + (config.getPowerPercent() / 100f) * config.getMaxPullRadiusPx();

        float endX = startX - (float) Math.cos(rad) * pullDistance;
        float endY = startY - (float) Math.sin(rad) * pullDistance;

        endX = Math.max(12f, Math.min(screenW - 12f, endX));
        endY = Math.max(12f, Math.min(screenH - 12f, endY));

        Path dragPath = new Path();
        dragPath.moveTo(startX, startY);
        dragPath.lineTo(endX, endY);

        long durationMs = 260L + (long) ((config.getPowerPercent() / 100f) * 240L);
        GestureDescription.StrokeDescription stroke =
                new GestureDescription.StrokeDescription(dragPath, 0L, durationMs);
        GestureDescription gesture = new GestureDescription.Builder()
                .addStroke(stroke)
                .build();

        isDispatchingGesture = true;
        boolean dispatched = dispatchGesture(gesture, new GestureResultCallback() {
            @Override
            public void onCompleted(GestureDescription gestureDescription) {
                isDispatchingGesture = false;
            }

            @Override
            public void onCancelled(GestureDescription gestureDescription) {
                isDispatchingGesture = false;
            }
        }, null);

        if (!dispatched) {
            isDispatchingGesture = false;
        }
    }
}
