package com.carrom.aimhelper.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.os.Handler;
import android.os.Looper;
import android.util.AttributeSet;
import android.view.MotionEvent;
import android.view.View;

import androidx.annotation.Nullable;

import com.carrom.aimhelper.model.BoardPiece;
import com.carrom.aimhelper.state.AssistantStateHolder;

import java.util.ArrayList;
import java.util.List;

public class VirtualCarromBoardView extends View {

    private static class SimDisk {
        String id;
        BoardPiece.Type type;
        float x;
        float y;
        float vx;
        float vy;
        float radius;
        float mass;
        boolean pocketed;
    }

    private final List<SimDisk> disks = new ArrayList<>();
    private final RectF playSurface = new RectF();
    private final RectF outerFrame = new RectF();
    private final Handler frameHandler = new Handler(Looper.getMainLooper());
    private final AssistantStateHolder stateHolder = AssistantStateHolder.getInstance();

    private final Paint framePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint surfacePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint linePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint pocketPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint diskFillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint diskStrokePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint dragLinePaint = new Paint(Paint.ANTI_ALIAS_FLAG);

    private boolean isDraggingStriker = false;
    private float dragCurrentX = 0f;
    private float dragCurrentY = 0f;
    private boolean physicsRunning = false;
    private long lastTickMs = 0L;

    private final Runnable physicsRunnable = new Runnable() {
        @Override
        public void run() {
            if (!physicsRunning) {
                return;
            }
            long now = System.currentTimeMillis();
            float dt = Math.min(0.032f, Math.max(0.008f, (now - lastTickMs) / 1000f));
            lastTickMs = now;
            boolean stillMoving = stepPhysics(dt);
            syncDisksToStateHolder();
            invalidate();
            if (stillMoving) {
                frameHandler.postDelayed(this, 16L);
            } else {
                physicsRunning = false;
                resetStrikerPositionOnly();
                syncDisksToStateHolder();
                invalidate();
            }
        }
    };

    public VirtualCarromBoardView(Context context) {
        super(context);
        init();
    }

    public VirtualCarromBoardView(Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        init();
    }

    private void init() {
        framePaint.setStyle(Paint.Style.FILL);
        framePaint.setColor(0xFF3A2618);

        surfacePaint.setStyle(Paint.Style.FILL);
        surfacePaint.setColor(0xFFE7D3B0);

        linePaint.setStyle(Paint.Style.STROKE);
        linePaint.setStrokeWidth(3f);
        linePaint.setColor(0xAA7F1D1D);

        pocketPaint.setStyle(Paint.Style.FILL);
        pocketPaint.setColor(0xFF111317);

        diskFillPaint.setStyle(Paint.Style.FILL);

        diskStrokePaint.setStyle(Paint.Style.STROKE);
        diskStrokePaint.setStrokeWidth(3f);
        diskStrokePaint.setColor(0xFF1F2937);

        dragLinePaint.setStyle(Paint.Style.STROKE);
        dragLinePaint.setStrokeWidth(5f);
        dragLinePaint.setColor(0xFF2563EB);
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        float size = Math.min(w, h) * 0.94f;
        float left = (w - size) / 2f;
        float top = (h - size) / 2f;
        outerFrame.set(left, top, left + size, top + size);

        float frameBorder = size * 0.06f;
        playSurface.set(
                outerFrame.left + frameBorder,
                outerFrame.top + frameBorder,
                outerFrame.right - frameBorder,
                outerFrame.bottom - frameBorder
        );

        calibrateOverlayBoundsToThisBoard();
        resetBoard();
    }

    public void calibrateOverlayBoundsToThisBoard() {
        android.graphics.Point screen = com.carrom.aimhelper.state.ScreenMetricsHelper.getRealScreenSize(getContext());
        if (screen.x <= 0 || screen.y <= 0) {
            return;
        }
        int[] loc = new int[2];
        getLocationOnScreen(loc);
        float screenL = loc[0] + playSurface.left;
        float screenT = loc[1] + playSurface.top;
        float screenR = loc[0] + playSurface.right;
        float screenB = loc[1] + playSurface.bottom;

        float sw = screen.x;
        float sh = screen.y;

        stateHolder.updateConfig(cfg -> {
            cfg.setUseCustomBounds(true);
            cfg.setCustomLeftNorm(screenL / sw);
            cfg.setCustomTopNorm(screenT / sh);
            cfg.setCustomRightNorm(screenR / sw);
            cfg.setCustomBottomNorm(screenB / sh);
        });
    }

    public void resetBoard() {
        physicsRunning = false;
        frameHandler.removeCallbacks(physicsRunnable);
        stateHolder.resetDefaultPieces();
        loadFromStateHolder();
        invalidate();
    }

    private void loadFromStateHolder() {
        disks.clear();
        float minDim = Math.min(playSurface.width(), playSurface.height());
        for (BoardPiece p : stateHolder.getPiecesSnapshot()) {
            SimDisk disk = new SimDisk();
            disk.id = p.getId();
            disk.type = p.getType();
            disk.x = playSurface.left + p.getNormX() * playSurface.width();
            disk.y = playSurface.top + p.getNormY() * playSurface.height();
            disk.radius = p.getRadiusNorm() * minDim;
            disk.mass = p.getMass();
            disk.pocketed = false;
            disks.add(disk);
        }
    }

    private void resetStrikerPositionOnly() {
        for (SimDisk d : disks) {
            if (d.type == BoardPiece.Type.STRIKER) {
                d.x = playSurface.left + 0.50f * playSurface.width();
                d.y = playSurface.top + AssistantStateHolder.STRIKER_BASELINE_Y_NORM * playSurface.height();
                d.vx = 0f;
                d.vy = 0f;
                d.pocketed = false;
                break;
            }
        }
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        canvas.drawRoundRect(outerFrame, 28f, 28f, framePaint);
        canvas.drawRoundRect(playSurface, 12f, 12f, surfacePaint);

        float w = playSurface.width();
        float cx = playSurface.centerX();
        float cy = playSurface.centerY();

        canvas.drawCircle(cx, cy, w * 0.14f, linePaint);
        float baseY = playSurface.top + w * 0.82f;
        canvas.drawLine(playSurface.left + w * 0.18f, baseY - 12f, playSurface.right - w * 0.18f, baseY - 12f, linePaint);
        canvas.drawLine(playSurface.left + w * 0.18f, baseY + 12f, playSurface.right - w * 0.18f, baseY + 12f, linePaint);

        float pocketR = w * 0.052f;
        float inset = pocketR * 1.1f;
        canvas.drawCircle(playSurface.left + inset, playSurface.top + inset, pocketR, pocketPaint);
        canvas.drawCircle(playSurface.right - inset, playSurface.top + inset, pocketR, pocketPaint);
        canvas.drawCircle(playSurface.left + inset, playSurface.bottom - inset, pocketR, pocketPaint);
        canvas.drawCircle(playSurface.right - inset, playSurface.bottom - inset, pocketR, pocketPaint);

        SimDisk striker = null;
        for (SimDisk d : disks) {
            if (d.pocketed) {
                continue;
            }
            if (d.type == BoardPiece.Type.STRIKER) {
                striker = d;
                diskFillPaint.setColor(0xFF06B6D4);
            } else if (d.type == BoardPiece.Type.QUEEN) {
                diskFillPaint.setColor(0xFFDC2626);
            } else if (d.type == BoardPiece.Type.WHITE) {
                diskFillPaint.setColor(0xFFFAF5E8);
            } else {
                diskFillPaint.setColor(0xFF27272A);
            }
            canvas.drawCircle(d.x, d.y, d.radius, diskFillPaint);
            canvas.drawCircle(d.x, d.y, d.radius, diskStrokePaint);
        }

        if (isDraggingStriker && striker != null) {
            canvas.drawLine(striker.x, striker.y, dragCurrentX, dragCurrentY, dragLinePaint);
        }
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        SimDisk striker = findStriker();
        if (striker == null || physicsRunning) {
            return false;
        }
        float x = event.getX();
        float y = event.getY();

        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                if (Math.hypot(x - striker.x, y - striker.y) <= striker.radius * 2.8f) {
                    isDraggingStriker = true;
                    dragCurrentX = x;
                    dragCurrentY = y;
                    invalidate();
                    return true;
                }
                return false;

            case MotionEvent.ACTION_MOVE:
                if (isDraggingStriker) {
                    dragCurrentX = x;
                    dragCurrentY = y;
                    invalidate();
                    return true;
                }
                return false;

            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                if (isDraggingStriker) {
                    isDraggingStriker = false;
                    float dx = striker.x - x;
                    float dy = striker.y - y;
                    float pullDist = (float) Math.hypot(dx, dy);
                    if (pullDist > 16f) {
                        float speedScale = Math.min(1f, pullDist / 220f) * 2300f;
                        striker.vx = (dx / pullDist) * speedScale;
                        striker.vy = (dy / pullDist) * speedScale;
                        physicsRunning = true;
                        lastTickMs = System.currentTimeMillis();
                        frameHandler.post(physicsRunnable);
                    }
                    invalidate();
                    return true;
                }
                return false;
        }
        return super.onTouchEvent(event);
    }

    private SimDisk findStriker() {
        for (SimDisk d : disks) {
            if (d.type == BoardPiece.Type.STRIKER) {
                return d;
            }
        }
        return null;
    }

    private boolean stepPhysics(float dt) {
        boolean moving = false;
        float friction = 1650f;

        for (SimDisk d : disks) {
            if (d.pocketed) {
                continue;
            }
            d.x += d.vx * dt;
            d.y += d.vy * dt;

            if (d.x - d.radius < playSurface.left) {
                d.x = playSurface.left + d.radius;
                d.vx = Math.abs(d.vx) * 0.84f;
            } else if (d.x + d.radius > playSurface.right) {
                d.x = playSurface.right - d.radius;
                d.vx = -Math.abs(d.vx) * 0.84f;
            }
            if (d.y - d.radius < playSurface.top) {
                d.y = playSurface.top + d.radius;
                d.vy = Math.abs(d.vy) * 0.84f;
            } else if (d.y + d.radius > playSurface.bottom) {
                d.y = playSurface.bottom - d.radius;
                d.vy = -Math.abs(d.vy) * 0.84f;
            }

            if (d.type != BoardPiece.Type.STRIKER && isInPocket(d.x, d.y)) {
                d.pocketed = true;
                d.vx = 0f;
                d.vy = 0f;
                continue;
            }

            float spd = (float) Math.hypot(d.vx, d.vy);
            if (spd > 1f) {
                float newSpd = Math.max(0f, spd - friction * dt);
                d.vx = (d.vx / spd) * newSpd;
                d.vy = (d.vy / spd) * newSpd;
                if (newSpd > 25f) {
                    moving = true;
                } else {
                    d.vx = 0f;
                    d.vy = 0f;
                }
            }
        }

        for (int i = 0; i < disks.size(); i++) {
            SimDisk a = disks.get(i);
            if (a.pocketed) continue;
            for (int j = i + 1; j < disks.size(); j++) {
                SimDisk b = disks.get(j);
                if (b.pocketed) continue;

                float dx = b.x - a.x;
                float dy = b.y - a.y;
                float dist = (float) Math.hypot(dx, dy);
                float minDist = a.radius + b.radius;
                if (dist > 0.001f && dist < minDist) {
                    float nx = dx / dist;
                    float ny = dy / dist;
                    float overlap = (minDist - dist) * 0.5f;
                    a.x -= nx * overlap;
                    a.y -= ny * overlap;
                    b.x += nx * overlap;
                    b.y += ny * overlap;

                    float rvx = b.vx - a.vx;
                    float rvy = b.vy - a.vy;
                    float velAlongNormal = rvx * nx + rvy * ny;
                    if (velAlongNormal < 0f) {
                        float restitution = 0.92f;
                        float jImpulse = -(1f + restitution) * velAlongNormal / (1f / a.mass + 1f / b.mass);
                        a.vx -= (jImpulse / a.mass) * nx;
                        a.vy -= (jImpulse / a.mass) * ny;
                        b.vx += (jImpulse / b.mass) * nx;
                        b.vy += (jImpulse / b.mass) * ny;
                    }
                }
            }
        }
        return moving;
    }

    private boolean isInPocket(float x, float y) {
        float w = playSurface.width();
        float pocketR = w * 0.055f;
        float inset = pocketR * 1.05f;
        float[][] pockets = new float[][]{
                {playSurface.left + inset, playSurface.top + inset},
                {playSurface.right - inset, playSurface.top + inset},
                {playSurface.left + inset, playSurface.bottom - inset},
                {playSurface.right - inset, playSurface.bottom - inset}
        };
        for (float[] p : pockets) {
            if (Math.hypot(x - p[0], y - p[1]) <= pocketR) {
                return true;
            }
        }
        return false;
    }

    private void syncDisksToStateHolder() {
        if (playSurface.width() <= 1f || playSurface.height() <= 1f) {
            return;
        }
        float minDim = Math.min(playSurface.width(), playSurface.height());
        List<BoardPiece> updated = new ArrayList<>();
        for (SimDisk d : disks) {
            if (d.pocketed) {
                continue;
            }
            float nx = (d.x - playSurface.left) / playSurface.width();
            float ny = (d.y - playSurface.top) / playSurface.height();
            updated.add(new BoardPiece(d.id, d.type, nx, ny, d.radius / minDim, d.mass));
        }
        stateHolder.replacePieces(updated);
    }
}
