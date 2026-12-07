import React, { useEffect, useState } from 'react';
import { ArrowRight, Info, Play, Plus, RefreshCw, Square, Star } from 'lucide-react';
import {
  ActivityTimeline24h,
  AppIconAvatar,
  PulseCard,
  ZaviroBrandLogo,
  categoryColor,
} from '../../components/PulseComponents';
import { usePulse } from '../../data/pulseStore';
import { formatDurationShort } from '../../domain/models';

export const TodayScreen: React.FC<{
  onNavigateToApps: () => void;
  onNavigateToManageApps: () => void;
  onNavigateToAppDetail: (pkg: string) => void;
  onNavigateToTab: (tab: 'opening' | 'patterns' | 'reports') => void;
}> = ({
  onNavigateToApps,
  onNavigateToManageApps,
  onNavigateToAppDetail,
  onNavigateToTab,
}) => {
  const {
    db,
    appMap,
    todaySessions,
    todayMetric,
    confidence,
    todayAppStats,
    yesterdayAppTotals,
    wellnessRewards,
    ongoingSession,
    availableUpdate,
    updateDismissed,
    refreshUsage,
    dismissUpdateBanner,
    startLiveSession,
    stopLiveSession,
    recordManualSession,
  } = usePulse();

  const [showScoreInfo, setShowScoreInfo] = useState(false);
  const [showRecordModal, setShowRecordModal] = useState(false);
  const [recPkg, setRecPkg] = useState(() => db.apps[0]?.packageName ?? '');
  const [recMins, setRecMins] = useState(15);
  const [recUnlock, setRecUnlock] = useState(false);
  const [liveElapsed, setLiveElapsed] = useState(0);

  useEffect(() => {
    if (!ongoingSession) {
      setLiveElapsed(0);
      return;
    }
    const id = setInterval(() => {
      setLiveElapsed(Math.floor((Date.now() - ongoingSession.startTime) / 1000));
    }, 1000);
    return () => clearInterval(id);
  }, [ongoingSession]);

  const totalMs = todaySessions.reduce((a, s) => a + s.duration, 0);
  const openings = todaySessions.length;
  const avgMs = openings ? Math.round(totalMs / openings) : 0;
  const longestMs = openings ? Math.max(...todaySessions.map((s) => s.duration)) : 0;
  const appsUsedCount = new Set(todaySessions.map((s) => s.packageName)).size;

  let focusMs = 0;
  let normalMs = 0;
  let socialMs = 0;
  let distractMs = 0;
  for (const s of todaySessions) {
    const c = appMap.get(s.packageName)?.category ?? 'UTILITY';
    if (c === 'FOCUS') focusMs += s.duration;
    else if (c === 'SOCIAL') socialMs += s.duration;
    else if (c === 'DISTRACTING') distractMs += s.duration;
    else normalMs += s.duration;
  }
  const splitDenom = Math.max(1, totalMs);

  const score = todayMetric?.attentionScore ?? null;
  const isCalibrating = confidence.level === 'INSUFFICIENT' || score === null;
  const statusLabel = isCalibrating
    ? 'Calibrating'
    : score >= 75
    ? 'Strong focus'
    : score >= 50
    ? 'Balanced'
    : 'Fragmented';
  const statusColor = isCalibrating
    ? 'var(--pulse-text-secondary)'
    : score >= 75
    ? '#16A34A'
    : score >= 50
    ? '#22C55E'
    : '#EA580C';

  const ringRadius = 46;
  const ringCirc = 2 * Math.PI * ringRadius;
  const ringOffset = ringCirc * (1 - (score ?? 0) / 100);

  const dateText = new Date().toLocaleDateString(undefined, {
    weekday: 'short',
    day: 'numeric',
    month: 'short',
  });

  const ongoingApp = ongoingSession ? appMap.get(ongoingSession.packageName) : null;

  return (
    <div className="screen-scroll">
      {/* Header */}
      <div style={{ display: 'flex', alignItems: 'center', justifyContent: 'space-between', gap: 8 }}>
        <div style={{ display: 'flex', alignItems: 'center', gap: 10 }}>
          <div
            style={{
              width: 34,
              height: 34,
              borderRadius: 10,
              background: '#B04424',
              display: 'flex',
              alignItems: 'center',
              justifyContent: 'center',
            }}
          >
            <ZaviroBrandLogo color="#FAF6EE" size={18} />
          </div>
          <div>
            <div style={{ fontSize: 17, fontWeight: 800, color: '#F97316', lineHeight: 1.1 }}>zaviro</div>
            <div className="t-body-small" style={{ color: 'var(--pulse-text-secondary)' }}>{dateText}</div>
          </div>
        </div>

        <div style={{ display: 'flex', alignItems: 'center', gap: 6 }}>
          <span
            style={{
              padding: '4px 9px',
              borderRadius: 999,
              background: 'rgba(34, 197, 94, 0.14)',
              color: '#22C55E',
              fontSize: 11.5,
              fontWeight: 700,
            }}
          >
            {wellnessRewards.todayPoints} pts
          </span>
          <span
            style={{
              padding: '4px 9px',
              borderRadius: 999,
              background: 'rgba(234, 88, 12, 0.15)',
              color: '#EA580C',
              fontSize: 11.5,
              fontWeight: 700,
              display: 'inline-flex',
              alignItems: 'center',
              gap: 3,
            }}
          >
            <Star size={12} fill="#EA580C" /> {wellnessRewards.totalStarsEarned}
          </span>
          <button
            onClick={refreshUsage}
            aria-label="Refresh"
            style={{
              width: 32,
              height: 32,
              borderRadius: '50%',
              background: 'var(--pulse-surface)',
              border: '1px solid var(--pulse-border)',
              color: 'var(--pulse-text-primary)',
              display: 'flex',
              alignItems: 'center',
              justifyContent: 'center',
              cursor: 'pointer',
            }}
          >
            <RefreshCw size={14} />
          </button>
        </div>
      </div>

      <h1 className="t-display-small">Understand your attention.</h1>

      {/* GitHub Update Banner */}
      {availableUpdate && !updateDismissed && (
        <PulseCard style={{ borderColor: 'rgba(34, 197, 94, 0.45)' }}>
          <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: 6 }}>
            <span className="t-title-small" style={{ color: '#22C55E' }}>
              Update available · v{availableUpdate.versionName}
            </span>
            <button
              onClick={dismissUpdateBanner}
              style={{ background: 'none', border: 'none', color: 'var(--pulse-text-secondary)', fontSize: 12, cursor: 'pointer' }}
            >
              Later
            </button>
          </div>
          <p className="t-body-small" style={{ color: 'var(--pulse-text-secondary)', marginBottom: 10 }}>
            {availableUpdate.releaseNotes}
          </p>
          <a
            href={availableUpdate.apkDownloadUrl}
            target="_blank"
            rel="noreferrer"
            className="pulse-primary-btn"
            style={{ textDecoration: 'none', height: 42, fontSize: 13.5 }}
          >
            View Release
          </a>
        </PulseCard>
      )}

      {/* iOS Active Session / Usage Bridge Card */}
      <PulseCard style={{ borderColor: ongoingSession ? 'rgba(34, 197, 94, 0.45)' : 'rgba(234, 88, 12, 0.4)' }}>
        <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', gap: 10 }}>
          <div>
            <div className="t-title-small" style={{ color: ongoingSession ? '#22C55E' : '#EA580C' }}>
              {ongoingSession ? `Tracking: ${ongoingApp?.appName ?? 'App'}` : 'iOS Session Tracker'}
            </div>
            <div className="t-body-small" style={{ color: 'var(--pulse-text-secondary)', marginTop: 2 }}>
              {ongoingSession
                ? `Live elapsed: ${Math.floor(liveElapsed / 60)}m ${liveElapsed % 60}s`
                : 'iOS Safari cannot auto-read other apps. Record or start a live session here.'}
            </div>
          </div>
          {ongoingSession ? (
            <button
              onClick={stopLiveSession}
              style={{
                padding: '8px 12px',
                borderRadius: 10,
                border: 'none',
                background: '#EA580C',
                color: '#FFFFFF',
                fontWeight: 700,
                fontSize: 12.5,
                display: 'flex',
                alignItems: 'center',
                gap: 5,
                cursor: 'pointer',
              }}
            >
              <Square size={12} fill="#FFFFFF" /> Stop
            </button>
          ) : (
            <button
              onClick={() => setShowRecordModal(true)}
              style={{
                padding: '8px 12px',
                borderRadius: 10,
                border: 'none',
                background: '#22C55E',
                color: '#FFFFFF',
                fontWeight: 700,
                fontSize: 12.5,
                display: 'flex',
                alignItems: 'center',
                gap: 5,
                cursor: 'pointer',
                whiteSpace: 'nowrap',
              }}
            >
              <Plus size={14} /> Log / Start
            </button>
          )}
        </div>
      </PulseCard>

      {/* Attention Overview Card */}
      <PulseCard>
        <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: 14 }}>
          <div style={{ display: 'flex', alignItems: 'center', gap: 8 }}>
            <span className="t-title-medium">Attention overview</span>
            <span
              style={{
                padding: '3px 9px',
                borderRadius: 999,
                fontSize: 11,
                fontWeight: 700,
                background: 'var(--pulse-surface-subtle)',
                color: statusColor,
              }}
            >
              {statusLabel}
            </span>
          </div>
          <button
            onClick={() => setShowScoreInfo(true)}
            aria-label="Attention score breakdown"
            style={{ background: 'none', border: 'none', color: 'var(--pulse-text-secondary)', cursor: 'pointer' }}
          >
            <Info size={18} />
          </button>
        </div>

        <div style={{ display: 'flex', alignItems: 'center', gap: 18, marginBottom: 16 }}>
          <div style={{ position: 'relative', width: 108, height: 108, flexShrink: 0 }}>
            <svg width="108" height="108" viewBox="0 0 108 108" style={{ transform: 'rotate(-90deg)' }}>
              <circle cx="54" cy="54" r={ringRadius} fill="none" stroke="var(--pulse-surface-subtle)" strokeWidth="9" />
              <circle
                cx="54"
                cy="54"
                r={ringRadius}
                fill="none"
                stroke={statusColor}
                strokeWidth="9"
                strokeLinecap="round"
                strokeDasharray={ringCirc}
                strokeDashoffset={ringOffset}
              />
            </svg>
            <div
              style={{
                position: 'absolute',
                inset: 0,
                display: 'flex',
                flexDirection: 'column',
                alignItems: 'center',
                justifyContent: 'center',
              }}
            >
              <span style={{ fontSize: 28, fontWeight: 800, lineHeight: 1 }}>
                {score ?? '—'}
              </span>
              <span style={{ fontSize: 10.5, color: 'var(--pulse-text-secondary)', marginTop: 2 }}>
                out of 100
              </span>
            </div>
          </div>

          <div style={{ flex: 1, display: 'flex', flexDirection: 'column', gap: 8 }}>
            <div style={{ display: 'flex', justifyContent: 'space-between', fontSize: 13 }}>
              <span style={{ color: 'var(--pulse-text-secondary)' }}>Total usage</span>
              <strong>{formatDurationShort(totalMs)}</strong>
            </div>
            <div style={{ display: 'flex', justifyContent: 'space-between', fontSize: 13 }}>
              <span style={{ color: 'var(--pulse-text-secondary)' }}>App openings</span>
              <strong>{openings}</strong>
            </div>
            <div style={{ display: 'flex', justifyContent: 'space-between', fontSize: 13 }}>
              <span style={{ color: 'var(--pulse-text-secondary)' }}>Sessions</span>
              <strong>{openings}</strong>
            </div>
          </div>
        </div>

        <div className="t-body-small" style={{ color: 'var(--pulse-text-secondary)', marginBottom: 8 }}>
          Where your attention went
        </div>
        <div style={{ display: 'flex', height: 8, borderRadius: 999, overflow: 'hidden', background: 'var(--pulse-surface-subtle)', gap: 2 }}>
          {focusMs > 0 && <div style={{ width: `${(focusMs / splitDenom) * 100}%`, background: '#16A34A' }} />}
          {normalMs > 0 && <div style={{ width: `${(normalMs / splitDenom) * 100}%`, background: '#22C55E' }} />}
          {socialMs > 0 && <div style={{ width: `${(socialMs / splitDenom) * 100}%`, background: '#D97706' }} />}
          {distractMs > 0 && <div style={{ width: `${(distractMs / splitDenom) * 100}%`, background: '#EA580C' }} />}
        </div>
        <div style={{ display: 'flex', flexWrap: 'wrap', gap: 10, marginTop: 8, fontSize: 11.5, color: 'var(--pulse-text-secondary)' }}>
          <span><i style={{ color: '#16A34A' }}>●</i> Productive</span>
          <span><i style={{ color: '#22C55E' }}>●</i> Normal</span>
          <span><i style={{ color: '#D97706' }}>●</i> Social</span>
          <span><i style={{ color: '#EA580C' }}>●</i> Distraction</span>
        </div>
      </PulseCard>

      {/* 5 Compact Activity Cards */}
      <div style={{ display: 'grid', gridTemplateColumns: 'repeat(3, 1fr)', gap: 10 }}>
        <PulseCard style={{ padding: 14, borderRadius: 16 }} onClick={() => onNavigateToTab('reports')}>
          <div className="t-label-small" style={{ color: 'var(--pulse-text-secondary)' }}>Screen time</div>
          <div className="t-title-medium" style={{ marginTop: 4 }}>{formatDurationShort(totalMs)}</div>
        </PulseCard>
        <PulseCard style={{ padding: 14, borderRadius: 16 }} onClick={() => onNavigateToTab('opening')}>
          <div className="t-label-small" style={{ color: 'var(--pulse-text-secondary)' }}>App openings</div>
          <div className="t-title-medium" style={{ marginTop: 4 }}>{openings}</div>
        </PulseCard>
        <PulseCard style={{ padding: 14, borderRadius: 16 }} onClick={() => onNavigateToTab('patterns')}>
          <div className="t-label-small" style={{ color: 'var(--pulse-text-secondary)' }}>Avg session</div>
          <div className="t-title-medium" style={{ marginTop: 4 }}>{formatDurationShort(avgMs)}</div>
        </PulseCard>
      </div>

      <div style={{ display: 'grid', gridTemplateColumns: '1fr 1fr', gap: 10 }}>
        <PulseCard style={{ padding: 14, borderRadius: 16 }} onClick={() => onNavigateToTab('patterns')}>
          <div className="t-label-small" style={{ color: 'var(--pulse-text-secondary)' }}>Longest session</div>
          <div className="t-title-medium" style={{ marginTop: 4 }}>{formatDurationShort(longestMs)}</div>
        </PulseCard>
        <PulseCard style={{ padding: 14, borderRadius: 16 }} onClick={onNavigateToApps}>
          <div className="t-label-small" style={{ color: 'var(--pulse-text-secondary)' }}>Apps used</div>
          <div className="t-title-medium" style={{ marginTop: 4 }}>{appsUsedCount}</div>
        </PulseCard>
      </div>

      {/* Hourly Activity Card */}
      <PulseCard>
        <ActivityTimeline24h sessions={todaySessions} appMap={appMap} />
      </PulseCard>

      {/* Most-Used Applications Card */}
      <PulseCard>
        <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: 12 }}>
          <span className="t-title-medium">Most-used applications</span>
          <button
            onClick={onNavigateToManageApps}
            style={{
              padding: '4px 10px',
              borderRadius: 999,
              border: '1px solid var(--pulse-border)',
              background: 'var(--pulse-surface-subtle)',
              color: 'var(--pulse-accent-blue)',
              fontSize: 11.5,
              fontWeight: 600,
              cursor: 'pointer',
            }}
          >
            + Add / Manage
          </button>
        </div>

        {todayAppStats.length === 0 ? (
          <div className="t-body-small" style={{ color: 'var(--pulse-text-secondary)', padding: '10px 0' }}>
            No application sessions recorded yet today.
          </div>
        ) : (
          <div style={{ display: 'flex', flexDirection: 'column', gap: 12 }}>
            {todayAppStats.slice(0, 4).map((stat) => {
              const yestMs = yesterdayAppTotals.get(stat.packageName) ?? 0;
              const diffMin = Math.round((stat.totalDurationMillis - yestMs) / 60_000);
              const tint = categoryColor(stat.category);
              return (
                <div
                  key={stat.packageName}
                  onClick={() => onNavigateToAppDetail(stat.packageName)}
                  style={{ display: 'flex', alignItems: 'center', gap: 12, cursor: 'pointer' }}
                >
                  <AppIconAvatar appName={stat.appName} tintColor={tint} size={38} />
                  <div style={{ flex: 1, minWidth: 0 }}>
                    <div className="t-title-small">{stat.appName}</div>
                    <div className="t-body-small" style={{ color: 'var(--pulse-text-secondary)' }}>
                      {formatDurationShort(stat.totalDurationMillis)} · {stat.sessionCount} opens ·{' '}
                      {formatDurationShort(stat.averageDurationMillis)} avg
                    </div>
                  </div>
                  <div
                    className="t-label-small"
                    style={{ color: diffMin > 0 ? '#EA580C' : '#22C55E', fontWeight: 700 }}
                  >
                    {diffMin >= 0 ? `+${diffMin}m` : `${diffMin}m`} vs yesterday
                  </div>
                </div>
              );
            })}
          </div>
        )}

        <button
          onClick={onNavigateToApps}
          style={{
            marginTop: 14,
            width: '100%',
            paddingTop: 12,
            borderTop: '1px solid var(--pulse-border)',
            background: 'none',
            borderLeft: 'none',
            borderRight: 'none',
            borderBottom: 'none',
            color: 'var(--pulse-accent-blue)',
            fontSize: 13.5,
            fontWeight: 600,
            display: 'flex',
            alignItems: 'center',
            justifyContent: 'space-between',
            cursor: 'pointer',
          }}
        >
          <span>View all applications</span>
          <ArrowRight size={16} />
        </button>
      </PulseCard>

      {/* Score Breakdown Dialog */}
      {showScoreInfo && (
        <div className="modal-backdrop" onClick={() => setShowScoreInfo(false)}>
          <div className="modal-card" onClick={(e) => e.stopPropagation()}>
            <h2 className="t-title-large" style={{ marginBottom: 14 }}>Attention Score Breakdown</h2>
            {[
              { label: 'Focus depth (30%)', val: todayMetric?.focusDepth ?? 0 },
              { label: 'Attention span (20%)', val: todayMetric?.attentionSpan ?? 0 },
              { label: 'Unlock stability (20%)', val: todayMetric?.reflexShield ?? 0 },
              { label: 'Low switching (15%)', val: todayMetric?.switchingTax ?? 0 },
              { label: 'Focus recovery (15%)', val: todayMetric?.recoveryAbility ?? 0 },
            ].map((row) => (
              <div key={row.label} style={{ marginBottom: 12 }}>
                <div style={{ display: 'flex', justifyContent: 'space-between', fontSize: 13, marginBottom: 4 }}>
                  <span>{row.label}</span>
                  <strong>{row.val}/100</strong>
                </div>
                <div style={{ height: 7, borderRadius: 999, background: 'var(--pulse-surface-subtle)', overflow: 'hidden' }}>
                  <div style={{ width: `${row.val}%`, height: '100%', background: '#22C55E' }} />
                </div>
              </div>
            ))}
            <button className="pulse-primary-btn" onClick={() => setShowScoreInfo(false)} style={{ marginTop: 8 }}>
              Done
            </button>
          </div>
        </div>
      )}

      {/* iOS Session Recorder Modal */}
      {showRecordModal && (
        <div className="modal-backdrop" onClick={() => setShowRecordModal(false)}>
          <div className="modal-card" onClick={(e) => e.stopPropagation()}>
            <h2 className="t-title-large" style={{ marginBottom: 6 }}>Record App Session</h2>
            <p className="t-body-small" style={{ color: 'var(--pulse-text-secondary)', marginBottom: 14 }}>
              Start a live timer or log a completed session into your local database.
            </p>

            <label style={{ display: 'block', marginBottom: 12, fontSize: 12.5, color: 'var(--pulse-text-secondary)' }}>
              Application
              <select
                value={recPkg}
                onChange={(e) => setRecPkg(e.target.value)}
                style={{
                  marginTop: 6,
                  width: '100%',
                  padding: 10,
                  borderRadius: 10,
                  background: 'var(--pulse-surface-subtle)',
                  color: 'var(--pulse-text-primary)',
                  border: '1px solid var(--pulse-border)',
                  fontSize: 14,
                }}
              >
                {db.apps.map((a) => (
                  <option key={a.packageName} value={a.packageName}>
                    {a.appName} ({a.category})
                  </option>
                ))}
              </select>
            </label>

            <label style={{ display: 'block', marginBottom: 12, fontSize: 12.5, color: 'var(--pulse-text-secondary)' }}>
              Duration (minutes): <strong style={{ color: 'var(--pulse-text-primary)' }}>{recMins}m</strong>
              <input
                type="range"
                min={1}
                max={120}
                value={recMins}
                onChange={(e) => setRecMins(Number(e.target.value))}
                style={{ width: '100%', marginTop: 6, accentColor: '#22C55E' }}
              />
            </label>

            <label style={{ display: 'flex', alignItems: 'center', gap: 8, fontSize: 13, marginBottom: 16 }}>
              <input
                type="checkbox"
                checked={recUnlock}
                onChange={(e) => setRecUnlock(e.target.checked)}
                style={{ accentColor: '#EA580C' }}
              />
              Opened right after unlocking iPhone
            </label>

            <div style={{ display: 'flex', flexDirection: 'column', gap: 8 }}>
              <button
                className="pulse-primary-btn"
                onClick={() => {
                  recordManualSession(recPkg, recMins, undefined, recUnlock);
                  setShowRecordModal(false);
                }}
              >
                Log {recMins}m Session Now
              </button>
              <button
                className="pulse-primary-btn"
                style={{ background: '#EA580C' }}
                onClick={() => {
                  startLiveSession(recPkg, recUnlock);
                  setShowRecordModal(false);
                }}
              >
                <Play size={15} /> Start Live Timer
              </button>
            </div>
          </div>
        </div>
      )}
    </div>
  );
};
