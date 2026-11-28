package com.carrom.aimhelper.model;

public class AimConfig {
    private boolean aimLineEnabled = true;
    private boolean autoPlayEnabled = false;
    private boolean calibrationMode = false;

    private float angleDegrees = -90f;
    private int powerPercent = 75;
    private int maxChainSteps = 3;

    // Exact normalized geometry matching Carrom Disc Pool square board
    private boolean useCustomBounds = false;
    private float boardLeftNorm = 0.0667f;
    private float boardRightNorm = 0.9375f;
    private float boardCenterYNorm = 0.4900f;

    // Custom bounds used only after manual corner dragging in Calibration mode
    private float customLeftNorm = 0.0667f;
    private float customTopNorm = 0.2938f;
    private float customRightNorm = 0.9375f;
    private float customBottomNorm = 0.6863f;

    private float frictionDeceleration = 1850f;
    private float wallRestitution = 0.84f;
    private float pieceRestitution = 0.92f;
    private float maxPullRadiusPx = 210f;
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
        this.useCustomBounds = other.useCustomBounds;
        this.boardLeftNorm = other.boardLeftNorm;
        this.boardRightNorm = other.boardRightNorm;
        this.boardCenterYNorm = other.boardCenterYNorm;
        this.customLeftNorm = other.customLeftNorm;
        this.customTopNorm = other.customTopNorm;
        this.customRightNorm = other.customRightNorm;
        this.customBottomNorm = other.customBottomNorm;
        this.frictionDeceleration = other.frictionDeceleration;
        this.wallRestitution = other.wallRestitution;
        this.pieceRestitution = other.pieceRestitution;
        this.maxPullRadiusPx = other.maxPullRadiusPx;
        this.autoPlayCooldownMs = other.autoPlayCooldownMs;
    }

    public void resetToCarromPoolPreset() {
        this.useCustomBounds = false;
        this.boardLeftNorm = 0.0667f;
        this.boardRightNorm = 0.9375f;
        this.boardCenterYNorm = 0.4900f;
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

    public boolean isUseCustomBounds() {
        return useCustomBounds;
    }

    public void setUseCustomBounds(boolean useCustomBounds) {
        this.useCustomBounds = useCustomBounds;
    }

    public float getBoardLeftNorm() {
        return boardLeftNorm;
    }

    public float getBoardRightNorm() {
        return boardRightNorm;
    }

    public float getBoardCenterYNorm() {
        return boardCenterYNorm;
    }

    public float getCustomLeftNorm() {
        return customLeftNorm;
    }

    public void setCustomLeftNorm(float customLeftNorm) {
        this.customLeftNorm = customLeftNorm;
    }

    public float getCustomTopNorm() {
        return customTopNorm;
    }

    public void setCustomTopNorm(float customTopNorm) {
        this.customTopNorm = customTopNorm;
    }

    public float getCustomRightNorm() {
        return customRightNorm;
    }

    public void setCustomRightNorm(float customRightNorm) {
        this.customRightNorm = customRightNorm;
    }

    public float getCustomBottomNorm() {
        return customBottomNorm;
    }

    public void setCustomBottomNorm(float customBottomNorm) {
        this.customBottomNorm = customBottomNorm;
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
