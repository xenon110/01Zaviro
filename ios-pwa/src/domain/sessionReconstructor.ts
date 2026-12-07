import {
  AppEntity,
  AppTransitionEntity,
  TransitionType,
  UsageSessionEntity,
  localEpochDay,
} from './models';

export const MIN_SESSION_MS = 1_000;
export const UNLOCK_WINDOW_MS = 10_000;
export const TRANSITION_MAX_GAP_MS = 30_000;

export interface RawSessionInput {
  packageName: string;
  startTime: number;
  endTime: number;
  wasUnlockAssociated: boolean;
}

/**
 * Splits a session across local midnight boundaries and classifies transitions
 * identically to SessionReconstructor.kt.
 */
export function buildSessionsAndTransitions(
  inputs: RawSessionInput[],
  appMap: Map<string, AppEntity>,
  existingSessions: UsageSessionEntity[],
  nextSessionIdStart: number,
  nextTransitionIdStart: number
): { sessions: UsageSessionEntity[]; transitions: AppTransitionEntity[] } {
  const existingKeys = new Set(existingSessions.map((s) => `${s.packageName}:${s.startTime}`));
  const sorted = [...inputs].sort((a, b) => a.startTime - b.startTime);

  const sessions: UsageSessionEntity[] = [];
  const transitions: AppTransitionEntity[] = [];
  let sid = nextSessionIdStart;
  let tid = nextTransitionIdStart;

  let prevPkg: string | null = existingSessions.length
    ? [...existingSessions].sort((a, b) => b.endTime - a.endTime)[0].packageName
    : null;
  let lastClosedTime = existingSessions.length
    ? [...existingSessions].sort((a, b) => b.endTime - a.endTime)[0].endTime
    : 0;

  for (const item of sorted) {
    const app = appMap.get(item.packageName);
    if (!app || !app.isTracked) continue;
    if (item.endTime - item.startTime < MIN_SESSION_MS) continue;

    let cursor = item.startTime;
    let isFirstSegment = true;

    while (cursor < item.endTime) {
      const d = new Date(cursor);
      const nextMidnight = new Date(d.getFullYear(), d.getMonth(), d.getDate() + 1).getTime();
      const segEnd = Math.min(item.endTime, nextMidnight);
      const segDur = segEnd - cursor;

      if (segDur >= MIN_SESSION_MS && !existingKeys.has(`${item.packageName}:${cursor}`)) {
        const sessionDate = localEpochDay(cursor);
        const sessionPrev = isFirstSegment ? prevPkg : null;
        const unlockFlag = isFirstSegment ? item.wasUnlockAssociated : false;

        sessions.push({
          id: sid++,
          packageName: item.packageName,
          startTime: cursor,
          endTime: segEnd,
          duration: segDur,
          sessionDate,
          previousPackage: sessionPrev,
          nextPackage: null,
          sequenceId: 0,
          wasUnlockAssociated: unlockFlag,
        });
        existingKeys.add(`${item.packageName}:${cursor}`);

        if (isFirstSegment) {
          const currCat = app.category;
          if (
            prevPkg &&
            prevPkg !== item.packageName &&
            cursor - lastClosedTime <= TRANSITION_MAX_GAP_MS
          ) {
            const prevCat = appMap.get(prevPkg)?.category ?? 'UTILITY';
            let tType: TransitionType = 'NORMAL';
            if (unlockFlag && currCat === 'DISTRACTING') {
              tType = 'UNLOCK_TO_DISTRACTION';
            } else if (prevCat === 'FOCUS' && currCat === 'DISTRACTING') {
              tType = 'FOCUS_TO_DISTRACTION';
            } else if (segDur < 15_000) {
              tType = 'SHORT_SESSION';
            } else if (cursor - lastClosedTime < 10_000) {
              tType = 'REPEATED_SWITCH';
            }
            transitions.push({
              id: tid++,
              previousPackage: prevPkg,
              currentPackage: item.packageName,
              timestamp: cursor,
              transitionType: tType,
            });
          } else if (!prevPkg && unlockFlag && currCat === 'DISTRACTING') {
            transitions.push({
              id: tid++,
              previousPackage: 'UNLOCK',
              currentPackage: item.packageName,
              timestamp: cursor,
              transitionType: 'UNLOCK_TO_DISTRACTION',
            });
          }
        }
      }

      isFirstSegment = false;
      cursor = segEnd;
    }

    prevPkg = item.packageName;
    lastClosedTime = item.endTime;
  }

  return { sessions, transitions };
}
