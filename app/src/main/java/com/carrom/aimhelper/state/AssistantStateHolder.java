package com.carrom.aimhelper.state;

import android.graphics.RectF;
import android.os.Handler;
import android.os.Looper;

import com.carrom.aimhelper.model.AimConfig;
import com.carrom.aimhelper.model.BoardPiece;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

public class AssistantStateHolder {

    public interface OnStateChangedListener {
        void onStateChanged();
    }

    public interface ConfigUpdater {
        void update(AimConfig config);
    }

    private static final AssistantStateHolder INSTANCE = new AssistantStateHolder();
    public static final float STRIKER_BASELINE_Y_NORM = 0.850f;

    private final AimConfig config = new AimConfig();
    private final List<BoardPiece> pieces = new ArrayList<>();
    private final CopyOnWriteArrayList<OnStateChangedListener> listeners = new CopyOnWriteArrayList<>();
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private volatile boolean overlayServiceRunning = false;

    private AssistantStateHolder() {
        resetDefaultPieces();
    }

    public static AssistantStateHolder getInstance() {
        return INSTANCE;
    }

    public synchronized void resetDefaultPieces() {
        pieces.clear();
        // Striker centered on Carrom Disc Pool bottom baseline
        pieces.add(new BoardPiece("striker", BoardPiece.Type.STRIKER, 0.50f, STRIKER_BASELINE_Y_NORM, 0.044f, 1.8f));
        // Authentic 19-piece Carrom center cluster (Queen + 6 inner + 12 outer)
        float pieceR = 0.031f;
        pieces.add(new BoardPiece("queen", BoardPiece.Type.QUEEN, 0.50f, 0.50f, pieceR, 1.0f));

        float r1 = pieceR * 2.06f;
        for (int i = 0; i < 6; i++) {
            double ang = Math.toRadians(i * 60.0 - 90.0);
            BoardPiece.Type type = (i % 2 == 0) ? BoardPiece.Type.WHITE : BoardPiece.Type.BLACK;
            pieces.add(new BoardPiece(
                    "inner_" + i,
                    type,
                    0.50f + (float) Math.cos(ang) * r1,
                    0.50f + (float) Math.sin(ang) * r1,
                    pieceR,
                    1.0f
            ));
        }

        float r2 = pieceR * 4.02f;
        for (int i = 0; i < 12; i++) {
            double ang = Math.toRadians(i * 30.0 - 90.0);
            float dist = (i % 2 == 0) ? r2 : r2 * 0.90f;
            BoardPiece.Type type = (i % 2 == 0) ? BoardPiece.Type.WHITE : BoardPiece.Type.BLACK;
            pieces.add(new BoardPiece(
                    "outer_" + i,
                    type,
                    0.50f + (float) Math.cos(ang) * dist,
                    0.50f + (float) Math.sin(ang) * dist,
                    pieceR,
                    1.0f
            ));
        }
        notifyListeners();
    }

    public synchronized AimConfig getConfigSnapshot() {
        return new AimConfig(config);
    }

    public synchronized void updateConfig(ConfigUpdater updater) {
        updater.update(config);
        notifyListeners();
    }

    public synchronized List<BoardPiece> getPiecesSnapshot() {
        List<BoardPiece> copy = new ArrayList<>(pieces.size());
        for (BoardPiece piece : pieces) {
            copy.add(piece.copy());
        }
        return copy;
    }

    public synchronized void replacePieces(List<BoardPiece> newPieces) {
        pieces.clear();
        for (BoardPiece piece : newPieces) {
            pieces.add(piece.copy());
        }
        notifyListeners();
    }

    public synchronized void updatePiecePosition(String id, float normX, float normY) {
        for (BoardPiece piece : pieces) {
            if (piece.getId().equals(id)) {
                piece.setNormX(normX);
                piece.setNormY(normY);
                break;
            }
        }
        notifyListeners();
    }

    public synchronized void updateStrikerBaselineX(float normX) {
        float clampedX = Math.max(0.18f, Math.min(0.82f, normX));
        for (BoardPiece piece : pieces) {
            if (piece.getType() == BoardPiece.Type.STRIKER) {
                piece.setNormX(clampedX);
                piece.setNormY(STRIKER_BASELINE_Y_NORM);
                break;
            }
        }
        notifyListeners();
    }

    public synchronized BoardPiece getStrikerSnapshot() {
        for (BoardPiece piece : pieces) {
            if (piece.getType() == BoardPiece.Type.STRIKER) {
                return piece.copy();
            }
        }
        return new BoardPiece("striker", BoardPiece.Type.STRIKER, 0.50f, STRIKER_BASELINE_Y_NORM, 0.044f, 1.8f);
    }

    public RectF computeBoardRectPx(int screenWidth, int screenHeight) {
        AimConfig cfg = getConfigSnapshot();
        if (cfg.isUseCustomBounds()) {
            return new RectF(
                    cfg.getCustomLeftNorm() * screenWidth,
                    cfg.getCustomTopNorm() * screenHeight,
                    cfg.getCustomRightNorm() * screenWidth,
                    cfg.getCustomBottomNorm() * screenHeight
            );
        }
        float left = cfg.getBoardLeftNorm() * screenWidth;
        float right = cfg.getBoardRightNorm() * screenWidth;
        float boardSize = Math.max(120f, right - left);
        float centerY = cfg.getBoardCenterYNorm() * screenHeight;
        float top = centerY - boardSize / 2f;
        float bottom = centerY + boardSize / 2f;
        return new RectF(left, top, right, bottom);
    }

    public boolean isOverlayServiceRunning() {
        return overlayServiceRunning;
    }

    public void setOverlayServiceRunning(boolean running) {
        this.overlayServiceRunning = running;
        notifyListeners();
    }

    public void addListener(OnStateChangedListener listener) {
        if (!listeners.contains(listener)) {
            listeners.add(listener);
        }
    }

    public void removeListener(OnStateChangedListener listener) {
        listeners.remove(listener);
    }

    public void notifyListeners() {
        mainHandler.post(() -> {
            for (OnStateChangedListener listener : listeners) {
                listener.onStateChanged();
            }
        });
    }
}
