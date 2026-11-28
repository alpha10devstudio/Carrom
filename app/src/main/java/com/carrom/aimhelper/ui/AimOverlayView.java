package com.carrom.aimhelper.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.DashPathEffect;
import android.graphics.Paint;
import android.graphics.Point;
import android.graphics.RectF;
import android.view.MotionEvent;
import android.view.View;

import com.carrom.aimhelper.model.AimConfig;
import com.carrom.aimhelper.model.BoardPiece;
import com.carrom.aimhelper.model.TrajectoryResult;
import com.carrom.aimhelper.model.TrajectorySegment;
import com.carrom.aimhelper.physics.TrajectoryPhysicsEngine;
import com.carrom.aimhelper.state.AssistantStateHolder;
import com.carrom.aimhelper.state.ScreenMetricsHelper;

import java.util.List;

public class AimOverlayView extends View {

    private final TrajectoryPhysicsEngine physicsEngine = new TrajectoryPhysicsEngine();
    private final AssistantStateHolder stateHolder = AssistantStateHolder.getInstance();

    private final Paint boardStrokePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint handleFillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint pocketRingPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint pocketHitPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint strikerPrimaryPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint strikerDeflectionPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint targetPrimaryPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint chainSecondaryPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint impactRingPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint stopDotPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint pullVectorPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint pieceMarkerPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint strikerOriginPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

    private boolean boardScopedWindow = true;
    private String draggingPieceId = null;
    private int draggingCorner = 0;

    public AimOverlayView(Context context) {
        super(context);
        initPaints();
    }

    public void setBoardScopedWindow(boolean boardScopedWindow) {
        this.boardScopedWindow = boardScopedWindow;
    }

    private void initPaints() {
        boardStrokePaint.setStyle(Paint.Style.STROKE);
        boardStrokePaint.setStrokeWidth(3f);
        boardStrokePaint.setColor(0x5522D3EE);

        handleFillPaint.setStyle(Paint.Style.FILL);
        handleFillPaint.setColor(0xFF3B82F6);

        pocketRingPaint.setStyle(Paint.Style.STROKE);
        pocketRingPaint.setStrokeWidth(2.5f);
        pocketRingPaint.setColor(0x559AA5B4);

        pocketHitPaint.setStyle(Paint.Style.STROKE);
        pocketHitPaint.setStrokeWidth(5f);
        pocketHitPaint.setColor(0xFF10B981);

        strikerPrimaryPaint.setStyle(Paint.Style.STROKE);
        strikerPrimaryPaint.setStrokeWidth(5.5f);
        strikerPrimaryPaint.setStrokeCap(Paint.Cap.ROUND);
        strikerPrimaryPaint.setColor(0xFF22D3EE);

        strikerDeflectionPaint.setStyle(Paint.Style.STROKE);
        strikerDeflectionPaint.setStrokeWidth(4.5f);
        strikerDeflectionPaint.setStrokeCap(Paint.Cap.ROUND);
        strikerDeflectionPaint.setColor(0xFFF59E0B);
        strikerDeflectionPaint.setPathEffect(new DashPathEffect(new float[]{16f, 10f}, 0f));

        targetPrimaryPaint.setStyle(Paint.Style.STROKE);
        targetPrimaryPaint.setStrokeWidth(5f);
        targetPrimaryPaint.setStrokeCap(Paint.Cap.ROUND);
        targetPrimaryPaint.setColor(0xFF10B981);

        chainSecondaryPaint.setStyle(Paint.Style.STROKE);
        chainSecondaryPaint.setStrokeWidth(4f);
        chainSecondaryPaint.setStrokeCap(Paint.Cap.ROUND);
        chainSecondaryPaint.setColor(0xFFEC4899);
        chainSecondaryPaint.setPathEffect(new DashPathEffect(new float[]{10f, 10f}, 0f));

        impactRingPaint.setStyle(Paint.Style.STROKE);
        impactRingPaint.setStrokeWidth(3f);
        impactRingPaint.setColor(0xFFFFFFFF);

        stopDotPaint.setStyle(Paint.Style.FILL);
        stopDotPaint.setColor(0xFFF43F5E);

        pullVectorPaint.setStyle(Paint.Style.STROKE);
        pullVectorPaint.setStrokeWidth(3.5f);
        pullVectorPaint.setColor(0xAA9AA5B4);
        pullVectorPaint.setPathEffect(new DashPathEffect(new float[]{8f, 8f}, 0f));

        pieceMarkerPaint.setStyle(Paint.Style.STROKE);
        pieceMarkerPaint.setStrokeWidth(3f);

        strikerOriginPaint.setStyle(Paint.Style.STROKE);
        strikerOriginPaint.setStrokeWidth(3.5f);
        strikerOriginPaint.setColor(0xFF22D3EE);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        AimConfig config = stateHolder.getConfigSnapshot();
        if (!config.isAimLineEnabled() && !config.isCalibrationMode()) {
            return;
        }

        RectF boardRect = boardScopedWindow
                ? new RectF(0f, 0f, getWidth(), getHeight())
                : stateHolder.computeBoardRectPx(getWidth(), getHeight());
        if (boardRect.width() <= 10f || boardRect.height() <= 10f) {
            return;
        }

        List<BoardPiece> pieces = stateHolder.getPiecesSnapshot();

        if (config.isCalibrationMode()) {
            boardStrokePaint.setColor(0xDD3B82F6);
            canvas.drawRect(boardRect, boardStrokePaint);
            canvas.drawCircle(boardRect.left, boardRect.top, 20f, handleFillPaint);
            canvas.drawCircle(boardRect.right, boardRect.bottom, 20f, handleFillPaint);

            float minDim = Math.min(boardRect.width(), boardRect.height());
            for (BoardPiece piece : pieces) {
                float px = boardRect.left + piece.getNormX() * boardRect.width();
                float py = boardRect.top + piece.getNormY() * boardRect.height();
                float r = piece.getRadiusNorm() * minDim;
                if (piece.getType() == BoardPiece.Type.STRIKER) {
                    pieceMarkerPaint.setColor(0xFF22D3EE);
                } else if (piece.getType() == BoardPiece.Type.QUEEN) {
                    pieceMarkerPaint.setColor(0xFFF43F5E);
                } else {
                    pieceMarkerPaint.setColor(0xFF10B981);
                }
                canvas.drawCircle(px, py, r, pieceMarkerPaint);
            }
        } else {
            boardStrokePaint.setColor(0x4422D3EE);
            canvas.drawRect(boardRect, boardStrokePaint);
        }

        if (!config.isAimLineEnabled()) {
            return;
        }

        BoardPiece striker = stateHolder.getStrikerSnapshot();
        float minDim = Math.min(boardRect.width(), boardRect.height());
        float sx = boardRect.left + striker.getNormX() * boardRect.width();
        float sy = boardRect.top + striker.getNormY() * boardRect.height();
        float sr = striker.getRadiusNorm() * minDim;
        canvas.drawCircle(sx, sy, sr, strikerOriginPaint);

        double rad = Math.toRadians(config.getAngleDegrees());
        float pullLength = 28f + (config.getPowerPercent() / 100f) * config.getMaxPullRadiusPx();
        float pullEndX = sx - (float) Math.cos(rad) * pullLength;
        float pullEndY = sy - (float) Math.sin(rad) * pullLength;
        canvas.drawLine(sx, sy, pullEndX, pullEndY, pullVectorPaint);
        canvas.drawCircle(pullEndX, pullEndY, 6f, stopDotPaint);

        TrajectoryResult trajectory = physicsEngine.calculateTrajectory(config, boardRect, pieces);

        // Draw corner pocket target indicators
        float pocketR = minDim * 0.056f;
        float inset = pocketR * 1.08f;
        float[][] pockets = new float[][]{
                {boardRect.left + inset, boardRect.top + inset},
                {boardRect.right - inset, boardRect.top + inset},
                {boardRect.left + inset, boardRect.bottom - inset},
                {boardRect.right - inset, boardRect.bottom - inset}
        };
        for (int i = 0; i < 4; i++) {
            canvas.drawCircle(
                    pockets[i][0],
                    pockets[i][1],
                    pocketR,
                    trajectory.isPocketHit(i) ? pocketHitPaint : pocketRingPaint
            );
        }

        for (TrajectorySegment segment : trajectory.getSegments()) {
            Paint paint = resolvePaint(segment.getRole());
            canvas.drawLine(
                    segment.getStartX(),
                    segment.getStartY(),
                    segment.getEndX(),
                    segment.getEndY(),
                    paint
            );
            if (segment.isEndsAtImpact()) {
                canvas.drawCircle(segment.getEndX(), segment.getEndY(), 9f, impactRingPaint);
            }
            if (segment.isEndsAtStop()) {
                canvas.drawCircle(segment.getEndX(), segment.getEndY(), 6.5f, stopDotPaint);
                canvas.drawCircle(segment.getEndX(), segment.getEndY(), 12f, paint);
            }
        }
    }

    private Paint resolvePaint(TrajectorySegment.Role role) {
        switch (role) {
            case STRIKER_PRIMARY:
                return strikerPrimaryPaint;
            case STRIKER_DEFLECTION:
                return strikerDeflectionPaint;
            case TARGET_PIECE_PRIMARY:
                return targetPrimaryPaint;
            case CHAIN_SECONDARY:
            default:
                return chainSecondaryPaint;
        }
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        AimConfig config = stateHolder.getConfigSnapshot();
        if (!config.isCalibrationMode() || boardScopedWindow) {
            return false;
        }

        Point screen = ScreenMetricsHelper.getRealScreenSize(getContext());
        int sw = Math.max(1, getWidth() > 0 ? getWidth() : screen.x);
        int sh = Math.max(1, getHeight() > 0 ? getHeight() : screen.y);
        RectF boardRect = stateHolder.computeBoardRectPx(sw, sh);
        float x = event.getX();
        float y = event.getY();

        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                if (Math.hypot(x - boardRect.left, y - boardRect.top) < 60f) {
                    draggingCorner = 1;
                    return true;
                }
                if (Math.hypot(x - boardRect.right, y - boardRect.bottom) < 60f) {
                    draggingCorner = 2;
                    return true;
                }
                for (BoardPiece piece : stateHolder.getPiecesSnapshot()) {
                    float px = boardRect.left + piece.getNormX() * boardRect.width();
                    float py = boardRect.top + piece.getNormY() * boardRect.height();
                    if (Math.hypot(x - px, y - py) < 52f) {
                        draggingPieceId = piece.getId();
                        return true;
                    }
                }
                return false;

            case MotionEvent.ACTION_MOVE:
                if (draggingCorner == 1) {
                    float leftNorm = Math.max(0.02f, Math.min(boardRect.right / sw - 0.25f, x / sw));
                    float topNorm = Math.max(0.05f, Math.min(boardRect.bottom / sh - 0.20f, y / sh));
                    stateHolder.updateConfig(cfg -> {
                        if (!cfg.isUseCustomBounds()) {
                            cfg.setCustomLeftNorm(boardRect.left / sw);
                            cfg.setCustomTopNorm(boardRect.top / sh);
                            cfg.setCustomRightNorm(boardRect.right / sw);
                            cfg.setCustomBottomNorm(boardRect.bottom / sh);
                            cfg.setUseCustomBounds(true);
                        }
                        cfg.setCustomLeftNorm(leftNorm);
                        cfg.setCustomTopNorm(topNorm);
                    });
                    return true;
                }
                if (draggingCorner == 2) {
                    float rightNorm = Math.min(0.98f, Math.max(boardRect.left / sw + 0.25f, x / sw));
                    float bottomNorm = Math.min(0.95f, Math.max(boardRect.top / sh + 0.20f, y / sh));
                    stateHolder.updateConfig(cfg -> {
                        if (!cfg.isUseCustomBounds()) {
                            cfg.setCustomLeftNorm(boardRect.left / sw);
                            cfg.setCustomTopNorm(boardRect.top / sh);
                            cfg.setCustomRightNorm(boardRect.right / sw);
                            cfg.setCustomBottomNorm(boardRect.bottom / sh);
                            cfg.setUseCustomBounds(true);
                        }
                        cfg.setCustomRightNorm(rightNorm);
                        cfg.setCustomBottomNorm(bottomNorm);
                    });
                    return true;
                }
                if (draggingPieceId != null && boardRect.width() > 1f && boardRect.height() > 1f) {
                    float nx = (x - boardRect.left) / boardRect.width();
                    float ny = (y - boardRect.top) / boardRect.height();
                    stateHolder.updatePiecePosition(draggingPieceId, nx, ny);
                    return true;
                }
                return false;

            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                draggingCorner = 0;
                draggingPieceId = null;
                return true;
        }
        return super.onTouchEvent(event);
    }
}
