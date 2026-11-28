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
        pieces.add(new BoardPiece("striker", BoardPiece.Type.STRIKER, 0.50f, 0.82f, 0.044f, 1.8f));
        pieces.add(new BoardPiece("queen", BoardPiece.Type.QUEEN, 0.50f, 0.50f, 0.032f, 1.0f));
        pieces.add(new BoardPiece("w1", BoardPiece.Type.WHITE, 0.44f, 0.43f, 0.032f, 1.0f));
        pieces.add(new BoardPiece("b1", BoardPiece.Type.BLACK, 0.57f, 0.44f, 0.032f, 1.0f));
        pieces.add(new BoardPiece("w2", BoardPiece.Type.WHITE, 0.36f, 0.54f, 0.032f, 1.0f));
        pieces.add(new BoardPiece("b2", BoardPiece.Type.BLACK, 0.64f, 0.56f, 0.032f, 1.0f));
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

    public synchronized BoardPiece getStrikerSnapshot() {
        for (BoardPiece piece : pieces) {
            if (piece.getType() == BoardPiece.Type.STRIKER) {
                return piece.copy();
            }
        }
        return new BoardPiece("striker", BoardPiece.Type.STRIKER, 0.50f, 0.82f, 0.044f, 1.8f);
    }

    public RectF computeBoardRectPx(int screenWidth, int screenHeight) {
        AimConfig cfg = getConfigSnapshot();
        return new RectF(
                cfg.getBoardLeftNorm() * screenWidth,
                cfg.getBoardTopNorm() * screenHeight,
                cfg.getBoardRightNorm() * screenWidth,
                cfg.getBoardBottomNorm() * screenHeight
        );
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
