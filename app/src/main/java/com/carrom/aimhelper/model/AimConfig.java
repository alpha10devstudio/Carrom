package com.carrom.aimhelper.model;

public class AimConfig {
    private boolean aimLineEnabled = true;
    private boolean autoPlayEnabled = false;
    private boolean calibrationMode = false;

    private float angleDegrees = -90f;
    private int powerPercent = 75;
    private int maxChainSteps = 3;

    private float boardLeftNorm = 0.08f;
    private float boardTopNorm = 0.24f;
    private float boardRightNorm = 0.92f;
    private float boardBottomNorm = 0.72f;

    private float frictionDeceleration = 1850f;
    private float wallRestitution = 0.84f;
    private float pieceRestitution = 0.92f;
    private float maxPullRadiusPx = 220f;
    private long autoPlayCooldownMs = 2400L;

    public AimConfig() {
    }

    public AimConfig(AimConfig other) {
        this.aimLineEnabled = other.aimLineEnabled;
        this.autoPlayEnabled = other.autoPlayEnabled;
        this.calibrationMode = other.calibrationMode;
        this.angleDegrees = other.angleDegrees;
        this.powerPercent = other.powerPercent;
        this.maxChainSteps = other.maxChainSteps;
        this.boardLeftNorm = other.boardLeftNorm;
        this.boardTopNorm = other.boardTopNorm;
        this.boardRightNorm = other.boardRightNorm;
        this.boardBottomNorm = other.boardBottomNorm;
        this.frictionDeceleration = other.frictionDeceleration;
        this.wallRestitution = other.wallRestitution;
        this.pieceRestitution = other.pieceRestitution;
        this.maxPullRadiusPx = other.maxPullRadiusPx;
        this.autoPlayCooldownMs = other.autoPlayCooldownMs;
    }

    public boolean isAimLineEnabled() {
        return aimLineEnabled;
    }

    public void setAimLineEnabled(boolean aimLineEnabled) {
        this.aimLineEnabled = aimLineEnabled;
    }

    public boolean isAutoPlayEnabled() {
        return autoPlayEnabled;
    }

    public void setAutoPlayEnabled(boolean autoPlayEnabled) {
        this.autoPlayEnabled = autoPlayEnabled;
    }

    public boolean isCalibrationMode() {
        return calibrationMode;
    }

    public void setCalibrationMode(boolean calibrationMode) {
        this.calibrationMode = calibrationMode;
    }

    public float getAngleDegrees() {
        return angleDegrees;
    }

    public void setAngleDegrees(float angleDegrees) {
        this.angleDegrees = angleDegrees;
    }

    public int getPowerPercent() {
        return powerPercent;
    }

    public void setPowerPercent(int powerPercent) {
        this.powerPercent = Math.max(5, Math.min(100, powerPercent));
    }

    public int getMaxChainSteps() {
        return maxChainSteps;
    }

    public void setMaxChainSteps(int maxChainSteps) {
        this.maxChainSteps = Math.max(1, Math.min(3, maxChainSteps));
    }

    public float getBoardLeftNorm() {
        return boardLeftNorm;
    }

    public void setBoardLeftNorm(float boardLeftNorm) {
        this.boardLeftNorm = boardLeftNorm;
    }

    public float getBoardTopNorm() {
        return boardTopNorm;
    }

    public void setBoardTopNorm(float boardTopNorm) {
        this.boardTopNorm = boardTopNorm;
    }

    public float getBoardRightNorm() {
        return boardRightNorm;
    }

    public void setBoardRightNorm(float boardRightNorm) {
        this.boardRightNorm = boardRightNorm;
    }

    public float getBoardBottomNorm() {
        return boardBottomNorm;
    }

    public void setBoardBottomNorm(float boardBottomNorm) {
        this.boardBottomNorm = boardBottomNorm;
    }

    public float getFrictionDeceleration() {
        return frictionDeceleration;
    }

    public float getWallRestitution() {
        return wallRestitution;
    }

    public float getPieceRestitution() {
        return pieceRestitution;
    }

    public float getMaxPullRadiusPx() {
        return maxPullRadiusPx;
    }

    public long getAutoPlayCooldownMs() {
        return autoPlayCooldownMs;
    }
}
