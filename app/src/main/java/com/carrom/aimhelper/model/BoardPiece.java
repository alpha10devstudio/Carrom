package com.carrom.aimhelper.model;

public class BoardPiece {

    public enum Type {
        STRIKER,
        WHITE,
        BLACK,
        QUEEN
    }

    private final String id;
    private final Type type;
    private float normX;
    private float normY;
    private final float radiusNorm;
    private final float mass;

    public BoardPiece(String id, Type type, float normX, float normY, float radiusNorm, float mass) {
        this.id = id;
        this.type = type;
        this.normX = normX;
        this.normY = normY;
        this.radiusNorm = radiusNorm;
        this.mass = mass;
    }

    public BoardPiece copy() {
        return new BoardPiece(id, type, normX, normY, radiusNorm, mass);
    }

    public String getId() {
        return id;
    }

    public Type getType() {
        return type;
    }

    public float getNormX() {
        return normX;
    }

    public void setNormX(float normX) {
        this.normX = Math.max(0.04f, Math.min(0.96f, normX));
    }

    public float getNormY() {
        return normY;
    }

    public void setNormY(float normY) {
        this.normY = Math.max(0.04f, Math.min(0.96f, normY));
    }

    public float getRadiusNorm() {
        return radiusNorm;
    }

    public float getMass() {
        return mass;
    }
}
