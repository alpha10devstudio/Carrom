package com.carrom.aimhelper.model;

public class TrajectorySegment {

    public enum Role {
        STRIKER_PRIMARY,
        STRIKER_DEFLECTION,
        TARGET_PIECE_PRIMARY,
        CHAIN_SECONDARY
    }

    private final float startX;
    private final float startY;
    private final float endX;
    private final float endY;
    private final Role role;
    private final int stepIndex;
    private final boolean endsAtStop;
    private final boolean endsAtImpact;
    private final boolean endsInPocket;

    public TrajectorySegment(
            float startX,
            float startY,
            float endX,
            float endY,
            Role role,
            int stepIndex,
            boolean endsAtStop,
            boolean endsAtImpact,
            boolean endsInPocket
    ) {
        this.startX = startX;
        this.startY = startY;
        this.endX = endX;
        this.endY = endY;
        this.role = role;
        this.stepIndex = stepIndex;
        this.endsAtStop = endsAtStop;
        this.endsAtImpact = endsAtImpact;
        this.endsInPocket = endsInPocket;
    }

    public float getStartX() {
        return startX;
    }

    public float getStartY() {
        return startY;
    }

    public float getEndX() {
        return endX;
    }

    public float getEndY() {
        return endY;
    }

    public Role getRole() {
        return role;
    }

    public int getStepIndex() {
        return stepIndex;
    }

    public boolean isEndsAtStop() {
        return endsAtStop;
    }

    public boolean isEndsAtImpact() {
        return endsAtImpact;
    }

    public boolean isEndsInPocket() {
        return endsInPocket;
    }
}
