export type PieceType = 'STRIKER' | 'WHITE' | 'BLACK' | 'QUEEN';

export interface SimPiece {
  id: string;
  type: PieceType;
  normX: number;
  normY: number;
  vx: number;
  vy: number;
  radiusNorm: number;
  mass: number;
  pocketed: boolean;
}

export type SegmentRole =
  | 'STRIKER_PRIMARY'
  | 'STRIKER_DEFLECTION'
  | 'TARGET_PIECE_PRIMARY'
  | 'CHAIN_SECONDARY';

export interface TrajectorySegment {
  startX: number;
  startY: number;
  endX: number;
  endY: number;
  role: SegmentRole;
  stepIndex: number;
  endsAtStop: boolean;
  endsAtImpact: boolean;
}

export interface AimSimulationConfig {
  angleDegrees: number;
  powerPercent: number;
  maxChainSteps: number;
  frictionDeceleration: number;
  wallRestitution: number;
  pieceRestitution: number;
}

const MIN_SPEED_THRESHOLD = 45;
const MAX_LAUNCH_SPEED = 2400;

interface SimBody {
  id: string;
  x: number;
  y: number;
  radius: number;
  mass: number;
}

export function createDefaultPieces(): SimPiece[] {
  return [
    { id: 'striker', type: 'STRIKER', normX: 0.5, normY: 0.82, vx: 0, vy: 0, radiusNorm: 0.044, mass: 1.8, pocketed: false },
    { id: 'queen', type: 'QUEEN', normX: 0.5, normY: 0.5, vx: 0, vy: 0, radiusNorm: 0.032, mass: 1.0, pocketed: false },
    { id: 'w1', type: 'WHITE', normX: 0.44, normY: 0.43, vx: 0, vy: 0, radiusNorm: 0.032, mass: 1.0, pocketed: false },
    { id: 'b1', type: 'BLACK', normX: 0.57, normY: 0.44, vx: 0, vy: 0, radiusNorm: 0.032, mass: 1.0, pocketed: false },
    { id: 'w2', type: 'WHITE', normX: 0.36, normY: 0.54, vx: 0, vy: 0, radiusNorm: 0.032, mass: 1.0, pocketed: false },
    { id: 'b2', type: 'BLACK', normX: 0.64, normY: 0.56, vx: 0, vy: 0, radiusNorm: 0.032, mass: 1.0, pocketed: false },
  ];
}

export function calculateTrajectory(
  config: AimSimulationConfig,
  boardBounds: { left: number; top: number; width: number; height: number },
  pieces: SimPiece[]
): TrajectorySegment[] {
  const segments: TrajectorySegment[] = [];
  if (boardBounds.width <= 20 || boardBounds.height <= 20) {
    return segments;
  }

  const minBoardDim = Math.min(boardBounds.width, boardBounds.height);
  let strikerBody: SimBody | null = null;
  const otherBodies: SimBody[] = [];

  for (const piece of pieces) {
    if (piece.pocketed) continue;
    const body: SimBody = {
      id: piece.id,
      x: boardBounds.left + piece.normX * boardBounds.width,
      y: boardBounds.top + piece.normY * boardBounds.height,
      radius: piece.radiusNorm * minBoardDim,
      mass: piece.mass,
    };
    if (piece.type === 'STRIKER') {
      strikerBody = body;
    } else {
      otherBodies.push(body);
    }
  }

  if (!strikerBody) return segments;

  const rad = (config.angleDegrees * Math.PI) / 180;
  const dirX = Math.cos(rad);
  const dirY = Math.sin(rad);
  const initialSpeed = (config.powerPercent / 100) * MAX_LAUNCH_SPEED;

  simulateBodyPath(
    strikerBody,
    dirX,
    dirY,
    initialSpeed,
    0,
    config.maxChainSteps,
    true,
    config,
    boardBounds,
    otherBodies,
    segments
  );

  return segments;
}

function resolveRole(isStriker: boolean, stepIndex: number): SegmentRole {
  if (isStriker) {
    return stepIndex === 0 ? 'STRIKER_PRIMARY' : 'STRIKER_DEFLECTION';
  }
  return stepIndex <= 1 ? 'TARGET_PIECE_PRIMARY' : 'CHAIN_SECONDARY';
}

function simulateBodyPath(
  activeBody: SimBody,
  dirXInput: number,
  dirYInput: number,
  speed: number,
  currentStep: number,
  maxSteps: number,
  isStriker: boolean,
  config: AimSimulationConfig,
  boardBounds: { left: number; top: number; width: number; height: number },
  obstacles: SimBody[],
  segments: TrajectorySegment[]
): void {
  if (currentStep >= maxSteps || speed < MIN_SPEED_THRESHOLD) return;

  const len = Math.hypot(dirXInput, dirYInput);
  if (len < 1e-5) return;
  const dirX = dirXInput / len;
  const dirY = dirYInput / len;

  const decel = config.frictionDeceleration;
  const maxTravelDist = (speed * speed) / (2 * decel);
  if (maxTravelDist <= 2) return;

  let wallT = Number.MAX_VALUE;
  let hitWallAxis = 0;

  const leftLimit = boardBounds.left + activeBody.radius;
  const rightLimit = boardBounds.left + boardBounds.width - activeBody.radius;
  const topLimit = boardBounds.top + activeBody.radius;
  const bottomLimit = boardBounds.top + boardBounds.height - activeBody.radius;

  if (dirX < -1e-5) {
    const t = (leftLimit - activeBody.x) / dirX;
    if (t >= 0 && t < wallT) {
      wallT = t;
      hitWallAxis = 1;
    }
  } else if (dirX > 1e-5) {
    const t = (rightLimit - activeBody.x) / dirX;
    if (t >= 0 && t < wallT) {
      wallT = t;
      hitWallAxis = 1;
    }
  }

  if (dirY < -1e-5) {
    const t = (topLimit - activeBody.y) / dirY;
    if (t >= 0 && t < wallT) {
      wallT = t;
      hitWallAxis = 2;
    }
  } else if (dirY > 1e-5) {
    const t = (bottomLimit - activeBody.y) / dirY;
    if (t >= 0 && t < wallT) {
      wallT = t;
      hitWallAxis = 2;
    }
  }

  let pieceT = Number.MAX_VALUE;
  let hitPiece: SimBody | null = null;

  for (const candidate of obstacles) {
    if (candidate.id === activeBody.id) continue;
    const sumRadius = activeBody.radius + candidate.radius;
    const mx = activeBody.x - candidate.x;
    const my = activeBody.y - candidate.y;
    const b = mx * dirX + my * dirY;
    const c = mx * mx + my * my - sumRadius * sumRadius;

    if (c > 0 && b > 0) continue;
    const disc = b * b - c;
    if (disc < 0) continue;

    let t = -b - Math.sqrt(disc);
    if (t < 0) t = 0.01;
    if (t < pieceT) {
      pieceT = t;
      hitPiece = candidate;
    }
  }

  const earliestT = Math.min(wallT, pieceT);
  const role = resolveRole(isStriker, currentStep);

  if (earliestT > maxTravelDist) {
    segments.push({
      startX: activeBody.x,
      startY: activeBody.y,
      endX: activeBody.x + dirX * maxTravelDist,
      endY: activeBody.y + dirY * maxTravelDist,
      role,
      stepIndex: currentStep,
      endsAtStop: true,
      endsAtImpact: false,
    });
    return;
  }

  const impactX = activeBody.x + dirX * earliestT;
  const impactY = activeBody.y + dirY * earliestT;
  const speedAtImpact = Math.sqrt(Math.max(0, speed * speed - 2 * decel * earliestT));

  segments.push({
    startX: activeBody.x,
    startY: activeBody.y,
    endX: impactX,
    endY: impactY,
    role,
    stepIndex: currentStep,
    endsAtStop: false,
    endsAtImpact: true,
  });

  if (hitPiece && pieceT <= wallT) {
    let nx = hitPiece.x - impactX;
    let ny = hitPiece.y - impactY;
    const nLen = Math.hypot(nx, ny);
    if (nLen < 1e-5) return;
    nx /= nLen;
    ny /= nLen;

    const vx = dirX * speedAtImpact;
    const vy = dirY * speedAtImpact;
    const vn = vx * nx + vy * ny;

    if (vn > 0) {
      const invMass1 = 1 / activeBody.mass;
      const invMass2 = 1 / hitPiece.mass;
      const impulse = ((1 + config.pieceRestitution) * vn) / (invMass1 + invMass2);

      const targetVx = impulse * invMass2 * nx;
      const targetVy = impulse * invMass2 * ny;
      const targetSpeed = Math.hypot(targetVx, targetVy);

      if (targetSpeed >= MIN_SPEED_THRESHOLD && currentStep + 1 < maxSteps) {
        const nextObstacles = obstacles.filter((o) => o.id !== hitPiece!.id);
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
          segments
        );
      }

      const nextVx = vx - impulse * invMass1 * nx;
      const nextVy = vy - impulse * invMass1 * ny;
      const nextSpeed = Math.hypot(nextVx, nextVy);

      if (nextSpeed >= MIN_SPEED_THRESHOLD && currentStep + 1 < maxSteps) {
        const deflectedBody: SimBody = {
          id: activeBody.id,
          x: impactX - nx * 0.5,
          y: impactY - ny * 0.5,
          radius: activeBody.radius,
          mass: activeBody.mass,
        };
        const deflectedObstacles = obstacles.filter((o) => o.id !== hitPiece!.id);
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
          segments
        );
      }
    }
  } else if (hitWallAxis !== 0) {
    const nextDirX = hitWallAxis === 1 ? -dirX : dirX;
    const nextDirY = hitWallAxis === 2 ? -dirY : dirY;
    const bouncedSpeed = speedAtImpact * config.wallRestitution;

    const bouncedBody: SimBody = {
      id: activeBody.id,
      x: impactX + nextDirX * 0.5,
      y: impactY + nextDirY * 0.5,
      radius: activeBody.radius,
      mass: activeBody.mass,
    };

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
      segments
    );
  }
}
