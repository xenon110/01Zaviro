export type AppCategory = 'FOCUS' | 'UTILITY' | 'SOCIAL' | 'DISTRACTING';

export const APP_CATEGORIES: AppCategory[] = ['FOCUS', 'UTILITY', 'SOCIAL', 'DISTRACTING'];

export const CATEGORY_LABELS: Record<AppCategory, string> = {
  FOCUS: 'Productive',
  UTILITY: 'Normal',
  SOCIAL: 'Social',
  DISTRACTING: 'Distraction',
};

export const CATEGORY_COLORS: Record<AppCategory, string> = {
  FOCUS: '#16A34A',
  UTILITY: '#0F766E',
  SOCIAL: '#D97706',
  DISTRACTING: '#EA580C',
};

export type TransitionType =
  | 'UNLOCK_TO_DISTRACTION'
  | 'FOCUS_TO_DISTRACTION'
  | 'REPEATED_SWITCH'
  | 'SHORT_SESSION'
  | 'NORMAL';

export const TRANSITION_LABELS: Record<TransitionType, string> = {
  UNLOCK_TO_DISTRACTION: 'Unlock-associated opening',
  FOCUS_TO_DISTRACTION: 'Focus-to-distraction transition',
  REPEATED_SWITCH: 'Repeated app switching',
  SHORT_SESSION: 'Repeated short-session behaviour',
  NORMAL: 'Normal transition',
};

export type FeedbackReason =
  | 'NEEDED_IT'
  | 'TAKING_BREAK'
  | 'HABIT'
  | 'AVOIDING_TASK'
  | 'OTHER';

export const FEEDBACK_LABELS: Record<FeedbackReason, string> = {
  NEEDED_IT: 'Needed it',
  TAKING_BREAK: 'Taking a break',
  HABIT: 'Habit',
  AVOIDING_TASK: 'Avoiding another task',
  OTHER: 'Other',
};

export type ConfidenceLevel = 'INSUFFICIENT' | 'LOW' | 'MODERATE' | 'HIGH';

export const CONFIDENCE_LABELS: Record<ConfidenceLevel, string> = {
  INSUFFICIENT: 'Insufficient data',
  LOW: 'Low confidence',
  MODERATE: 'Moderate confidence',
  HIGH: 'High confidence',
};

export interface AppEntity {
  packageName: string;
  appName: string;
  category: AppCategory;
  isTracked: boolean;
  iconRef?: string | null;
}

export interface UsageSessionEntity {
  id: number;
  packageName: string;
  startTime: number;
  endTime: number;
  duration: number;
  sessionDate: number; // local epochDay
  previousPackage?: string | null;
  nextPackage?: string | null;
  sequenceId: number;
  wasUnlockAssociated: boolean;
}

export interface AppTransitionEntity {
  id: number;
  previousPackage: string;
  currentPackage: string;
  timestamp: number;
  transitionType: TransitionType;
}

export interface AttentionMetricEntity {
  date: number; // local epochDay
  attentionScore: number;
  focusDepth: number;
  attentionSpan: number;
  reflexShield: number;
  switchingTax: number;
  recoveryAbility: number;
  dataCoverage: number;
}

export interface HabitLoopEntity {
  id: number;
  sequence: string;
  occurrenceCount: number;
  firstDetected: number;
  lastDetected: number;
  confidence: number;
  dismissed: boolean;
}

export interface UserFeedbackEntity {
  id: number;
  packageName: string;
  timestamp: number;
  feedbackType: FeedbackReason;
}

export interface AppLimitEntity {
  packageName: string;
  dailyLimitMinutes: number;
  warningThresholdPercent: number;
  enabled: boolean;
}

export interface UserSettingsEntity {
  id: number;
  focusHoursStart: number;
  focusHoursEnd: number;
  monitoringEnabled: boolean;
  dailyInsightsEnabled: boolean;
  distractionWarningsEnabled: boolean;
  quietHoursStart: number;
  quietHoursEnd: number;
  onboardingCompleted: boolean;
  lastSyncMs: number;
}

export interface TransitionPairStat {
  previousPackage: string;
  previousAppName: string;
  currentPackage: string;
  currentAppName: string;
  count: number;
  probabilityPercent: number;
}

export interface FragmentationSummary {
  switchCount: number;
  shortSessionCount: number;
  avgMinutesBetweenSwitches: number;
  focusInterruptionsByDistracting: number;
  focusInterruptionsByUtility: number;
  interruptedFocusPercent: number;
  mostCommonInterruptingApp: string | null;
  topTransitions: TransitionPairStat[];
}

export interface AttentionCapacitySummary {
  medianUninterruptedFocusMinutes: number;
  longestUninterruptedFocusMinutes: number;
  consistencyPercent: number;
  focusInterruptionCount: number;
  avgRecoveryMinutes: number;
  sevenDayFocusMinutes: Array<{ label: string; minutes: number }>;
}

export interface RadarProfile {
  focusDepth: number;
  attentionSpan: number;
  reflexShield: number;
  switchingTax: number;
  recoveryAbility: number;
}

export interface AppUsageStat {
  packageName: string;
  appName: string;
  category: AppCategory;
  totalDurationMillis: number;
  sessionCount: number;
  medianDurationMillis: number;
  longestDurationMillis: number;
  averageDurationMillis: number;
  precedingAppName: string | null;
  followingAppName: string | null;
  typicalHour: number | null;
}

export interface RepeatedSequenceStat {
  packageNames: string[];
  appNames: string[];
  count: number;
  peakWindowLabel: string;
}

export interface AppOpeningStat {
  packageName: string;
  appName: string;
  category: AppCategory;
  openings: number;
  totalDurationMillis: number;
  averageDurationMillis: number;
  shortSessionCount: number;
  repeatedOpeningsCount: number;
  avgMinutesBetweenOpenings: number;
  peakTwoHourStart: number | null;
  peakTwoHourCount: number;
}

export interface OpeningBehaviourSummary {
  totalOpenings: number;
  avgMinutesBetweenOpenings: number;
  hourlyOpenings: number[];
  sevenDayDailyOpenings: Array<{ label: string; count: number }>;
  appStats: AppOpeningStat[];
  firstOpenedApp: { name: string; timestamp: number } | null;
  lastOpenedApp: { name: string; timestamp: number } | null;
}

export interface PeriodReportSummary {
  totalScreenTimeMillis: number;
  totalOpenings: number;
  totalSessions: number;
  avgSessionMillis: number;
  longestSessionMillis: number;
  mostOpenedApp: AppUsageStat | null;
  mostTimeApp: AppUsageStat | null;
  mostActiveHour: number | null;
  mostActiveDayLabel: string | null;
  screenTimeDeltaPct: number | null;
  openingsDeltaPct: number | null;
  dailyUsageTrend: Array<{ label: string; minutes: number }>;
  appComparisons: AppUsageStat[];
}

export interface RewardBadge {
  id: string;
  title: string;
  description: string;
  unlocked: boolean;
}

export interface WellnessRewardSummary {
  todayPoints: number;
  currentStreakDays: number;
  totalStarsEarned: number;
  recreationalMinutesToday: number;
  recreationalTargetMinutes: number;
  lateNightDistractingMinutesToday: number;
  benchmarkStatusLabel: string;
  guidelineTip: string;
  badges: RewardBadge[];
}

export interface UpdateInfo {
  versionName: string;
  releaseNotes: string;
  apkDownloadUrl: string;
}

export const localEpochDay = (ms = Date.now()): number => {
  const d = new Date(ms);
  const utcMidnight = Date.UTC(d.getFullYear(), d.getMonth(), d.getDate());
  return Math.floor(utcMidnight / 86_400_000);
};

export const epochDayToDate = (epochDay: number): Date => {
  const utc = new Date(epochDay * 86_400_000);
  return new Date(utc.getUTCFullYear(), utc.getUTCMonth(), utc.getUTCDate());
};

export const formatDurationShort = (millis: number): string => {
  if (millis <= 0) return '0m';
  const totalSec = Math.floor(millis / 1000);
  if (totalSec < 60) return `${totalSec}s`;
  const totalMin = Math.floor(totalSec / 60);
  const hrs = Math.floor(totalMin / 60);
  const mins = totalMin % 60;
  if (hrs > 0) return mins > 0 ? `${hrs}h ${mins}m` : `${hrs}h`;
  return `${mins}m`;
};

export const formatClockTime = (millis: number): string => {
  return new Date(millis).toLocaleTimeString([], { hour: 'numeric', minute: '2-digit' });
};

export const formatHourCompact = (hr: number): string => {
  const h = ((hr % 24) + 24) % 24;
  if (h === 0) return '12 AM';
  if (h < 12) return `${h} AM`;
  if (h === 12) return '12 PM';
  return `${h - 12} PM`;
};

export const suggestDefaultCategory = (pkg: string, label: string): AppCategory => {
  const s = `${pkg} ${label}`.toLowerCase();
  if (/(instagram|tiktok|youtube|netflix|twitch|reddit|snapchat|shorts|reels|game|roblox|pubg|bgmi|freefire|clash|pinterest)/.test(s)) {
    return 'DISTRACTING';
  }
  if (/(whatsapp|telegram|messages|messenger|gmail|mail|discord|slack|signal|x\.com|twitter|facebook|linkedin)/.test(s)) {
    return 'SOCIAL';
  }
  if (/(docs|notes|notion|obsidian|classroom|kindle|anki|duolingo|vscode|code|github|sheets|slides|calendar|study|coursera|udemy)/.test(s)) {
    return 'FOCUS';
  }
  return 'UTILITY';
};
