import React, { createContext, useContext, useEffect, useMemo, useState } from 'react';
import {
  AppEntity,
  AppLimitEntity,
  AppTransitionEntity,
  AppUsageStat,
  AttentionMetricEntity,
  ConfidenceLevel,
  FeedbackReason,
  FragmentationSummary,
  HabitLoopEntity,
  OpeningBehaviourSummary,
  PeriodReportSummary,
  RepeatedSequenceStat,
  UpdateInfo,
  UsageSessionEntity,
  UserFeedbackEntity,
  UserSettingsEntity,
  WellnessRewardSummary,
  localEpochDay,
  suggestDefaultCategory,
} from '../domain/models';
import { buildSessionsAndTransitions } from '../domain/sessionReconstructor';
import {
  analyzeAttentionCapacity,
  analyzeFragmentation,
  analyzeOpeningBehaviour,
  buildDangerHeatmap,
  buildPeriodReport,
  computeAppStats,
  computeConfidence,
  computeDailyMetric,
  computeWellnessRewards,
  detectHabitLoops,
  detectRepeatedSequences,
} from '../domain/attentionAnalyzer';
import { checkForGitHubUpdate } from './updateManager';

const STORAGE_KEY = 'zaviro_ios_room_db_v1';

const DEFAULT_APPS: AppEntity[] = [
  { packageName: 'com.apple.mobilenotes', appName: 'Apple Notes', category: 'FOCUS', isTracked: true },
  { packageName: 'notion.id', appName: 'Notion', category: 'FOCUS', isTracked: true },
  { packageName: 'com.google.android.apps.docs', appName: 'Google Docs', category: 'FOCUS', isTracked: true },
  { packageName: 'com.google.android.apps.classroom', appName: 'Classroom', category: 'FOCUS', isTracked: true },
  { packageName: 'com.amazon.kindle', appName: 'Kindle', category: 'FOCUS', isTracked: true },
  { packageName: 'com.apple.mobilephone', appName: 'Phone', category: 'UTILITY', isTracked: true },
  { packageName: 'com.apple.Preferences', appName: 'Settings', category: 'UTILITY', isTracked: true },
  { packageName: 'com.apple.Maps', appName: 'Maps', category: 'UTILITY', isTracked: true },
  { packageName: 'com.apple.camera', appName: 'Camera', category: 'UTILITY', isTracked: true },
  { packageName: 'com.apple.mobilesafari', appName: 'Safari', category: 'UTILITY', isTracked: true },
  { packageName: 'net.whatsapp.WhatsApp', appName: 'WhatsApp', category: 'SOCIAL', isTracked: true },
  { packageName: 'com.apple.MobileSMS', appName: 'Messages', category: 'SOCIAL', isTracked: true },
  { packageName: 'ph.telegra.Telegraph', appName: 'Telegram', category: 'SOCIAL', isTracked: true },
  { packageName: 'com.google.Gmail', appName: 'Gmail', category: 'SOCIAL', isTracked: true },
  { packageName: 'com.burbn.instagram', appName: 'Instagram', category: 'DISTRACTING', isTracked: true },
  { packageName: 'com.google.ios.youtube', appName: 'YouTube', category: 'DISTRACTING', isTracked: true },
  { packageName: 'com.zhiliaoapp.musically', appName: 'TikTok', category: 'DISTRACTING', isTracked: true },
  { packageName: 'com.reddit.Reddit', appName: 'Reddit', category: 'DISTRACTING', isTracked: true },
  { packageName: 'com.atebits.Tweetie2', appName: 'X', category: 'DISTRACTING', isTracked: true },
];

const DEFAULT_SETTINGS: UserSettingsEntity = {
  id: 1,
  focusHoursStart: 9,
  focusHoursEnd: 18,
  monitoringEnabled: true,
  dailyInsightsEnabled: true,
  distractionWarningsEnabled: true,
  quietHoursStart: 22,
  quietHoursEnd: 7,
  onboardingCompleted: false,
  lastSyncMs: 0,
};

interface PersistedState {
  apps: AppEntity[];
  sessions: UsageSessionEntity[];
  transitions: AppTransitionEntity[];
  metrics: AttentionMetricEntity[];
  habitLoops: HabitLoopEntity[];
  feedback: UserFeedbackEntity[];
  limits: AppLimitEntity[];
  settings: UserSettingsEntity;
}

function loadPersisted(): PersistedState {
  try {
    const raw = localStorage.getItem(STORAGE_KEY);
    if (raw) {
      const parsed = JSON.parse(raw) as Partial<PersistedState>;
      return {
        apps: parsed.apps?.length ? parsed.apps : DEFAULT_APPS,
        sessions: parsed.sessions ?? [],
        transitions: parsed.transitions ?? [],
        metrics: parsed.metrics ?? [],
        habitLoops: parsed.habitLoops ?? [],
        feedback: parsed.feedback ?? [],
        limits: parsed.limits ?? [],
        settings: { ...DEFAULT_SETTINGS, ...(parsed.settings ?? {}) },
      };
    }
  } catch {
    // ignore storage errors
  }
  return {
    apps: DEFAULT_APPS,
    sessions: [],
    transitions: [],
    metrics: [],
    habitLoops: [],
    feedback: [],
    limits: [],
    settings: DEFAULT_SETTINGS,
  };
}

export interface OngoingSession {
  packageName: string;
  startTime: number;
  wasUnlockAssociated: boolean;
}

interface PulseContextValue {
  db: PersistedState;
  appMap: Map<string, AppEntity>;
  todayDay: number;
  todaySessions: UsageSessionEntity[];
  yesterdaySessions: UsageSessionEntity[];
  weekSessions: UsageSessionEntity[];
  monthSessions: UsageSessionEntity[];
  todayMetric: AttentionMetricEntity | null;
  confidence: { level: ConfidenceLevel; coverage: number };
  todayAppStats: AppUsageStat[];
  yesterdayAppTotals: Map<string, number>;
  openingSummary: OpeningBehaviourSummary;
  fragmentation: FragmentationSummary;
  capacitySummary: ReturnType<typeof analyzeAttentionCapacity>;
  repeatedSequences: RepeatedSequenceStat[];
  dangerHeatmap: ReturnType<typeof buildDangerHeatmap>;
  weeklyReport: PeriodReportSummary;
  monthlyReport: PeriodReportSummary;
  wellnessRewards: WellnessRewardSummary;
  ongoingSession: OngoingSession | null;
  availableUpdate: UpdateInfo | null;
  updateDismissed: boolean;
  notificationPermission: NotificationPermission | 'unsupported';
  requestNotificationPermission: () => Promise<NotificationPermission | 'unsupported'>;
  saveApps: (apps: AppEntity[]) => void;
  addCustomApp: (appName: string, category?: AppEntity['category']) => void;
  completeOnboarding: (startHr: number, endHr: number, insights: boolean, warnings: boolean) => void;
  resetOnboarding: () => void;
  setMonitoringEnabled: (enabled: boolean) => void;
  saveRoutineConfig: (startHr: number, endHr: number, insights: boolean, warnings: boolean) => void;
  saveLimit: (limit: AppLimitEntity) => void;
  deleteLimit: (packageName: string) => void;
  submitFeedback: (packageName: string, reason: FeedbackReason) => void;
  startLiveSession: (packageName: string, wasUnlockAssociated: boolean) => void;
  stopLiveSession: () => void;
  recordManualSession: (packageName: string, durationMinutes: number, startTimeMs?: number, wasUnlockAssociated?: boolean) => void;
  importCsv: (csvText: string) => number;
  exportLocalDataCsv: () => string;
  refreshUsage: () => void;
  deleteHistoricalData: () => void;
  resetAllSettingsAndData: () => void;
  checkForUpdates: (silent?: boolean) => Promise<UpdateInfo | null>;
  dismissUpdateBanner: () => void;
}

const PulseContext = createContext<PulseContextValue | null>(null);

const SENT_ALERTS_KEY = 'zaviro_ios_sent_alerts_v1';

function sendLocalNotification(key: string, title: string, body: string, enabled: boolean) {
  if (!enabled) return;
  const today = localEpochDay();
  const fullKey = `${today}:${key}`;
  try {
    const sent: string[] = JSON.parse(localStorage.getItem(SENT_ALERTS_KEY) || '[]');
    if (sent.includes(fullKey)) return;
    sent.push(fullKey);
    localStorage.setItem(SENT_ALERTS_KEY, JSON.stringify(sent.slice(-50)));
  } catch {
    // ignore
  }
  if ('Notification' in window && Notification.permission === 'granted') {
    new Notification(title, { body, icon: '/icons/icon-192.png' });
  }
}

export const PulseProvider: React.FC<{ children: React.ReactNode }> = ({ children }) => {
  const [db, setDb] = useState<PersistedState>(() => loadPersisted());
  const [ongoingSession, setOngoingSession] = useState<OngoingSession | null>(null);
  const [availableUpdate, setAvailableUpdate] = useState<UpdateInfo | null>(null);
  const [updateDismissed, setUpdateDismissed] = useState(false);
  const [notificationPermission, setNotificationPermission] = useState<NotificationPermission | 'unsupported'>(() =>
    'Notification' in window ? Notification.permission : 'unsupported'
  );

  useEffect(() => {
    try {
      localStorage.setItem(STORAGE_KEY, JSON.stringify(db));
    } catch {
      // ignore quota errors
    }
  }, [db]);

  // Live timer check for ongoing session smart alerts (every 15s)
  useEffect(() => {
    if (!ongoingSession || !db.settings.monitoringEnabled) return;
    const id = setInterval(() => {
      const ongoingMins = Math.floor((Date.now() - ongoingSession.startTime) / 60_000);
      const app = db.apps.find((a) => a.packageName === ongoingSession.packageName);
      if (!app) return;
      const hr = new Date().getHours();
      const warnings = db.settings.distractionWarningsEnabled;

      if (app.category === 'FOCUS' && ongoingMins >= 30) {
        sendLocalNotification(
          `focus_${app.packageName}`,
          `30 mins deep in ${app.appName} 🔥`,
          `Wow, you are doing great! One more hour like this and you're good to go!`,
          warnings
        );
      } else if (app.category !== 'FOCUS' && ongoingMins >= 20 && ongoingMins < 40) {
        sendLocalNotification(
          `nonfocus20_${app.packageName}`,
          `20 mins on ${app.appName} already 👀`,
          `Are you doing something productive, or just scrolling into another dimension?`,
          warnings
        );
      } else if (app.category === 'DISTRACTING' && ongoingMins >= 40) {
        sendLocalNotification(
          `dist40_${app.packageName}`,
          `Still on ${app.appName}? 😅`,
          `40+ mins straight! Blink twice if you forgot why you even opened ${app.appName}.`,
          warnings
        );
      }
      if (app.category === 'DISTRACTING' && (hr >= 23 || hr < 4) && ongoingMins >= 5) {
        sendLocalNotification(
          `midnight_${app.packageName}`,
          `Midnight ${app.appName} check 🌙`,
          `Even your phone battery wants to sleep right now. Put me down, legend.`,
          warnings
        );
      }
      if (app.category === 'DISTRACTING' && hr >= 5 && hr <= 7 && ongoingMins >= 3) {
        sendLocalNotification(
          `morning_${app.packageName}`,
          `Morning, straight to ${app.appName}? ☀️`,
          `The day just started! Give your brain 15 screen-free minutes before scrolling.`,
          warnings
        );
      }
    }, 15_000);
    return () => clearInterval(id);
  }, [ongoingSession, db.apps, db.settings.monitoringEnabled, db.settings.distractionWarningsEnabled]);

  useEffect(() => {
    checkForGitHubUpdate().then((u) => {
      if (u) setAvailableUpdate(u);
    });
  }, []);

  const appMap = useMemo(() => {
    const m = new Map<string, AppEntity>();
    for (const a of db.apps) m.set(a.packageName, a);
    return m;
  }, [db.apps]);

  const todayDay = localEpochDay();

  const todaySessions = useMemo(
    () => db.sessions.filter((s) => s.sessionDate === todayDay),
    [db.sessions, todayDay]
  );

  const yesterdaySessions = useMemo(
    () => db.sessions.filter((s) => s.sessionDate === todayDay - 1),
    [db.sessions, todayDay]
  );

  const weekSessions = useMemo(
    () => db.sessions.filter((s) => s.sessionDate >= todayDay - 6 && s.sessionDate <= todayDay),
    [db.sessions, todayDay]
  );

  const monthSessions = useMemo(
    () => db.sessions.filter((s) => s.sessionDate >= todayDay - 29 && s.sessionDate <= todayDay),
    [db.sessions, todayDay]
  );

  const todayTransitions = useMemo(() => {
    const startOfDay = new Date();
    startOfDay.setHours(0, 0, 0, 0);
    return db.transitions.filter((t) => t.timestamp >= startOfDay.getTime());
  }, [db.transitions]);

  const weekTransitions = useMemo(() => {
    const cutoff = Date.now() - 7 * 86_400_000;
    return db.transitions.filter((t) => t.timestamp >= cutoff);
  }, [db.transitions]);

  const confidence = useMemo(() => computeConfidence(todaySessions), [todaySessions]);

  const todayMetric = useMemo(() => {
    if (todaySessions.length === 0) return null;
    return computeDailyMetric(todayDay, todaySessions, todayTransitions, appMap);
  }, [todayDay, todaySessions, todayTransitions, appMap]);

  const todayAppStats = useMemo(() => computeAppStats(todaySessions, appMap), [todaySessions, appMap]);

  const yesterdayAppTotals = useMemo(() => {
    const m = new Map<string, number>();
    for (const s of yesterdaySessions) {
      m.set(s.packageName, (m.get(s.packageName) ?? 0) + s.duration);
    }
    return m;
  }, [yesterdaySessions]);

  const openingSummary = useMemo(
    () => analyzeOpeningBehaviour(todaySessions, weekSessions, appMap, todayDay),
    [todaySessions, weekSessions, appMap, todayDay]
  );

  const fragmentation = useMemo(
    () => analyzeFragmentation(weekSessions, weekTransitions, appMap),
    [weekSessions, weekTransitions, appMap]
  );

  const capacitySummary = useMemo(
    () => analyzeAttentionCapacity(weekSessions, appMap, todayDay),
    [weekSessions, appMap, todayDay]
  );

  const repeatedSequences = useMemo(
    () => detectRepeatedSequences(weekSessions, appMap, 2),
    [weekSessions, appMap]
  );

  const dangerHeatmap = useMemo(
    () => buildDangerHeatmap(weekSessions, appMap),
    [weekSessions, appMap]
  );

  const weeklyReport = useMemo(() => {
    const prevWeek = db.sessions.filter(
      (s) => s.sessionDate >= todayDay - 13 && s.sessionDate <= todayDay - 7
    );
    return buildPeriodReport(7, weekSessions, prevWeek, appMap, todayDay);
  }, [db.sessions, weekSessions, appMap, todayDay]);

  const monthlyReport = useMemo(() => {
    const prevMonth = db.sessions.filter(
      (s) => s.sessionDate >= todayDay - 59 && s.sessionDate <= todayDay - 30
    );
    return buildPeriodReport(30, monthSessions, prevMonth, appMap, todayDay);
  }, [db.sessions, monthSessions, appMap, todayDay]);

  const wellnessRewards = useMemo(
    () => computeWellnessRewards(monthSessions, appMap, todayMetric?.attentionScore ?? 0, todayDay),
    [monthSessions, appMap, todayMetric, todayDay]
  );

  const requestNotificationPermission = async (): Promise<NotificationPermission | 'unsupported'> => {
    if (!('Notification' in window)) return 'unsupported';
    const res = await Notification.requestPermission();
    setNotificationPermission(res);
    return res;
  };

  const evaluateNotificationsForState = (nextDb: PersistedState) => {
    if (!nextDb.settings.distractionWarningsEnabled) return;
    const tDay = localEpochDay();
    const tSessions = nextDb.sessions.filter((s) => s.sessionDate === tDay);

    for (const limit of nextDb.limits) {
      if (!limit.enabled) continue;
      const usedMs = tSessions
        .filter((s) => s.packageName === limit.packageName)
        .reduce((a, s) => a + s.duration, 0);
      const usedMins = Math.floor(usedMs / 60_000);
      const threshold = Math.floor((limit.dailyLimitMinutes * limit.warningThresholdPercent) / 100);
      if (usedMins >= threshold) {
        const appName = nextDb.apps.find((a) => a.packageName === limit.packageName)?.appName ?? limit.packageName;
        sendLocalNotification(
          `limit_${limit.packageName}`,
          'zaviro Limit Alert',
          `You have used ${appName} for ${usedMins}m (${limit.warningThresholdPercent}% of your ${limit.dailyLimitMinutes}m daily limit).`,
          true
        );
      }
    }

    const hr = new Date().getHours();
    const distMinsToday = Math.floor(
      tSessions
        .filter((s) => (nextDb.apps.find((a) => a.packageName === s.packageName)?.category ?? 'UTILITY') === 'DISTRACTING')
        .reduce((a, s) => a + s.duration, 0) / 60_000
    );
    if (hr >= 18 && tSessions.length >= 5 && distMinsToday < 30) {
      sendLocalNotification(
        'evening_praise',
        `Only ${distMinsToday}m of distractions today ⭐`,
        `Look at you being all disciplined today. Pure main-character energy!`,
        true
      );
    }
  };

  const ingestRawSessions = (
    inputs: Array<{ packageName: string; startTime: number; endTime: number; wasUnlockAssociated: boolean }>
  ) => {
    setDb((prev) => {
      const m = new Map(prev.apps.map((a) => [a.packageName, a]));
      const nextSid = (prev.sessions.reduce((mx, s) => Math.max(mx, s.id), 0) || 0) + 1;
      const nextTid = (prev.transitions.reduce((mx, t) => Math.max(mx, t.id), 0) || 0) + 1;
      const { sessions: newS, transitions: newT } = buildSessionsAndTransitions(
        inputs,
        m,
        prev.sessions,
        nextSid,
        nextTid
      );

      const cutoffDay = localEpochDay() - 30;
      const allSessions = [...prev.sessions, ...newS].filter((s) => s.sessionDate >= cutoffDay);
      const cutoffMs = Date.now() - 30 * 86_400_000;
      const allTransitions = [...prev.transitions, ...newT].filter((t) => t.timestamp >= cutoffMs);

      const nextDb: PersistedState = {
        ...prev,
        sessions: allSessions,
        transitions: allTransitions,
        habitLoops: detectHabitLoops(allTransitions.filter((t) => t.timestamp >= Date.now() - 7 * 86_400_000)),
        settings: { ...prev.settings, lastSyncMs: Date.now() },
      };
      evaluateNotificationsForState(nextDb);
      return nextDb;
    });
  };

  const saveApps = (apps: AppEntity[]) => {
    setDb((prev) => ({ ...prev, apps }));
  };

  const addCustomApp = (appName: string, category?: AppEntity['category']) => {
    const clean = appName.trim();
    if (!clean) return;
    const pkg = 'ios.custom.' + clean.toLowerCase().replace(/[^a-z0-9]+/g, '.');
    setDb((prev) => {
      if (prev.apps.some((a) => a.packageName === pkg)) return prev;
      return {
        ...prev,
        apps: [
          {
            packageName: pkg,
            appName: clean,
            category: category ?? suggestDefaultCategory(pkg, clean),
            isTracked: true,
          },
          ...prev.apps,
        ],
      };
    });
  };

  const completeOnboarding = (startHr: number, endHr: number, insights: boolean, warnings: boolean) => {
    setDb((prev) => ({
      ...prev,
      settings: {
        ...prev.settings,
        focusHoursStart: startHr,
        focusHoursEnd: endHr,
        dailyInsightsEnabled: insights,
        distractionWarningsEnabled: warnings,
        onboardingCompleted: true,
        lastSyncMs: Date.now(),
      },
    }));
  };

  const resetOnboarding = () => {
    setDb((prev) => ({
      ...prev,
      settings: { ...prev.settings, onboardingCompleted: false },
    }));
  };

  const setMonitoringEnabled = (enabled: boolean) => {
    setDb((prev) => ({
      ...prev,
      settings: { ...prev.settings, monitoringEnabled: enabled },
    }));
  };

  const saveRoutineConfig = (startHr: number, endHr: number, insights: boolean, warnings: boolean) => {
    setDb((prev) => ({
      ...prev,
      settings: {
        ...prev.settings,
        focusHoursStart: startHr,
        focusHoursEnd: endHr,
        dailyInsightsEnabled: insights,
        distractionWarningsEnabled: warnings,
      },
    }));
  };

  const saveLimit = (limit: AppLimitEntity) => {
    setDb((prev) => ({
      ...prev,
      limits: [...prev.limits.filter((l) => l.packageName !== limit.packageName), limit],
    }));
  };

  const deleteLimit = (packageName: string) => {
    setDb((prev) => ({
      ...prev,
      limits: prev.limits.filter((l) => l.packageName !== packageName),
    }));
  };

  const submitFeedback = (packageName: string, reason: FeedbackReason) => {
    setDb((prev) => ({
      ...prev,
      feedback: [
        ...prev.feedback,
        {
          id: (prev.feedback.reduce((m, f) => Math.max(m, f.id), 0) || 0) + 1,
          packageName,
          timestamp: Date.now(),
          feedbackType: reason,
        },
      ],
    }));
  };

  const startLiveSession = (packageName: string, wasUnlockAssociated: boolean) => {
    if (ongoingSession) {
      const end = Date.now();
      if (end - ongoingSession.startTime >= 1_000) {
        ingestRawSessions([{ ...ongoingSession, endTime: end }]);
      }
    }
    setOngoingSession({ packageName, startTime: Date.now(), wasUnlockAssociated });
  };

  const stopLiveSession = () => {
    if (!ongoingSession) return;
    const end = Date.now();
    if (end - ongoingSession.startTime >= 1_000) {
      ingestRawSessions([{ ...ongoingSession, endTime: end }]);
    }
    setOngoingSession(null);
  };

  const recordManualSession = (
    packageName: string,
    durationMinutes: number,
    startTimeMs?: number,
    wasUnlockAssociated = false
  ) => {
    const durMs = Math.max(1_000, Math.round(durationMinutes * 60_000));
    const end = startTimeMs ? startTimeMs + durMs : Date.now();
    const start = end - durMs;
    ingestRawSessions([{ packageName, startTime: start, endTime: end, wasUnlockAssociated }]);
  };

  const importCsv = (csvText: string): number => {
    const lines = csvText.split(/\r?\n/).filter((l) => l.trim().length > 0);
    if (lines.length <= 1) return 0;
    const rawInputs: Array<{ packageName: string; startTime: number; endTime: number; wasUnlockAssociated: boolean }> = [];
    const newApps = new Map(db.apps.map((a) => [a.packageName, a]));

    for (let i = 1; i < lines.length; i++) {
      const cols = lines[i].split(',');
      if (cols.length < 8) continue;
      const pkg = cols[1].trim();
      const name = cols[2].trim().replace(/^"|"$/g, '');
      const cat = cols[3].trim() as AppEntity['category'];
      const startTime = Number(cols[4]);
      const endTime = Number(cols[5]);
      const unlock = cols[7].trim().toLowerCase() === 'true';
      if (!pkg || !Number.isFinite(startTime) || !Number.isFinite(endTime)) continue;
      if (!newApps.has(pkg)) {
        newApps.set(pkg, {
          packageName: pkg,
          appName: name || pkg,
          category: ['FOCUS', 'UTILITY', 'SOCIAL', 'DISTRACTING'].includes(cat) ? cat : suggestDefaultCategory(pkg, name),
          isTracked: true,
        });
      }
      rawInputs.push({ packageName: pkg, startTime, endTime, wasUnlockAssociated: unlock });
    }
    setDb((prev) => ({ ...prev, apps: [...newApps.values()] }));
    ingestRawSessions(rawInputs);
    return rawInputs.length;
  };

  const exportLocalDataCsv = (): string => {
    const end = localEpochDay();
    const start = end - 30;
    const rows = [
      'DateEpochDay,PackageName,AppName,Category,StartTimeMs,EndTimeMs,DurationMs,UnlockAssociated',
    ];
    for (const s of db.sessions) {
      if (s.sessionDate < start || s.sessionDate > end) continue;
      const app = appMap.get(s.packageName);
      const safeName = (app?.appName ?? s.packageName).replace(/,/g, ' ');
      rows.push(
        `${s.sessionDate},${s.packageName},${safeName},${app?.category ?? 'UTILITY'},${s.startTime},${s.endTime},${s.duration},${s.wasUnlockAssociated}`
      );
    }
    return rows.join('\n');
  };

  const refreshUsage = () => {
    setDb((prev) => ({
      ...prev,
      settings: { ...prev.settings, lastSyncMs: Date.now() },
    }));
  };

  const deleteHistoricalData = () => {
    setOngoingSession(null);
    setDb((prev) => ({
      ...prev,
      sessions: [],
      transitions: [],
      metrics: [],
      habitLoops: [],
      feedback: [],
    }));
  };

  const resetAllSettingsAndData = () => {
    setOngoingSession(null);
    setDb({
      apps: DEFAULT_APPS,
      sessions: [],
      transitions: [],
      metrics: [],
      habitLoops: [],
      feedback: [],
      limits: [],
      settings: DEFAULT_SETTINGS,
    });
  };

  const checkForUpdates = async (silent = true) => {
    const info = await checkForGitHubUpdate();
    if (info) {
      setAvailableUpdate(info);
      setUpdateDismissed(false);
    } else if (!silent) {
      setAvailableUpdate(null);
    }
    return info;
  };

  const dismissUpdateBanner = () => setUpdateDismissed(true);

  return (
    <PulseContext.Provider
      value={{
        db,
        appMap,
        todayDay,
        todaySessions,
        yesterdaySessions,
        weekSessions,
        monthSessions,
        todayMetric,
        confidence,
        todayAppStats,
        yesterdayAppTotals,
        openingSummary,
        fragmentation,
        capacitySummary,
        repeatedSequences,
        dangerHeatmap,
        weeklyReport,
        monthlyReport,
        wellnessRewards,
        ongoingSession,
        availableUpdate,
        updateDismissed,
        notificationPermission,
        requestNotificationPermission,
        saveApps,
        addCustomApp,
        completeOnboarding,
        resetOnboarding,
        setMonitoringEnabled,
        saveRoutineConfig,
        saveLimit,
        deleteLimit,
        submitFeedback,
        startLiveSession,
        stopLiveSession,
        recordManualSession,
        importCsv,
        exportLocalDataCsv,
        refreshUsage,
        deleteHistoricalData,
        resetAllSettingsAndData,
        checkForUpdates,
        dismissUpdateBanner,
      }}
    >
      {children}
    </PulseContext.Provider>
  );
};

export function usePulse() {
  const ctx = useContext(PulseContext);
  if (!ctx) throw new Error('usePulse must be used inside PulseProvider');
  return ctx;
}
