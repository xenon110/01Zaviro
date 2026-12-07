import {
  AppCategory,
  AppEntity,
  AppOpeningStat,
  AppTransitionEntity,
  AppUsageStat,
  AttentionCapacitySummary,
  AttentionMetricEntity,
  ConfidenceLevel,
  FragmentationSummary,
  HabitLoopEntity,
  OpeningBehaviourSummary,
  PeriodReportSummary,
  RepeatedSequenceStat,
  RewardBadge,
  TransitionPairStat,
  UsageSessionEntity,
  WellnessRewardSummary,
  epochDayToDate,
  formatHourCompact,
  localEpochDay,
} from './models';

const clamp = (v: number, min: number, max: number) => Math.max(min, Math.min(max, v));

const median = (nums: number[]): number => {
  if (nums.length === 0) return 0;
  const s = [...nums].sort((a, b) => a - b);
  const mid = Math.floor(s.length / 2);
  return s.length % 2 === 0 ? (s[mid - 1] + s[mid]) / 2 : s[mid];
};

export function computeConfidence(sessions: UsageSessionEntity[]): {
  level: ConfidenceLevel;
  coverage: number;
} {
  const sessionCount = sessions.length;
  const totalActiveMillis = sessions.reduce((acc, s) => acc + s.duration, 0);
  const coverage =
    clamp(sessionCount / 12, 0, 1) * 0.5 + clamp(totalActiveMillis / 5_400_000, 0, 1) * 0.5;

  let level: ConfidenceLevel = 'HIGH';
  if (sessionCount < 4 || totalActiveMillis < 5 * 60_000) {
    level = 'INSUFFICIENT';
  } else if (coverage < 0.45) {
    level = 'LOW';
  } else if (coverage < 0.75) {
    level = 'MODERATE';
  }
  return { level, coverage };
}

export function computeDailyMetric(
  epochDay: number,
  sessions: UsageSessionEntity[],
  transitions: AppTransitionEntity[],
  appMap: Map<string, AppEntity>
): AttentionMetricEntity {
  let focusMs = 0;
  let distractMs = 0;
  const focusDurationsMin: number[] = [];
  let unlockDistracts = 0;

  for (const s of sessions) {
    const cat = appMap.get(s.packageName)?.category ?? 'UTILITY';
    if (cat === 'FOCUS') {
      focusMs += s.duration;
      focusDurationsMin.push(s.duration / 60_000);
    } else if (cat === 'DISTRACTING') {
      distractMs += s.duration;
      if (s.wasUnlockAssociated) unlockDistracts += 1;
    }
  }

  const activeTotal = Math.max(1, focusMs + distractMs);
  const focusDepth = clamp(Math.round((focusMs / activeTotal) * 100), 15, 100);
  const medianFocusMin = median(focusDurationsMin);
  const attentionSpan = clamp(Math.round((medianFocusMin / 30) * 100), 15, 100);
  const reflexShield = clamp(100 - unlockDistracts * 10, 15, 100);

  const rapidSwitches = transitions.filter(
    (t) => t.transitionType === 'REPEATED_SWITCH' || t.transitionType === 'SHORT_SESSION'
  ).length;
  const switchingTax = clamp(100 - rapidSwitches * 7, 15, 100);

  const focusEscapes = transitions.filter(
    (t) => t.transitionType === 'FOCUS_TO_DISTRACTION'
  ).length;
  const recoveryAbility = clamp(100 - focusEscapes * 12, 15, 100);

  const attentionScore = clamp(
    Math.round(
      focusDepth * 0.3 +
        attentionSpan * 0.2 +
        reflexShield * 0.2 +
        switchingTax * 0.15 +
        recoveryAbility * 0.15
    ),
    0,
    100
  );

  const { coverage } = computeConfidence(sessions);

  return {
    date: epochDay,
    attentionScore,
    focusDepth,
    attentionSpan,
    reflexShield,
    switchingTax,
    recoveryAbility,
    dataCoverage: coverage,
  };
}

export function analyzeFragmentation(
  sessions: UsageSessionEntity[],
  transitions: AppTransitionEntity[],
  appMap: Map<string, AppEntity>
): FragmentationSummary {
  const sorted = [...sessions].sort((a, b) => a.startTime - b.startTime);
  const shortSessionCount = sorted.filter((s) => s.duration < 30_000).length;

  const gapsMin: number[] = [];
  let focusSessions = 0;
  let focusIntDist = 0;
  let focusIntUtil = 0;
  const intAppCounts = new Map<string, number>();

  for (let i = 0; i < sorted.length; i++) {
    const curr = sorted[i];
    const currCat = appMap.get(curr.packageName)?.category ?? 'UTILITY';
    if (currCat === 'FOCUS') focusSessions += 1;

    if (i + 1 < sorted.length) {
      const next = sorted[i + 1];
      const gap = next.startTime - curr.endTime;
      if (gap >= 0 && gap <= 10 * 60_000) {
        gapsMin.push(gap / 60_000);
      }
      if (currCat === 'FOCUS' && next.packageName !== curr.packageName && gap <= 30_000) {
        const nextCat = appMap.get(next.packageName)?.category ?? 'UTILITY';
        if (nextCat === 'DISTRACTING') {
          focusIntDist += 1;
          const nm = appMap.get(next.packageName)?.appName ?? next.packageName;
          intAppCounts.set(nm, (intAppCounts.get(nm) ?? 0) + 1);
        } else if (nextCat === 'UTILITY') {
          focusIntUtil += 1;
        }
      }
    }
  }

  const avgMinutesBetweenSwitches = gapsMin.length
    ? gapsMin.reduce((a, b) => a + b, 0) / gapsMin.length
    : 0;
  const interruptedFocusPercent = focusSessions
    ? clamp(Math.round((focusIntDist / focusSessions) * 100), 0, 100)
    : 0;

  let mostCommonInterruptingApp: string | null = null;
  let maxInt = 0;
  for (const [k, v] of intAppCounts.entries()) {
    if (v > maxInt) {
      maxInt = v;
      mostCommonInterruptingApp = k;
    }
  }

  const validTransitions = transitions.filter((t) => t.previousPackage !== 'UNLOCK');
  const sourceTotals = new Map<string, number>();
  const pairCounts = new Map<string, { prev: string; curr: string; count: number }>();

  for (const t of validTransitions) {
    sourceTotals.set(t.previousPackage, (sourceTotals.get(t.previousPackage) ?? 0) + 1);
    const key = `${t.previousPackage}->${t.currentPackage}`;
    const existing = pairCounts.get(key);
    if (existing) existing.count += 1;
    else pairCounts.set(key, { prev: t.previousPackage, curr: t.currentPackage, count: 1 });
  }

  const topTransitions: TransitionPairStat[] = [...pairCounts.values()]
    .sort((a, b) => b.count - a.count)
    .slice(0, 6)
    .map((p) => ({
      previousPackage: p.prev,
      previousAppName: appMap.get(p.prev)?.appName ?? p.prev,
      currentPackage: p.curr,
      currentAppName: appMap.get(p.curr)?.appName ?? p.curr,
      count: p.count,
      probabilityPercent: clamp(
        Math.round((p.count / Math.max(1, sourceTotals.get(p.prev) ?? 1)) * 100),
        1,
        100
      ),
    }));

  return {
    switchCount: validTransitions.length,
    shortSessionCount,
    avgMinutesBetweenSwitches,
    focusInterruptionsByDistracting: focusIntDist,
    focusInterruptionsByUtility: focusIntUtil,
    interruptedFocusPercent,
    mostCommonInterruptingApp,
    topTransitions,
  };
}

export function analyzeAttentionCapacity(
  weekSessions: UsageSessionEntity[],
  appMap: Map<string, AppEntity>,
  todayDay = localEpochDay()
): AttentionCapacitySummary {
  const sorted = [...weekSessions].sort((a, b) => a.startTime - b.startTime);
  const focusDursMin: number[] = [];
  let focusInterruptionCount = 0;
  const recoveryMins: number[] = [];

  for (let i = 0; i < sorted.length; i++) {
    const s = sorted[i];
    const cat = appMap.get(s.packageName)?.category ?? 'UTILITY';
    if (cat === 'FOCUS') {
      focusDursMin.push(s.duration / 60_000);
      if (i + 1 < sorted.length) {
        const next = sorted[i + 1];
        const nextCat = appMap.get(next.packageName)?.category ?? 'UTILITY';
        if (next.packageName !== s.packageName && next.startTime - s.endTime <= 30_000 && nextCat === 'DISTRACTING') {
          focusInterruptionCount += 1;
          for (let j = i + 2; j < sorted.length; j++) {
            const recCat = appMap.get(sorted[j].packageName)?.category ?? 'UTILITY';
            if (recCat === 'FOCUS') {
              recoveryMins.push(clamp(Math.round((sorted[j].startTime - next.startTime) / 60_000), 1, 120));
              break;
            }
          }
        }
      }
    }
  }

  const medianUninterruptedFocusMinutes = Math.round(median(focusDursMin));
  const longestUninterruptedFocusMinutes = focusDursMin.length
    ? Math.round(Math.max(...focusDursMin))
    : 0;
  const consistencyPercent = focusDursMin.length
    ? Math.round((focusDursMin.filter((m) => m >= 15).length / focusDursMin.length) * 100)
    : 0;
  const avgRecoveryMinutes = recoveryMins.length
    ? Math.round(recoveryMins.reduce((a, b) => a + b, 0) / recoveryMins.length)
    : 0;

  const sevenDayFocusMinutes: Array<{ label: string; minutes: number }> = [];
  for (let i = 6; i >= 0; i--) {
    const d = todayDay - i;
    const label = epochDayToDate(d).toLocaleDateString(undefined, { weekday: 'short' });
    const mins = Math.round(
      sorted
        .filter((s) => s.sessionDate === d && (appMap.get(s.packageName)?.category ?? 'UTILITY') === 'FOCUS')
        .reduce((acc, s) => acc + s.duration, 0) / 60_000
    );
    sevenDayFocusMinutes.push({ label, minutes: mins });
  }

  return {
    medianUninterruptedFocusMinutes,
    longestUninterruptedFocusMinutes,
    consistencyPercent,
    focusInterruptionCount,
    avgRecoveryMinutes,
    sevenDayFocusMinutes,
  };
}

export function detectHabitLoops(
  transitions: AppTransitionEntity[],
  minOccurrences = 3
): HabitLoopEntity[] {
  const groups = new Map<string, AppTransitionEntity[]>();
  for (const t of transitions) {
    if (t.previousPackage === 'UNLOCK' || t.previousPackage === t.currentPackage) continue;
    const seq = `${t.previousPackage}->${t.currentPackage}`;
    const arr = groups.get(seq) ?? [];
    arr.push(t);
    groups.set(seq, arr);
  }
  const loops: HabitLoopEntity[] = [];
  let id = 1;
  for (const [seq, list] of groups.entries()) {
    if (list.length >= minOccurrences) {
      const times = list.map((x) => x.timestamp);
      loops.push({
        id: id++,
        sequence: seq,
        occurrenceCount: list.length,
        firstDetected: Math.min(...times),
        lastDetected: Math.max(...times),
        confidence: clamp(list.length / 10, 0.3, 1),
        dismissed: false,
      });
    }
  }
  return loops.sort((a, b) => b.occurrenceCount - a.occurrenceCount);
}

export function buildDangerHeatmap(
  sessions: UsageSessionEntity[],
  appMap: Map<string, AppEntity>
): { matrix: number[][]; rawCounts: number[][]; rawMins: number[][] } {
  const minsMatrix = Array.from({ length: 7 }, () => Array(24).fill(0));
  const rawCounts = Array.from({ length: 7 }, () => Array(24).fill(0));
  const distracting = sessions.filter(
    (s) => (appMap.get(s.packageName)?.category ?? 'UTILITY') === 'DISTRACTING'
  );
  const source = distracting.length > 0 ? distracting : sessions;

  for (const s of source) {
    const dt = new Date(s.startTime);
    const dow = dt.getDay(); // 0=Sun..6=Sat
    const hr = dt.getHours();
    minsMatrix[dow][hr] += Math.max(0.5, s.duration / 60_000);
    rawCounts[dow][hr] += 1;
  }

  let maxMins = 10;
  for (let d = 0; d < 7; d++) {
    for (let h = 0; h < 24; h++) {
      if (minsMatrix[d][h] > maxMins) maxMins = minsMatrix[d][h];
    }
  }

  const matrix = minsMatrix.map((row) => row.map((v) => v / maxMins));
  return { matrix, rawCounts, rawMins: minsMatrix };
}

export function detectRepeatedSequences(
  sessions: UsageSessionEntity[],
  appMap: Map<string, AppEntity>,
  minOccurrences = 2
): RepeatedSequenceStat[] {
  const sorted = [...sessions].sort((a, b) => a.startTime - b.startTime);
  const chains: UsageSessionEntity[][] = [];
  let current: UsageSessionEntity[] = [];

  for (const s of sorted) {
    if (current.length === 0) {
      current.push(s);
    } else {
      const prev = current[current.length - 1];
      if (s.startTime - prev.endTime > 10 * 60_000) {
        chains.push(current);
        current = [s];
      } else if (prev.packageName !== s.packageName) {
        current.push(s);
      }
    }
  }
  if (current.length) chains.push(current);

  const counts = new Map<string, { pkgs: string[]; hours: number[] }>();
  for (const chain of chains) {
    for (const len of [4, 3]) {
      for (let i = 0; i <= chain.length - len; i++) {
        const slice = chain.slice(i, i + len);
        const pkgs = slice.map((s) => s.packageName);
        if (new Set(pkgs).size < 2) continue;
        const key = pkgs.join('->');
        const entry = counts.get(key) ?? { pkgs, hours: [] };
        entry.hours.push(new Date(slice[0].startTime).getHours());
        counts.set(key, entry);
      }
    }
  }

  const results: RepeatedSequenceStat[] = [];
  for (const entry of counts.values()) {
    if (entry.hours.length >= minOccurrences) {
      const hrFreq = new Map<number, number>();
      for (const h of entry.hours) hrFreq.set(h, (hrFreq.get(h) ?? 0) + 1);
      let peakHr = entry.hours[0];
      let best = 0;
      for (const [h, c] of hrFreq.entries()) {
        if (c > best) {
          best = c;
          peakHr = h;
        }
      }
      results.push({
        packageNames: entry.pkgs,
        appNames: entry.pkgs.map((p) => appMap.get(p)?.appName ?? p),
        count: entry.hours.length,
        peakWindowLabel: `${formatHourCompact(peakHr)} – ${formatHourCompact((peakHr + 2) % 24)}`,
      });
    }
  }
  return results.sort((a, b) => b.count - a.count).slice(0, 5);
}

export function computeAppStats(
  sessions: UsageSessionEntity[],
  appMap: Map<string, AppEntity>
): AppUsageStat[] {
  const byPkg = new Map<string, UsageSessionEntity[]>();
  for (const s of sessions) {
    const arr = byPkg.get(s.packageName) ?? [];
    arr.push(s);
    byPkg.set(s.packageName, arr);
  }

  const sortedAll = [...sessions].sort((a, b) => a.startTime - b.startTime);
  const stats: AppUsageStat[] = [];

  for (const [pkg, list] of byPkg.entries()) {
    const app = appMap.get(pkg);
    const total = list.reduce((acc, s) => acc + s.duration, 0);
    const durs = list.map((s) => s.duration);
    const hrs = new Map<number, number>();
    for (const s of list) {
      const h = new Date(s.startTime).getHours();
      hrs.set(h, (hrs.get(h) ?? 0) + 1);
    }
    let typicalHour: number | null = null;
    let bestHrCount = 0;
    for (const [h, c] of hrs.entries()) {
      if (c > bestHrCount) {
        bestHrCount = c;
        typicalHour = h;
      }
    }

    const prevCounts = new Map<string, number>();
    const nextCounts = new Map<string, number>();
    for (let i = 0; i < sortedAll.length; i++) {
      if (sortedAll[i].packageName === pkg) {
        if (i > 0 && sortedAll[i - 1].packageName !== pkg) {
          const pn = appMap.get(sortedAll[i - 1].packageName)?.appName ?? sortedAll[i - 1].packageName;
          prevCounts.set(pn, (prevCounts.get(pn) ?? 0) + 1);
        }
        if (i + 1 < sortedAll.length && sortedAll[i + 1].packageName !== pkg) {
          const nn = appMap.get(sortedAll[i + 1].packageName)?.appName ?? sortedAll[i + 1].packageName;
          nextCounts.set(nn, (nextCounts.get(nn) ?? 0) + 1);
        }
      }
    }

    const topKey = (m: Map<string, number>) => {
      let bestK: string | null = null;
      let bestV = 0;
      for (const [k, v] of m.entries()) {
        if (v > bestV) {
          bestV = v;
          bestK = k;
        }
      }
      return bestK;
    };

    stats.push({
      packageName: pkg,
      appName: app?.appName ?? pkg,
      category: app?.category ?? 'UTILITY',
      totalDurationMillis: total,
      sessionCount: list.length,
      medianDurationMillis: median(durs),
      longestDurationMillis: Math.max(...durs),
      averageDurationMillis: Math.round(total / list.length),
      precedingAppName: topKey(prevCounts),
      followingAppName: topKey(nextCounts),
      typicalHour,
    });
  }

  return stats.sort((a, b) => b.totalDurationMillis - a.totalDurationMillis);
}

export function analyzeOpeningBehaviour(
  todaySessions: UsageSessionEntity[],
  weekSessions: UsageSessionEntity[],
  appMap: Map<string, AppEntity>,
  todayDay = localEpochDay()
): OpeningBehaviourSummary {
  const sorted = [...todaySessions].sort((a, b) => a.startTime - b.startTime);
  const hourlyOpenings = Array(24).fill(0);
  const gapsMin: number[] = [];

  for (let i = 0; i < sorted.length; i++) {
    const hr = new Date(sorted[i].startTime).getHours();
    hourlyOpenings[hr] += 1;
    if (i > 0) {
      const gap = sorted[i].startTime - sorted[i - 1].endTime;
      if (gap >= 0 && gap <= 120 * 60_000) gapsMin.push(gap / 60_000);
    }
  }

  const sevenDayDailyOpenings: Array<{ label: string; count: number }> = [];
  for (let i = 6; i >= 0; i--) {
    const d = todayDay - i;
    const label = epochDayToDate(d).toLocaleDateString(undefined, { weekday: 'short' });
    const count = weekSessions.filter((s) => s.sessionDate === d).length;
    sevenDayDailyOpenings.push({ label, count });
  }

  const byPkg = new Map<string, UsageSessionEntity[]>();
  for (const s of sorted) {
    const arr = byPkg.get(s.packageName) ?? [];
    arr.push(s);
    byPkg.set(s.packageName, arr);
  }

  const appStats: AppOpeningStat[] = [];
  for (const [pkg, list] of byPkg.entries()) {
    const app = appMap.get(pkg);
    const total = list.reduce((a, s) => a + s.duration, 0);
    const shortSessionCount = list.filter((s) => s.duration < 120_000).length;
    let repeatedOpeningsCount = 0;
    const sameGaps: number[] = [];
    const appHrs = Array(24).fill(0);

    for (let i = 0; i < list.length; i++) {
      appHrs[new Date(list[i].startTime).getHours()] += 1;
      if (i > 0) {
        const g = list[i].startTime - list[i - 1].endTime;
        if (g >= 0 && g <= 5 * 60_000) repeatedOpeningsCount += 1;
        if (g >= 0 && g <= 240 * 60_000) sameGaps.push(g / 60_000);
      }
    }

    let peakStart: number | null = null;
    let peakCount = 0;
    for (let h = 0; h < 23; h++) {
      const sum2 = appHrs[h] + appHrs[h + 1];
      if (sum2 > peakCount) {
        peakCount = sum2;
        peakStart = h;
      }
    }

    appStats.push({
      packageName: pkg,
      appName: app?.appName ?? pkg,
      category: app?.category ?? 'UTILITY',
      openings: list.length,
      totalDurationMillis: total,
      averageDurationMillis: Math.round(total / list.length),
      shortSessionCount,
      repeatedOpeningsCount,
      avgMinutesBetweenOpenings: sameGaps.length
        ? sameGaps.reduce((a, b) => a + b, 0) / sameGaps.length
        : 0,
      peakTwoHourStart: peakStart,
      peakTwoHourCount: peakCount,
    });
  }

  appStats.sort((a, b) => b.openings - a.openings);

  const first = sorted[0]
    ? { name: appMap.get(sorted[0].packageName)?.appName ?? sorted[0].packageName, timestamp: sorted[0].startTime }
    : null;
  const last = sorted.length
    ? {
        name: appMap.get(sorted[sorted.length - 1].packageName)?.appName ?? sorted[sorted.length - 1].packageName,
        timestamp: sorted[sorted.length - 1].startTime,
      }
    : null;

  return {
    totalOpenings: sorted.length,
    avgMinutesBetweenOpenings: gapsMin.length ? gapsMin.reduce((a, b) => a + b, 0) / gapsMin.length : 0,
    hourlyOpenings,
    sevenDayDailyOpenings,
    appStats,
    firstOpenedApp: first,
    lastOpenedApp: last,
  };
}

export function buildPeriodReport(
  days: number,
  currentSessions: UsageSessionEntity[],
  previousSessions: UsageSessionEntity[],
  appMap: Map<string, AppEntity>,
  todayDay = localEpochDay()
): PeriodReportSummary {
  const totalScreenTimeMillis = currentSessions.reduce((a, s) => a + s.duration, 0);
  const totalSessions = currentSessions.length;
  const totalOpenings = totalSessions;
  const avgSessionMillis = totalSessions ? Math.round(totalScreenTimeMillis / totalSessions) : 0;
  const longestSessionMillis = totalSessions ? Math.max(...currentSessions.map((s) => s.duration)) : 0;

  const appComparisons = computeAppStats(currentSessions, appMap);
  const mostTimeApp = appComparisons[0] ?? null;
  const mostOpenedApp = [...appComparisons].sort((a, b) => b.sessionCount - a.sessionCount)[0] ?? null;

  const hrTotals = Array(24).fill(0);
  const dayTotals = new Map<number, number>();
  for (const s of currentSessions) {
    hrTotals[new Date(s.startTime).getHours()] += s.duration;
    dayTotals.set(s.sessionDate, (dayTotals.get(s.sessionDate) ?? 0) + s.duration);
  }

  let mostActiveHour: number | null = null;
  let maxHrMs = 0;
  for (let h = 0; h < 24; h++) {
    if (hrTotals[h] > maxHrMs) {
      maxHrMs = hrTotals[h];
      mostActiveHour = h;
    }
  }

  let mostActiveDayLabel: string | null = null;
  let maxDayMs = 0;
  for (const [d, ms] of dayTotals.entries()) {
    if (ms > maxDayMs) {
      maxDayMs = ms;
      mostActiveDayLabel = epochDayToDate(d).toLocaleDateString(undefined, { weekday: 'short', month: 'short', day: 'numeric' });
    }
  }

  const prevTotalMs = previousSessions.reduce((a, s) => a + s.duration, 0);
  const prevOpenings = previousSessions.length;
  const screenTimeDeltaPct =
    prevTotalMs >= 60_000 ? Math.round(((totalScreenTimeMillis - prevTotalMs) / prevTotalMs) * 100) : null;
  const openingsDeltaPct =
    prevOpenings >= 5 ? Math.round(((totalOpenings - prevOpenings) / prevOpenings) * 100) : null;

  const dailyUsageTrend: Array<{ label: string; minutes: number }> = [];
  for (let i = days - 1; i >= 0; i--) {
    const d = todayDay - i;
    const mins = Math.round((dayTotals.get(d) ?? 0) / 60_000);
    const label = epochDayToDate(d).toLocaleDateString(undefined, { weekday: 'short' });
    dailyUsageTrend.push({ label, minutes: mins });
  }

  return {
    totalScreenTimeMillis,
    totalOpenings,
    totalSessions,
    avgSessionMillis,
    longestSessionMillis,
    mostOpenedApp,
    mostTimeApp,
    mostActiveHour,
    mostActiveDayLabel,
    screenTimeDeltaPct,
    openingsDeltaPct,
    dailyUsageTrend,
    appComparisons,
  };
}

const isLateNight = (timestamp: number): boolean => {
  const d = new Date(timestamp);
  const hr = d.getHours();
  const min = d.getMinutes();
  return (hr === 22 && min >= 30) || hr >= 23 || hr < 5;
};

export function computeWellnessRewards(
  monthSessions: UsageSessionEntity[],
  appMap: Map<string, AppEntity>,
  todayScore: number,
  todayDay = localEpochDay()
): WellnessRewardSummary {
  const targetMins = 120;
  const ceilingMins = 180;

  const pointsForDay = (daySessions: UsageSessionEntity[], dayScore: number) => {
    const recMins = Math.round(
      daySessions
        .filter((s) => (appMap.get(s.packageName)?.category ?? 'UTILITY') === 'DISTRACTING')
        .reduce((a, s) => a + s.duration, 0) / 60_000
    );
    const focusBlocks = daySessions.filter(
      (s) => (appMap.get(s.packageName)?.category ?? 'UTILITY') === 'FOCUS' && s.duration >= 15 * 60_000
    ).length;
    const hasLateNight = daySessions.some(
      (s) => (appMap.get(s.packageName)?.category ?? 'UTILITY') === 'DISTRACTING' && isLateNight(s.startTime)
    );

    let pts = recMins <= targetMins ? 30 : recMins <= ceilingMins ? 15 : 0;
    pts += Math.min(35, focusBlocks * 10);
    if (!hasLateNight && daySessions.length > 0) pts += 15;
    if (dayScore >= 70) pts += 20;
    return clamp(pts, 0, 100);
  };

  const todaySessions = monthSessions.filter((s) => s.sessionDate === todayDay);
  const todayPoints = todaySessions.length ? pointsForDay(todaySessions, todayScore) : 0;

  let totalStarsEarned = 0;
  let currentStreakDays = 0;
  let streakBroken = false;

  for (let offset = 0; offset < 30; offset++) {
    const d = todayDay - offset;
    const dSessions = monthSessions.filter((s) => s.sessionDate === d);
    const pts = offset === 0 ? todayPoints : dSessions.length ? pointsForDay(dSessions, 70) : 0;
    const productive = dSessions.length > 0 && pts >= 55;
    if (productive) totalStarsEarned += 1;

    if (!streakBroken) {
      if (productive) currentStreakDays += 1;
      else if (offset > 0) streakBroken = true;
    }
  }

  const recreationalMinutesToday = Math.round(
    todaySessions
      .filter((s) => (appMap.get(s.packageName)?.category ?? 'UTILITY') === 'DISTRACTING')
      .reduce((a, s) => a + s.duration, 0) / 60_000
  );
  const lateNightDistractingMinutesToday = Math.round(
    todaySessions
      .filter((s) => (appMap.get(s.packageName)?.category ?? 'UTILITY') === 'DISTRACTING' && isLateNight(s.startTime))
      .reduce((a, s) => a + s.duration, 0) / 60_000
  );

  let benchmarkStatusLabel = 'Ready to track';
  if (todaySessions.length > 0) {
    if (recreationalMinutesToday <= targetMins) benchmarkStatusLabel = 'Within 2h healthy limit';
    else if (recreationalMinutesToday <= ceilingMins) benchmarkStatusLabel = 'Approaching 3h ceiling';
    else benchmarkStatusLabel = 'Above 3h recreational limit';
  }

  let guidelineTip = 'WHO / NIMHANS Guide: Keep recreational use ≤ 2h & rest eyes every 30–45m.';
  if (lateNightDistractingMinutesToday > 0) {
    guidelineTip = 'NIMHANS Sleep Guide: Pause distracting apps 30–60m before bed.';
  } else if (recreationalMinutesToday > ceilingMins) {
    guidelineTip = 'Public Health Guide: Aim for ≤ 2–3h daily recreational screen time.';
  } else if (todaySessions.some((s) => s.duration >= 45 * 60_000)) {
    guidelineTip = 'Digital Hygiene: Take a 5-min eye & posture break every 30–45m.';
  }

  const weekSessions = monthSessions.filter((s) => s.sessionDate >= todayDay - 6);
  const weekFocusBlocks = weekSessions.filter(
    (s) => (appMap.get(s.packageName)?.category ?? 'UTILITY') === 'FOCUS' && s.duration >= 15 * 60_000
  ).length;
  let cleanSleepDays = 0;
  for (let i = 0; i < 7; i++) {
    const ds = monthSessions.filter((s) => s.sessionDate === todayDay - i);
    if (
      ds.length > 0 &&
      !ds.some((s) => (appMap.get(s.packageName)?.category ?? 'UTILITY') === 'DISTRACTING' && isLateNight(s.startTime))
    ) {
      cleanSleepDays += 1;
    }
  }

  const badges: RewardBadge[] = [
    { id: 'starter', title: 'Starter Star', description: 'Earn your first daily star', unlocked: totalStarsEarned >= 1 },
    { id: 'streak3', title: '3-Day Star', description: '3 consecutive balanced days', unlocked: currentStreakDays >= 3 },
    { id: 'streak7', title: '7-Day Gold Star', description: '7 consecutive balanced days', unlocked: currentStreakDays >= 7 },
    {
      id: 'minimalist',
      title: '2h Balance',
      description: 'Keep recreational use ≤ 2h today',
      unlocked: todaySessions.length > 0 && recreationalMinutesToday <= targetMins,
    },
    { id: 'deepwork', title: 'Focus Builder', description: '3+ deep focus blocks this week', unlocked: weekFocusBlocks >= 3 },
    { id: 'sleep', title: 'Sleep Guardian', description: '3+ nights without late scrolling', unlocked: cleanSleepDays >= 3 },
  ];

  return {
    todayPoints,
    currentStreakDays,
    totalStarsEarned,
    recreationalMinutesToday,
    recreationalTargetMinutes: targetMins,
    lateNightDistractingMinutesToday,
    benchmarkStatusLabel,
    guidelineTip,
    badges,
  };
}
