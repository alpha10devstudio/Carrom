import React, { useCallback, useEffect, useMemo, useRef, useState } from 'react';
import {
  Crosshair,
  FolderGit2,
  Minimize2,
  Move,
  Play,
  RotateCcw,
  SlidersHorizontal,
} from 'lucide-react';
import {
  AimSimulationConfig,
  calculateTrajectory,
  createDefaultPieces,
  SimPiece,
  STRIKER_BASELINE_Y_NORM,
  TrajectorySegment,
} from './physics/carromEngine';

type ActiveView = 'simulator' | 'files';

interface AndroidProjectFile {
  path: string;
  category: string;
  summary: string;
}

const ANDROID_PROJECT_FILES: AndroidProjectFile[] = [
  {
    path: '.github/workflows/android.yml',
    category: 'CI / GitHub Actions',
    summary: 'Builds debug APK automatically on push with JDK 17, pre-licensed Android SDK 34, and Gradle 8.7.',
  },
  {
    path: 'settings.gradle',
    category: 'Gradle',
    summary: 'Configures Google and Maven Central plugin/dependency repositories and includes :app.',
  },
  {
    path: 'build.gradle',
    category: 'Gradle',
    summary: 'Root Android Gradle Plugin 8.5.2 configuration.',
  },
  {
    path: 'gradle.properties',
    category: 'Gradle',
    summary: 'JVM memory allocation and AndroidX build flags.',
  },
  {
    path: 'app/build.gradle',
    category: 'Gradle',
    summary: 'Application module (minSdk 26, targetSdk 34, Java 17, Material 3).',
  },
  {
    path: 'app/src/main/AndroidManifest.xml',
    category: 'Manifest',
    summary: 'Declares overlay, foreground specialUse service, accessibility service, and drawable launcher icon.',
  },
  {
    path: 'app/src/main/res/xml/accessibility_service_config.xml',
    category: 'Accessibility XML',
    summary: 'Enables canPerformGestures=true for AccessibilityService.dispatchGesture.',
  },
  {
    path: 'app/src/main/java/com/carrom/aimhelper/MainActivity.java',
    category: 'Activity',
    summary: 'Permission setup screen for Overlay, Accessibility, Floating Bubble toggle, and Test Board launcher.',
  },
  {
    path: 'app/src/main/java/com/carrom/aimhelper/TestBoardActivity.java',
    category: 'Activity',
    summary: 'Standalone interactive virtual Carrom board host for offline trajectory and gesture testing.',
  },
  {
    path: 'app/src/main/java/com/carrom/aimhelper/service/FloatingOverlayService.java',
    category: 'Service',
    summary: 'Board-scoped non-touchable overlay (alpha 0.72 for Android 12+ touch pass-through), floating bubble, and Material 3 controls.',
  },
  {
    path: 'app/src/main/java/com/carrom/aimhelper/service/CarromAccessibilityService.java',
    category: 'Service',
    summary: 'Dispatches calibrated drag gestures using real screen metrics with instant stop on Auto Play OFF.',
  },
  {
    path: 'app/src/main/java/com/carrom/aimhelper/physics/TrajectoryPhysicsEngine.java',
    category: 'Physics Engine',
    summary: 'Analytical 2D friction stopping distance, cushion bounce, corner pocket detection, and multi-step deflection solver.',
  },
  {
    path: 'app/src/main/java/com/carrom/aimhelper/ui/AimOverlayView.java',
    category: 'Overlay View',
    summary: 'Draws multi-color trajectory lines, pocket highlights, impact rings, stopping points, and board calibration handles.',
  },
  {
    path: 'app/src/main/java/com/carrom/aimhelper/ui/VirtualCarromBoardView.java',
    category: 'Board View',
    summary: 'Playable 2D Carrom test board with pockets, elastic collisions, and real-time state sync.',
  },
  {
    path: 'app/src/main/java/com/carrom/aimhelper/state/AssistantStateHolder.java',
    category: 'State',
    summary: 'Carrom Disc Pool 1:1 square board geometry, 19-piece cluster, and shared configuration state.',
  },
  {
    path: 'app/src/main/java/com/carrom/aimhelper/state/ScreenMetricsHelper.java',
    category: 'Utility',
    summary: 'Computes exact physical screen dimensions across Android 8 through Android 15.',
  },
  {
    path: 'app/src/main/res/drawable/*.xml',
    category: 'Vector Drawables',
    summary: '10 vector icons and dark rounded surfaces stored strictly in res/drawable (no mipmap folders).',
  },
  {
    path: 'app/src/main/res/layout/*.xml',
    category: 'Layouts',
    summary: 'Dark Material 3 layouts for MainActivity, TestBoardActivity, Floating Bubble, and Control Window.',
  },
];

const CANVAS_SIZE = 560;
const BOARD_FRAME = 32;
const BOARD_SIZE = CANVAS_SIZE - BOARD_FRAME * 2;

export default function App() {
  const [activeView, setActiveView] = useState<ActiveView>('simulator');
  const [pieces, setPieces] = useState<SimPiece[]>(() => createDefaultPieces());
  const [aimLineEnabled, setAimLineEnabled] = useState(true);
  const [autoPlayEnabled, setAutoPlayEnabled] = useState(false);
  const [calibrationMode, setCalibrationMode] = useState(false);
  const [angleDegrees, setAngleDegrees] = useState(-90);
  const [powerPercent, setPowerPercent] = useState(75);
  const [maxChainSteps, setMaxChainSteps] = useState(3);
  const [isPanelExpanded, setIsPanelExpanded] = useState(true);
  const [panelPos, setPanelPos] = useState({ x: 16, y: 16 });
  const [isShooting, setIsShooting] = useState(false);
  const [pocketedCount, setPocketedCount] = useState(0);

  const canvasRef = useRef<HTMLCanvasElement | null>(null);
  const arenaRef = useRef<HTMLDivElement | null>(null);
  const piecesRef = useRef<SimPiece[]>(pieces);
  const isShootingRef = useRef(false);
  const autoPlayTimerRef = useRef<number | null>(null);
  const animFrameRef = useRef<number | null>(null);
  const draggingPieceIdRef = useRef<string | null>(null);
  const manualPullRef = useRef<{ active: boolean; x: number; y: number }>({
    active: false,
    x: 0,
    y: 0,
  });

  useEffect(() => {
    piecesRef.current = pieces;
  }, [pieces]);

  const strikerNormX = useMemo(() => {
    const s = pieces.find((p) => p.type === 'STRIKER');
    return s ? s.normX : 0.5;
  }, [pieces]);

  const handleStrikerXChange = (nextNormX: number) => {
    if (isShootingRef.current) return;
    const clamped = Math.max(0.18, Math.min(0.82, nextNormX));
    setPieces((prev) =>
      prev.map((p) =>
        p.type === 'STRIKER' ? { ...p, normX: clamped, normY: STRIKER_BASELINE_Y_NORM } : p
      )
    );
  };

  const simConfig: AimSimulationConfig = useMemo(
    () => ({
      angleDegrees,
      powerPercent,
      maxChainSteps,
      frictionDeceleration: 1850,
      wallRestitution: 0.84,
      pieceRestitution: 0.92,
    }),
    [angleDegrees, powerPercent, maxChainSteps]
  );

  const boardBounds = useMemo(
    () => ({
      left: BOARD_FRAME,
      top: BOARD_FRAME,
      width: BOARD_SIZE,
      height: BOARD_SIZE,
    }),
    []
  );

  const launchShot = useCallback(
    (overrideAngleRad?: number, overridePowerRatio?: number) => {
      if (isShootingRef.current) return;

      const currentPieces = piecesRef.current.map((p) => ({ ...p }));
      const striker = currentPieces.find((p) => p.type === 'STRIKER');
      if (!striker) return;

      const rad =
        overrideAngleRad !== undefined ? overrideAngleRad : (angleDegrees * Math.PI) / 180;
      const ratio =
        overridePowerRatio !== undefined ? overridePowerRatio : powerPercent / 100;
      const launchSpeed = Math.max(0.08, Math.min(1, ratio)) * 2400;

      striker.vx = Math.cos(rad) * launchSpeed;
      striker.vy = Math.sin(rad) * launchSpeed;

      isShootingRef.current = true;
      setIsShooting(true);

      let lastTime = performance.now();

      const stepFrame = (now: number) => {
        const dt = Math.min(0.028, Math.max(0.006, (now - lastTime) / 1000));
        lastTime = now;

        const friction = 1850;
        let moving = false;

        const pxList = currentPieces.map((p) => ({
          piece: p,
          x: BOARD_FRAME + p.normX * BOARD_SIZE,
          y: BOARD_FRAME + p.normY * BOARD_SIZE,
          r: p.radiusNorm * BOARD_SIZE,
        }));

        const pocketR = BOARD_SIZE * 0.056;
        const inset = pocketR * 1.08;
        const pockets = [
          [BOARD_FRAME + inset, BOARD_FRAME + inset],
          [BOARD_FRAME + BOARD_SIZE - inset, BOARD_FRAME + inset],
          [BOARD_FRAME + inset, BOARD_FRAME + BOARD_SIZE - inset],
          [BOARD_FRAME + BOARD_SIZE - inset, BOARD_FRAME + BOARD_SIZE - inset],
        ];

        for (const item of pxList) {
          const p = item.piece;
          if (p.pocketed) continue;

          item.x += p.vx * dt;
          item.y += p.vy * dt;

          if (item.x - item.r < BOARD_FRAME) {
            item.x = BOARD_FRAME + item.r;
            p.vx = Math.abs(p.vx) * 0.84;
          } else if (item.x + item.r > BOARD_FRAME + BOARD_SIZE) {
            item.x = BOARD_FRAME + BOARD_SIZE - item.r;
            p.vx = -Math.abs(p.vx) * 0.84;
          }

          if (item.y - item.r < BOARD_FRAME) {
            item.y = BOARD_FRAME + item.r;
            p.vy = Math.abs(p.vy) * 0.84;
          } else if (item.y + item.r > BOARD_FRAME + BOARD_SIZE) {
            item.y = BOARD_FRAME + BOARD_SIZE - item.r;
            p.vy = -Math.abs(p.vy) * 0.84;
          }

          if (p.type !== 'STRIKER') {
            for (const [pkx, pky] of pockets) {
              if (Math.hypot(item.x - pkx, item.y - pky) <= pocketR) {
                p.pocketed = true;
                p.vx = 0;
                p.vy = 0;
                break;
              }
            }
          }

          if (!p.pocketed) {
            const spd = Math.hypot(p.vx, p.vy);
            if (spd > 1) {
              const newSpd = Math.max(0, spd - friction * dt);
              p.vx = (p.vx / spd) * newSpd;
              p.vy = (p.vy / spd) * newSpd;
              if (newSpd > 24) {
                moving = true;
              } else {
                p.vx = 0;
                p.vy = 0;
              }
            }
          }
        }

        for (let i = 0; i < pxList.length; i++) {
          const a = pxList[i];
          if (a.piece.pocketed) continue;
          for (let j = i + 1; j < pxList.length; j++) {
            const b = pxList[j];
            if (b.piece.pocketed) continue;

            const dx = b.x - a.x;
            const dy = b.y - a.y;
            const dist = Math.hypot(dx, dy);
            const minDist = a.r + b.r;
            if (dist > 0.001 && dist < minDist) {
              const nx = dx / dist;
              const ny = dy / dist;
              const overlap = (minDist - dist) * 0.5;
              a.x -= nx * overlap;
              a.y -= ny * overlap;
              b.x += nx * overlap;
              b.y += ny * overlap;

              const rvx = b.piece.vx - a.piece.vx;
              const rvy = b.piece.vy - a.piece.vy;
              const velAlongNormal = rvx * nx + rvy * ny;
              if (velAlongNormal < 0) {
                const restitution = 0.92;
                const invM1 = 1 / a.piece.mass;
                const invM2 = 1 / b.piece.mass;
                const jImpulse = (-(1 + restitution) * velAlongNormal) / (invM1 + invM2);
                a.piece.vx -= jImpulse * invM1 * nx;
                a.piece.vy -= jImpulse * invM1 * ny;
                b.piece.vx += jImpulse * invM2 * nx;
                b.piece.vy += jImpulse * invM2 * ny;
              }
            }
          }
        }

        for (const item of pxList) {
          item.piece.normX = (item.x - BOARD_FRAME) / BOARD_SIZE;
          item.piece.normY = (item.y - BOARD_FRAME) / BOARD_SIZE;
        }

        const totalPocketed = currentPieces.filter(
          (p) => p.type !== 'STRIKER' && p.pocketed
        ).length;
        setPocketedCount(totalPocketed);
        setPieces(currentPieces.map((p) => ({ ...p })));

        if (moving) {
          animFrameRef.current = requestAnimationFrame(stepFrame);
        } else {
          const updated = currentPieces.map((p) =>
            p.type === 'STRIKER'
              ? { ...p, normX: 0.5, normY: STRIKER_BASELINE_Y_NORM, vx: 0, vy: 0, pocketed: false }
              : { ...p }
          );
          setPieces(updated);
          isShootingRef.current = false;
          setIsShooting(false);
        }
      };

      animFrameRef.current = requestAnimationFrame(stepFrame);
    },
    [angleDegrees, powerPercent]
  );

  useEffect(() => {
    if (!autoPlayEnabled || calibrationMode) {
      if (autoPlayTimerRef.current !== null) {
        window.clearInterval(autoPlayTimerRef.current);
        autoPlayTimerRef.current = null;
      }
      return;
    }

    const immediateTimer = window.setTimeout(() => {
      if (!isShootingRef.current) {
        launchShot();
      }
    }, 350);

    autoPlayTimerRef.current = window.setInterval(() => {
      if (!isShootingRef.current) {
        launchShot();
      }
    }, 2400);

    return () => {
      window.clearTimeout(immediateTimer);
      if (autoPlayTimerRef.current !== null) {
        window.clearInterval(autoPlayTimerRef.current);
        autoPlayTimerRef.current = null;
      }
    };
  }, [autoPlayEnabled, calibrationMode, launchShot]);

  useEffect(() => {
    return () => {
      if (animFrameRef.current !== null) {
        cancelAnimationFrame(animFrameRef.current);
      }
    };
  }, []);

  const handleResetBoard = () => {
    if (animFrameRef.current !== null) {
      cancelAnimationFrame(animFrameRef.current);
    }
    isShootingRef.current = false;
    setIsShooting(false);
    setAutoPlayEnabled(false);
    setPocketedCount(0);
    setPieces(createDefaultPieces());
  };

  useEffect(() => {
    const canvas = canvasRef.current;
    if (!canvas) return;
    const ctx = canvas.getContext('2d');
    if (!ctx) return;

    ctx.clearRect(0, 0, CANVAS_SIZE, CANVAS_SIZE);

    ctx.fillStyle = '#3A2618';
    ctx.beginPath();
    ctx.roundRect(0, 0, CANVAS_SIZE, CANVAS_SIZE, 28);
    ctx.fill();

    ctx.strokeStyle = '#5B3D27';
    ctx.lineWidth = 2;
    ctx.beginPath();
    ctx.roundRect(10, 10, CANVAS_SIZE - 20, CANVAS_SIZE - 20, 22);
    ctx.stroke();

    ctx.fillStyle = '#E7D3B0';
    ctx.beginPath();
    ctx.roundRect(BOARD_FRAME, BOARD_FRAME, BOARD_SIZE, BOARD_SIZE, 12);
    ctx.fill();

    const cx = BOARD_FRAME + BOARD_SIZE / 2;
    const cy = BOARD_FRAME + BOARD_SIZE / 2;
    ctx.strokeStyle = 'rgba(127, 29, 29, 0.55)';
    ctx.lineWidth = 2;
    ctx.beginPath();
    ctx.arc(cx, cy, BOARD_SIZE * 0.145, 0, Math.PI * 2);
    ctx.stroke();

    const baseY = BOARD_FRAME + BOARD_SIZE * STRIKER_BASELINE_Y_NORM;
    ctx.beginPath();
    ctx.moveTo(BOARD_FRAME + BOARD_SIZE * 0.18, baseY - 10);
    ctx.lineTo(BOARD_FRAME + BOARD_SIZE * 0.82, baseY - 10);
    ctx.moveTo(BOARD_FRAME + BOARD_SIZE * 0.18, baseY + 10);
    ctx.lineTo(BOARD_FRAME + BOARD_SIZE * 0.82, baseY + 10);
    ctx.stroke();

    const pocketR = BOARD_SIZE * 0.056;
    const inset = pocketR * 1.08;
    const pockets = [
      [BOARD_FRAME + inset, BOARD_FRAME + inset],
      [BOARD_FRAME + BOARD_SIZE - inset, BOARD_FRAME + inset],
      [BOARD_FRAME + inset, BOARD_FRAME + BOARD_SIZE - inset],
      [BOARD_FRAME + BOARD_SIZE - inset, BOARD_FRAME + BOARD_SIZE - inset],
    ];
    ctx.fillStyle = '#111317';
    for (const [px, py] of pockets) {
      ctx.beginPath();
      ctx.arc(px, py, pocketR, 0, Math.PI * 2);
      ctx.fill();
    }

    if (calibrationMode) {
      ctx.save();
      ctx.strokeStyle = 'rgba(59, 130, 246, 0.85)';
      ctx.lineWidth = 2.5;
      ctx.setLineDash([6, 6]);
      ctx.strokeRect(BOARD_FRAME, BOARD_FRAME, BOARD_SIZE, BOARD_SIZE);
      ctx.restore();
    }

    for (const p of pieces) {
      if (p.pocketed) continue;
      const px = BOARD_FRAME + p.normX * BOARD_SIZE;
      const py = BOARD_FRAME + p.normY * BOARD_SIZE;
      const r = p.radiusNorm * BOARD_SIZE;

      ctx.fillStyle =
        p.type === 'STRIKER'
          ? '#06B6D4'
          : p.type === 'QUEEN'
          ? '#DC2626'
          : p.type === 'WHITE'
          ? '#FAF5E8'
          : '#27272A';
      ctx.beginPath();
      ctx.arc(px, py, r, 0, Math.PI * 2);
      ctx.fill();

      ctx.strokeStyle = calibrationMode ? '#3B82F6' : '#1F2937';
      ctx.lineWidth = calibrationMode ? 2.5 : 2;
      ctx.stroke();
    }

    if (aimLineEnabled && !isShooting) {
      const striker = pieces.find((p) => p.type === 'STRIKER');
      if (striker) {
        const sx = BOARD_FRAME + striker.normX * BOARD_SIZE;
        const sy = BOARD_FRAME + striker.normY * BOARD_SIZE;
        const rad = (angleDegrees * Math.PI) / 180;
        const pullLength = 30 + (powerPercent / 100) * 145;
        const pullEndX = sx - Math.cos(rad) * pullLength;
        const pullEndY = sy - Math.sin(rad) * pullLength;

        ctx.save();
        ctx.strokeStyle = 'rgba(30, 41, 59, 0.65)';
        ctx.lineWidth = 2.5;
        ctx.setLineDash([6, 6]);
        ctx.beginPath();
        ctx.moveTo(sx, sy);
        ctx.lineTo(pullEndX, pullEndY);
        ctx.stroke();
        ctx.restore();

        ctx.fillStyle = '#F43F5E';
        ctx.beginPath();
        ctx.arc(pullEndX, pullEndY, 5.5, 0, Math.PI * 2);
        ctx.fill();
      }

      const { segments, pocketHits } = calculateTrajectory(simConfig, boardBounds, pieces);
      for (let i = 0; i < 4; i++) {
        if (pocketHits[i]) {
          ctx.save();
          ctx.strokeStyle = '#10B981';
          ctx.lineWidth = 3.5;
          ctx.beginPath();
          ctx.arc(pockets[i][0], pockets[i][1], pocketR + 3, 0, Math.PI * 2);
          ctx.stroke();
          ctx.restore();
        }
      }
      for (const seg of segments) {
        drawSegment(ctx, seg);
      }
    }

    if (manualPullRef.current.active) {
      const striker = pieces.find((p) => p.type === 'STRIKER');
      if (striker) {
        const sx = BOARD_FRAME + striker.normX * BOARD_SIZE;
        const sy = BOARD_FRAME + striker.normY * BOARD_SIZE;
        ctx.strokeStyle = '#2563EB';
        ctx.lineWidth = 3.5;
        ctx.beginPath();
        ctx.moveTo(sx, sy);
        ctx.lineTo(manualPullRef.current.x, manualPullRef.current.y);
        ctx.stroke();
      }
    }
  }, [pieces, aimLineEnabled, calibrationMode, angleDegrees, powerPercent, simConfig, boardBounds, isShooting]);

  const getBoardCoords = (e: React.PointerEvent<HTMLCanvasElement>) => {
    const canvas = canvasRef.current;
    if (!canvas) return { x: 0, y: 0 };
    const rect = canvas.getBoundingClientRect();
    return {
      x: ((e.clientX - rect.left) / rect.width) * CANVAS_SIZE,
      y: ((e.clientY - rect.top) / rect.height) * CANVAS_SIZE,
    };
  };

  const handleCanvasPointerDown = (e: React.PointerEvent<HTMLCanvasElement>) => {
    if (isShooting) return;
    const { x, y } = getBoardCoords(e);

    if (calibrationMode) {
      for (const p of pieces) {
        if (p.pocketed) continue;
        const px = BOARD_FRAME + p.normX * BOARD_SIZE;
        const py = BOARD_FRAME + p.normY * BOARD_SIZE;
        if (Math.hypot(x - px, y - py) <= p.radiusNorm * BOARD_SIZE * 1.9) {
          draggingPieceIdRef.current = p.id;
          e.currentTarget.setPointerCapture(e.pointerId);
          return;
        }
      }
      return;
    }

    const striker = pieces.find((p) => p.type === 'STRIKER');
    if (!striker) return;
    const sx = BOARD_FRAME + striker.normX * BOARD_SIZE;
    const sy = BOARD_FRAME + striker.normY * BOARD_SIZE;
    if (Math.hypot(x - sx, y - sy) <= striker.radiusNorm * BOARD_SIZE * 2.8) {
      manualPullRef.current = { active: true, x, y };
      e.currentTarget.setPointerCapture(e.pointerId);
    }
  };

  const handleCanvasPointerMove = (e: React.PointerEvent<HTMLCanvasElement>) => {
    const { x, y } = getBoardCoords(e);

    if (calibrationMode && draggingPieceIdRef.current) {
      const normX = Math.max(0.05, Math.min(0.95, (x - BOARD_FRAME) / BOARD_SIZE));
      const normY = Math.max(0.05, Math.min(0.95, (y - BOARD_FRAME) / BOARD_SIZE));
      setPieces((prev) =>
        prev.map((p) => (p.id === draggingPieceIdRef.current ? { ...p, normX, normY } : p))
      );
      return;
    }

    if (manualPullRef.current.active) {
      manualPullRef.current = { active: true, x, y };
      const striker = pieces.find((p) => p.type === 'STRIKER');
      if (striker) {
        const sx = BOARD_FRAME + striker.normX * BOARD_SIZE;
        const sy = BOARD_FRAME + striker.normY * BOARD_SIZE;
        const dx = sx - x;
        const dy = sy - y;
        const dist = Math.hypot(dx, dy);
        if (dist > 10) {
          const deg = Math.round((Math.atan2(dy, dx) * 180) / Math.PI);
          const pwr = Math.max(5, Math.min(100, Math.round((dist / 160) * 100)));
          setAngleDegrees(deg);
          setPowerPercent(pwr);
        }
      }
    }
  };

  const handleCanvasPointerUp = (e: React.PointerEvent<HTMLCanvasElement>) => {
    if (draggingPieceIdRef.current) {
      draggingPieceIdRef.current = null;
      return;
    }
    if (manualPullRef.current.active) {
      const endX = manualPullRef.current.x;
      const endY = manualPullRef.current.y;
      manualPullRef.current = { active: false, x: 0, y: 0 };
      e.currentTarget.releasePointerCapture(e.pointerId);

      const striker = pieces.find((p) => p.type === 'STRIKER');
      if (striker) {
        const sx = BOARD_FRAME + striker.normX * BOARD_SIZE;
        const sy = BOARD_FRAME + striker.normY * BOARD_SIZE;
        const dx = sx - endX;
        const dy = sy - endY;
        const dist = Math.hypot(dx, dy);
        if (dist > 16) {
          launchShot(Math.atan2(dy, dx), Math.min(1, dist / 160));
        }
      }
    }
  };

  const startFloatingDrag = (e: React.PointerEvent<HTMLElement>, isBubbleTapCandidate: boolean) => {
    const startX = e.clientX;
    const startY = e.clientY;
    const originX = panelPos.x;
    const originY = panelPos.y;
    let moved = false;

    const onMove = (ev: PointerEvent) => {
      const dx = ev.clientX - startX;
      const dy = ev.clientY - startY;
      if (Math.hypot(dx, dy) > 6) moved = true;

      const arena = arenaRef.current;
      const maxW = arena ? arena.clientWidth - (isPanelExpanded ? 292 : 64) : 600;
      const maxH = arena ? arena.clientHeight - (isPanelExpanded ? 410 : 64) : 500;
      setPanelPos({
        x: Math.max(8, Math.min(Math.max(8, maxW), originX + dx)),
        y: Math.max(8, Math.min(Math.max(8, maxH), originY + dy)),
      });
    };

    const onUp = () => {
      window.removeEventListener('pointermove', onMove);
      window.removeEventListener('pointerup', onUp);
      if (!moved && isBubbleTapCandidate) {
        setIsPanelExpanded(true);
      }
    };

    window.addEventListener('pointermove', onMove);
    window.addEventListener('pointerup', onUp);
  };

  return (
    <div className="min-h-screen bg-[#0E1116] text-[#F3F6FA] flex flex-col">
      <header className="border-b border-[#232A35] bg-[#12161D]">
        <div className="max-w-[1280px] mx-auto px-6 py-3.5 flex items-center justify-between gap-8">
          <span className="text-base font-bold tracking-tight text-[#F3F6FA] whitespace-nowrap shrink-0">
            Carrom Aim Assistant
          </span>

          <nav className="flex items-center gap-6 text-sm font-medium">
            <button
              type="button"
              onClick={() => setActiveView('simulator')}
              className={`whitespace-nowrap shrink-0 transition-colors pb-0.5 ${
                activeView === 'simulator'
                  ? 'text-[#22D3EE] border-b border-[#22D3EE]'
                  : 'text-[#9AA5B4] hover:text-[#F3F6FA]'
              }`}
            >
              Interactive Simulator
            </button>
            <button
              type="button"
              onClick={() => setActiveView('files')}
              className={`whitespace-nowrap shrink-0 transition-colors pb-0.5 ${
                activeView === 'files'
                  ? 'text-[#22D3EE] border-b border-[#22D3EE]'
                  : 'text-[#9AA5B4] hover:text-[#F3F6FA]'
              }`}
            >
              Android Project Files
            </button>
          </nav>

          <button
            type="button"
            onClick={handleResetBoard}
            className="inline-flex items-center gap-2 px-4 py-2 text-xs font-semibold rounded-lg bg-[#1F2630] text-[#F3F6FA] border border-[#2D3643] hover:bg-[#27303D] transition-colors whitespace-nowrap shrink-0"
          >
            <RotateCcw className="w-3.5 h-3.5 text-[#22D3EE]" />
            Reset Board
          </button>
        </div>
      </header>

      {activeView === 'simulator' ? (
        <main className="flex-1 max-w-[1280px] w-full mx-auto px-6 py-6 grid grid-cols-1 lg:grid-cols-[1fr_320px] gap-6 items-start">
          <section
            ref={arenaRef}
            className="relative rounded-2xl bg-[#141922] border border-[#242C38] p-4 sm:p-6 flex flex-col items-center justify-center min-h-[650px] overflow-hidden select-none"
          >
            <canvas
              ref={canvasRef}
              width={CANVAS_SIZE}
              height={CANVAS_SIZE}
              onPointerDown={handleCanvasPointerDown}
              onPointerMove={handleCanvasPointerMove}
              onPointerUp={handleCanvasPointerUp}
              className="w-full max-w-[520px] aspect-square touch-none cursor-crosshair rounded-2xl"
            />

            {/* Bottom Carrom Pool Striker Slider Bar */}
            <div className="mt-4 w-full max-w-[340px] rounded-full bg-[#3A2618] border border-[#5B3D27] px-4 py-2 flex items-center gap-3">
              <span className="text-[11px] font-medium text-[#E7D3B0] whitespace-nowrap">
                Striker
              </span>
              <input
                type="range"
                min={18}
                max={82}
                value={Math.round(strikerNormX * 100)}
                onChange={(e) => handleStrikerXChange(Number(e.target.value) / 100)}
                className="w-full accent-[#22D3EE]"
              />
            </div>

            <div className="mt-3 flex flex-wrap items-center justify-center gap-x-4 gap-y-1 text-xs text-[#9AA5B4] font-mono-tabular">
              <span className="text-[#22D3EE]">Cyan: Striker</span>
              <span aria-hidden="true">·</span>
              <span className="text-[#F59E0B]">Amber: Deflection</span>
              <span aria-hidden="true">·</span>
              <span className="text-[#10B981]">Emerald: Piece & Pocket</span>
              <span aria-hidden="true">·</span>
              <span className="text-[#EC4899]">Pink: Chain 2+</span>
              <span aria-hidden="true">·</span>
              <span>Pocketed: {pocketedCount}</span>
            </div>

            {!isPanelExpanded ? (
              <button
                type="button"
                aria-label="Open Aim Controls"
                onPointerDown={(e) => startFloatingDrag(e, true)}
                style={{ transform: `translate3d(${panelPos.x}px, ${panelPos.y}px, 0)` }}
                className="absolute top-0 left-0 w-14 h-14 rounded-full bg-[#161B22] border-2 border-[#22D3EE] shadow-xl flex items-center justify-center cursor-grab active:cursor-grabbing"
              >
                <Crosshair className="w-6 h-6 text-[#22D3EE]" />
              </button>
            ) : (
              <div
                style={{ transform: `translate3d(${panelPos.x}px, ${panelPos.y}px, 0)` }}
                className="absolute top-0 left-0 w-[276px] rounded-[20px] bg-[#161B22] border border-[#2D3643] shadow-2xl p-3.5 space-y-2.5"
              >
                <div
                  onPointerDown={(e) => startFloatingDrag(e, false)}
                  className="flex items-center justify-between gap-2 pb-1 cursor-grab active:cursor-grabbing"
                >
                  <div className="flex items-center gap-2">
                    <Crosshair className="w-4 h-4 text-[#22D3EE]" />
                    <span className="text-sm font-semibold text-[#F3F6FA]">Aim Controls</span>
                  </div>
                  <button
                    type="button"
                    aria-label="Minimize to bubble"
                    onClick={() => setIsPanelExpanded(false)}
                    className="w-8 h-8 rounded-lg bg-[#1F2630] border border-[#2D3643] flex items-center justify-center text-[#F3F6FA] hover:bg-[#293240]"
                  >
                    <Minimize2 className="w-4 h-4" />
                  </button>
                </div>

                <div className="rounded-xl bg-[#1F2630] border border-[#2D3643] px-3 py-2 space-y-2">
                  <ToggleRow
                    label="Aim Line"
                    checked={aimLineEnabled}
                    accent="cyan"
                    onChange={setAimLineEnabled}
                  />
                  <ToggleRow
                    label="Auto Play"
                    checked={autoPlayEnabled}
                    accent="emerald"
                    onChange={(next) => {
                      setAutoPlayEnabled(next);
                      if (next) setCalibrationMode(false);
                    }}
                  />
                  <ToggleRow
                    label="Calibrate Pieces"
                    checked={calibrationMode}
                    accent="blue"
                    onChange={(next) => {
                      setCalibrationMode(next);
                      if (next) setAutoPlayEnabled(false);
                    }}
                  />
                </div>

                <div className="rounded-xl bg-[#1F2630] border border-[#2D3643] p-2.5 space-y-2">
                  <div>
                    <div className="flex justify-between text-xs mb-1">
                      <span className="text-[#9AA5B4]">Striker Position</span>
                      <span className="font-mono-tabular text-[#3B82F6]">
                        {Math.round(strikerNormX * 100)}%
                      </span>
                    </div>
                    <input
                      type="range"
                      min={18}
                      max={82}
                      value={Math.round(strikerNormX * 100)}
                      onChange={(e) => handleStrikerXChange(Number(e.target.value) / 100)}
                      className="w-full accent-[#3B82F6]"
                    />
                  </div>

                  <div>
                    <div className="flex justify-between text-xs mb-1">
                      <span className="text-[#9AA5B4]">Angle</span>
                      <span className="font-mono-tabular text-[#22D3EE]">{angleDegrees} deg</span>
                    </div>
                    <input
                      type="range"
                      min={-180}
                      max={180}
                      value={angleDegrees}
                      onChange={(e) => setAngleDegrees(Number(e.target.value))}
                      className="w-full accent-[#22D3EE]"
                    />
                  </div>

                  <div>
                    <div className="flex justify-between text-xs mb-1">
                      <span className="text-[#9AA5B4]">Power</span>
                      <span className="font-mono-tabular text-[#10B981]">{powerPercent}%</span>
                    </div>
                    <input
                      type="range"
                      min={5}
                      max={100}
                      value={powerPercent}
                      onChange={(e) => setPowerPercent(Number(e.target.value))}
                      className="w-full accent-[#10B981]"
                    />
                  </div>

                  <div className="flex items-center justify-between pt-1">
                    <span className="text-xs text-[#9AA5B4]">Chain Steps</span>
                    <div className="flex items-center gap-1">
                      {[1, 2, 3].map((step) => (
                        <button
                          key={step}
                          type="button"
                          onClick={() => setMaxChainSteps(step)}
                          className={`w-8 h-7 rounded-md text-xs font-semibold font-mono-tabular transition-colors ${
                            maxChainSteps === step
                              ? 'bg-[#22D3EE] text-[#0E1116]'
                              : 'bg-[#2D3643] text-[#F3F6FA] hover:bg-[#374252]'
                          }`}
                        >
                          {step}
                        </button>
                      ))}
                    </div>
                  </div>
                </div>

                <button
                  type="button"
                  disabled={isShooting}
                  onClick={() => launchShot()}
                  className="w-full h-9 rounded-xl bg-[#22D3EE] text-[#0E1116] font-semibold text-xs inline-flex items-center justify-center gap-1.5 hover:bg-[#38BDF8] disabled:opacity-50 transition-colors"
                >
                  <Play className="w-3.5 h-3.5 fill-current" />
                  Shoot Once
                </button>
              </div>
            )}
          </section>

          <aside className="rounded-2xl bg-[#141922] border border-[#242C38] p-5 space-y-5">
            <div>
              <h1 className="text-lg font-bold text-[#F3F6FA]">Carrom Disc Pool Geometry</h1>
              <p className="mt-1.5 text-sm text-[#9AA5B4] leading-relaxed">
                Board proportions, 1:1 square cushions, corner pockets, and baseline coordinates are tuned to match Carrom Disc Pool.
              </p>
            </div>

            <div className="border-t border-[#232A35] pt-4 space-y-3 text-sm">
              <div className="flex items-start gap-3">
                <Move className="w-4 h-4 text-[#22D3EE] shrink-0 mt-0.5" />
                <div>
                  <div className="font-semibold text-[#F3F6FA]">Non-Blocking Touch Overlay</div>
                  <div className="text-xs text-[#9AA5B4] mt-0.5">
                    The Android overlay window now spans only the board area with pass-through opacity below 0.80 so phone taps always reach the game.
                  </div>
                </div>
              </div>

              <div className="flex items-start gap-3">
                <SlidersHorizontal className="w-4 h-4 text-[#10B981] shrink-0 mt-0.5" />
                <div>
                  <div className="font-semibold text-[#F3F6FA]">Striker & Pocket Alignment</div>
                  <div className="text-xs text-[#9AA5B4] mt-0.5">
                    Move Striker Position or pull directly on the board; pocket rings light up emerald whenever a path enters a corner pocket.
                  </div>
                </div>
              </div>

              <div className="flex items-start gap-3">
                <FolderGit2 className="w-4 h-4 text-[#F59E0B] shrink-0 mt-0.5" />
                <div>
                  <div className="font-semibold text-[#F3F6FA]">GitHub Actions Ready</div>
                  <div className="text-xs text-[#9AA5B4] mt-0.5">
                    Push the updated repository to build the fixed Android debug APK automatically.
                  </div>
                </div>
              </div>
            </div>
          </aside>
        </main>
      ) : (
        <main className="flex-1 max-w-[1280px] w-full mx-auto px-6 py-6">
          <div className="rounded-2xl bg-[#141922] border border-[#242C38] p-6">
            <div className="flex flex-wrap items-center justify-between gap-4 pb-4 border-b border-[#232A35]">
              <div>
                <h1 className="text-lg font-bold text-[#F3F6FA]">
                  Standalone Android Java & Gradle Project Tree
                </h1>
                <p className="text-sm text-[#9AA5B4] mt-1">
                  Push this repository to GitHub to trigger .github/workflows/android.yml and download the built debug APK artifact.
                </p>
              </div>
              <span className="text-xs text-[#22D3EE] font-mono-tabular">
                Java 17 · Android SDK 34 · Gradle 8.7
              </span>
            </div>

            <div className="divide-y divide-[#232A35]">
              {ANDROID_PROJECT_FILES.map((file) => (
                <div
                  key={file.path}
                  className="py-3.5 flex flex-col sm:flex-row sm:items-center justify-between gap-2"
                >
                  <div>
                    <div className="text-sm font-semibold font-mono-tabular text-[#F3F6FA]">
                      {file.path}
                    </div>
                    <div className="text-xs text-[#9AA5B4] mt-0.5">{file.summary}</div>
                  </div>
                  <span className="text-xs text-[#9AA5B4] font-mono-tabular shrink-0">
                    {file.category}
                  </span>
                </div>
              ))}
            </div>
          </div>
        </main>
      )}
    </div>
  );
}

function ToggleRow({
  label,
  checked,
  accent,
  onChange,
}: {
  label: string;
  checked: boolean;
  accent: 'cyan' | 'emerald' | 'blue';
  onChange: (next: boolean) => void;
}) {
  const activeBg =
    accent === 'cyan'
      ? 'bg-[#22D3EE]'
      : accent === 'emerald'
      ? 'bg-[#10B981]'
      : 'bg-[#3B82F6]';

  return (
    <div className="flex items-center justify-between gap-3">
      <span className="text-xs font-medium text-[#F3F6FA]">{label}</span>
      <button
        type="button"
        role="switch"
        aria-checked={checked}
        onClick={() => onChange(!checked)}
        className={`w-10 h-5.5 rounded-full p-0.5 transition-colors flex items-center ${
          checked ? activeBg : 'bg-[#2D3643]'
        }`}
      >
        <span
          className={`w-4.5 h-4.5 rounded-full bg-[#0E1116] transition-transform ${
            checked ? 'translate-x-4.5' : 'translate-x-0'
          }`}
        />
      </button>
    </div>
  );
}

function drawSegment(ctx: CanvasRenderingContext2D, seg: TrajectorySegment) {
  ctx.save();
  ctx.lineCap = 'round';
  switch (seg.role) {
    case 'STRIKER_PRIMARY':
      ctx.strokeStyle = '#22D3EE';
      ctx.lineWidth = 3.5;
      break;
    case 'STRIKER_DEFLECTION':
      ctx.strokeStyle = '#F59E0B';
      ctx.lineWidth = 3;
      ctx.setLineDash([10, 7]);
      break;
    case 'TARGET_PIECE_PRIMARY':
      ctx.strokeStyle = '#10B981';
      ctx.lineWidth = 3.2;
      break;
    case 'CHAIN_SECONDARY':
    default:
      ctx.strokeStyle = '#EC4899';
      ctx.lineWidth = 2.8;
      ctx.setLineDash([6, 6]);
      break;
  }

  ctx.beginPath();
  ctx.moveTo(seg.startX, seg.startY);
  ctx.lineTo(seg.endX, seg.endY);
  ctx.stroke();

  if (seg.endsAtImpact) {
    ctx.setLineDash([]);
    ctx.strokeStyle = '#FFFFFF';
    ctx.lineWidth = 2;
    ctx.beginPath();
    ctx.arc(seg.endX, seg.endY, 6, 0, Math.PI * 2);
    ctx.stroke();
  }

  if (seg.endsAtStop) {
    ctx.setLineDash([]);
    ctx.fillStyle = '#F43F5E';
    ctx.beginPath();
    ctx.arc(seg.endX, seg.endY, 4.5, 0, Math.PI * 2);
    ctx.fill();
    ctx.beginPath();
    ctx.arc(seg.endX, seg.endY, 9, 0, Math.PI * 2);
    ctx.stroke();
  }

  ctx.restore();
}
