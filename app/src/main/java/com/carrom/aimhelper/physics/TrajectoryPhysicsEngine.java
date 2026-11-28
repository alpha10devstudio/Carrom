package com.carrom.aimhelper.physics;

import android.graphics.RectF;

import com.carrom.aimhelper.model.AimConfig;
import com.carrom.aimhelper.model.BoardPiece;
import com.carrom.aimhelper.model.TrajectoryResult;
import com.carrom.aimhelper.model.TrajectorySegment;

import java.util.ArrayList;
import java.util.List;

public class TrajectoryPhysicsEngine {

    private static final float MIN_SPEED_THRESHOLD = 45f;
    private static final float MAX_LAUNCH_SPEED = 2400f;

    private static class SimBody {
        String id;
        float x;
        float y;
        float radius;
        float mass;
    }

    public TrajectoryResult calculateTrajectory(
            AimConfig config,
            RectF boardBounds,
            List<BoardPiece> boardPieces
    ) {
        TrajectoryResult result = new TrajectoryResult();
        if (boardBounds.width() <= 20f || boardBounds.height() <= 20f) {
            return result;
        }

        float minBoardDim = Math.min(boardBounds.width(), boardBounds.height());
        SimBody strikerBody = null;
        List<SimBody> otherBodies = new ArrayList<>();

        for (BoardPiece piece : boardPieces) {
            SimBody body = new SimBody();
            body.id = piece.getId();
            body.x = boardBounds.left + piece.getNormX() * boardBounds.width();
            body.y = boardBounds.top + piece.getNormY() * boardBounds.height();
            body.radius = piece.getRadiusNorm() * minBoardDim;
            body.mass = piece.getMass();
            if (piece.getType() == BoardPiece.Type.STRIKER) {
                strikerBody = body;
            } else {
                otherBodies.add(body);
            }
        }

        if (strikerBody == null) {
            return result;
        }

        double rad = Math.toRadians(config.getAngleDegrees());
        float dirX = (float) Math.cos(rad);
        float dirY = (float) Math.sin(rad);

        float initialSpeed = (config.getPowerPercent() / 100f) * MAX_LAUNCH_SPEED;
        simulateBodyPath(
                strikerBody,
                dirX,
                dirY,
                initialSpeed,
                0,
                config.getMaxChainSteps(),
                true,
                config,
                boardBounds,
                otherBodies,
                result
        );

        return result;
    }

    private void simulateBodyPath(
            SimBody activeBody,
            float dirX,
            float dirY,
            float speed,
            int currentStep,
            int maxSteps,
            boolean isStriker,
            AimConfig config,
            RectF boardBounds,
            List<SimBody> obstacles,
            TrajectoryResult result
    ) {
        if (currentStep >= maxSteps || speed < MIN_SPEED_THRESHOLD) {
            return;
        }

        float len = (float) Math.hypot(dirX, dirY);
        if (len < 1e-5f) {
            return;
        }
        dirX /= len;
        dirY /= len;

        float decel = config.getFrictionDeceleration();
        float maxTravelDist = (speed * speed) / (2f * decel);
        if (maxTravelDist <= 2f) {
            return;
        }

        // 1. Check 4 corner pockets first
        float minDim = Math.min(boardBounds.width(), boardBounds.height());
        float pocketRadius = minDim * 0.056f;
        float inset = pocketRadius * 1.08f;
        float[][] pockets = new float[][]{
                {boardBounds.left + inset, boardBounds.top + inset},
                {boardBounds.right - inset, boardBounds.top + inset},
                {boardBounds.left + inset, boardBounds.bottom - inset},
                {boardBounds.right - inset, boardBounds.bottom - inset}
        };

        float pocketT = Float.MAX_VALUE;
        int hitPocketIdx = -1;
        for (int p = 0; p < 4; p++) {
            float mx = activeBody.x - pockets[p][0];
            float my = activeBody.y - pockets[p][1];
            float b = mx * dirX + my * dirY;
            float c = (mx * mx + my * my) - (pocketRadius * pocketRadius);
            if (c > 0f && b > 0f) continue;
            float disc = b * b - c;
            if (disc < 0f) continue;
            float t = Math.max(0.01f, -b - (float) Math.sqrt(disc));
            if (t < pocketT) {
                pocketT = t;
                hitPocketIdx = p;
            }
        }

        // 2. Check wall boundaries
        float wallT = Float.MAX_VALUE;
        int hitWallAxis = 0;

        float leftLimit = boardBounds.left + activeBody.radius;
        float rightLimit = boardBounds.right - activeBody.radius;
        float topLimit = boardBounds.top + activeBody.radius;
        float bottomLimit = boardBounds.bottom - activeBody.radius;

        if (dirX < -1e-5f) {
            float t = (leftLimit - activeBody.x) / dirX;
            if (t >= 0f && t < wallT) {
                wallT = t;
                hitWallAxis = 1;
            }
        } else if (dirX > 1e-5f) {
            float t = (rightLimit - activeBody.x) / dirX;
            if (t >= 0f && t < wallT) {
                wallT = t;
                hitWallAxis = 1;
            }
        }

        if (dirY < -1e-5f) {
            float t = (topLimit - activeBody.y) / dirY;
            if (t >= 0f && t < wallT) {
                wallT = t;
                hitWallAxis = 2;
            }
        } else if (dirY > 1e-5f) {
            float t = (bottomLimit - activeBody.y) / dirY;
            if (t >= 0f && t < wallT) {
                wallT = t;
                hitWallAxis = 2;
            }
        }

        // 3. Check obstacle piece collisions
        float pieceT = Float.MAX_VALUE;
        SimBody hitPiece = null;

        for (SimBody candidate : obstacles) {
            if (candidate.id.equals(activeBody.id)) {
                continue;
            }
            float sumRadius = activeBody.radius + candidate.radius;
            float mx = activeBody.x - candidate.x;
            float my = activeBody.y - candidate.y;
            float b = mx * dirX + my * dirY;
            float c = (mx * mx + my * my) - (sumRadius * sumRadius);

            if (c > 0f && b > 0f) {
                continue;
            }
            float disc = b * b - c;
            if (disc < 0f) {
                continue;
            }
            float t = -b - (float) Math.sqrt(disc);
            if (t < 0f) {
                t = 0.01f;
            }
            if (t < pieceT) {
                pieceT = t;
                hitPiece = candidate;
            }
        }

        float earliestT = Math.min(pocketT, Math.min(wallT, pieceT));
        TrajectorySegment.Role role = resolveRole(isStriker, currentStep);

        if (earliestT > maxTravelDist) {
            float stopX = activeBody.x + dirX * maxTravelDist;
            float stopY = activeBody.y + dirY * maxTravelDist;
            result.addSegment(new TrajectorySegment(
                    activeBody.x,
                    activeBody.y,
                    stopX,
                    stopY,
                    role,
                    currentStep,
                    true,
                    false,
                    false
            ));
            return;
        }

        if (hitPocketIdx != -1 && pocketT <= wallT && pocketT <= pieceT) {
            result.markPocketHit(hitPocketIdx);
            result.addSegment(new TrajectorySegment(
                    activeBody.x,
                    activeBody.y,
                    pockets[hitPocketIdx][0],
                    pockets[hitPocketIdx][1],
                    role,
                    currentStep,
                    false,
                    false,
                    true
            ));
            return;
        }

        float impactX = activeBody.x + dirX * earliestT;
        float impactY = activeBody.y + dirY * earliestT;
        float speedAtImpact = (float) Math.sqrt(Math.max(0f, speed * speed - 2f * decel * earliestT));

        result.addSegment(new TrajectorySegment(
                activeBody.x,
                activeBody.y,
                impactX,
                impactY,
                role,
                currentStep,
                false,
                true,
                false
        ));

        if (hitPiece != null && pieceT <= wallT) {
            float nx = hitPiece.x - impactX;
            float ny = hitPiece.y - impactY;
            float nLen = (float) Math.hypot(nx, ny);
            if (nLen < 1e-5f) {
                return;
            }
            nx /= nLen;
            ny /= nLen;

            float vx = dirX * speedAtImpact;
            float vy = dirY * speedAtImpact;
            float vn = vx * nx + vy * ny;

            if (vn > 0f) {
                float restitution = config.getPieceRestitution();
                float invMass1 = 1f / activeBody.mass;
                float invMass2 = 1f / hitPiece.mass;
                float impulse = ((1f + restitution) * vn) / (invMass1 + invMass2);

                float targetVx = (impulse * invMass2) * nx;
                float targetVy = (impulse * invMass2) * ny;
                float targetSpeed = (float) Math.hypot(targetVx, targetVy);

                if (targetSpeed >= MIN_SPEED_THRESHOLD && currentStep + 1 < maxSteps) {
                    List<SimBody> nextObstacles = new ArrayList<>(obstacles);
                    nextObstacles.remove(hitPiece);
                    simulateBodyPath(
                            hitPiece,
                            targetVx / targetSpeed,
                            targetVy / targetSpeed,
                            targetSpeed,
                            currentStep + 1,
                            maxSteps,
                            false,
                            config,
                            boardBounds,
                            nextObstacles,
                            result
                    );
                }

                float nextVx = vx - (impulse * invMass1) * nx;
                float nextVy = vy - (impulse * invMass1) * ny;
                float nextSpeed = (float) Math.hypot(nextVx, nextVy);

                if (nextSpeed >= MIN_SPEED_THRESHOLD && currentStep + 1 < maxSteps) {
                    SimBody deflectedBody = new SimBody();
                    deflectedBody.id = activeBody.id;
                    deflectedBody.x = impactX - nx * 0.5f;
                    deflectedBody.y = impactY - ny * 0.5f;
                    deflectedBody.radius = activeBody.radius;
                    deflectedBody.mass = activeBody.mass;

                    List<SimBody> deflectedObstacles = new ArrayList<>(obstacles);
                    deflectedObstacles.remove(hitPiece);

                    simulateBodyPath(
                            deflectedBody,
                            nextVx / nextSpeed,
                            nextVy / nextSpeed,
                            nextSpeed,
                            currentStep + 1,
                            maxSteps,
                            isStriker,
                            config,
                            boardBounds,
                            deflectedObstacles,
                            result
                    );
                }
            }
        } else if (hitWallAxis != 0) {
            float nextDirX = (hitWallAxis == 1) ? -dirX : dirX;
            float nextDirY = (hitWallAxis == 2) ? -dirY : dirY;
            float bouncedSpeed = speedAtImpact * config.getWallRestitution();

            SimBody bouncedBody = new SimBody();
            bouncedBody.id = activeBody.id;
            bouncedBody.x = impactX + nextDirX * 0.5f;
            bouncedBody.y = impactY + nextDirY * 0.5f;
            bouncedBody.radius = activeBody.radius;
            bouncedBody.mass = activeBody.mass;

            simulateBodyPath(
                    bouncedBody,
                    nextDirX,
                    nextDirY,
                    bouncedSpeed,
                    currentStep + 1,
                    maxSteps,
                    isStriker,
                    config,
                    boardBounds,
                    obstacles,
                    result
            );
        }
    }

    private TrajectorySegment.Role resolveRole(boolean isStriker, int stepIndex) {
        if (isStriker) {
            return stepIndex == 0
                    ? TrajectorySegment.Role.STRIKER_PRIMARY
                    : TrajectorySegment.Role.STRIKER_DEFLECTION;
        }
        return stepIndex <= 1
                ? TrajectorySegment.Role.TARGET_PIECE_PRIMARY
                : TrajectorySegment.Role.CHAIN_SECONDARY;
    }
}
