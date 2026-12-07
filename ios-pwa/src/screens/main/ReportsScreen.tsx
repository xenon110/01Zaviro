import React, { useState } from 'react';
import { AppIconAvatar, EmptyState, PulseCard, PulseTopBar, categoryColor } from '../../components/PulseComponents';
import { usePulse } from '../../data/pulseStore';
import { formatDurationShort, formatHourCompact } from '../../domain/models';

export const ReportsScreen: React.FC<{
  onNavigateToAppDetail: (pkg: string) => void;
}> = ({ onNavigateToAppDetail }) => {
  const { weeklyReport, monthlyReport, wellnessRewards } = usePulse();
  const [period, setPeriod] = useState<'WEEKLY' | 'MONTHLY'>('WEEKLY');

  const report = period === 'WEEKLY' ? weeklyReport : monthlyReport;
  const maxTrend = Math.max(10, ...report.dailyUsageTrend.map((d) => d.minutes));
  const maxAppMs = Math.max(60_000, report.appComparisons[0]?.totalDurationMillis ?? 60_000);

  return (
    <div className="screen-scroll">
      <PulseTopBar
        title="Weekly & Monthly Reports"
        subtitle="Comprehensive screen time, openings, and period comparisons."
      />

      <div
        style={{
          display: 'grid',
          gridTemplateColumns: '1fr 1fr',
          background: 'var(--pulse-surface)',
          border: '1px solid var(--pulse-border)',
          borderRadius: 12,
          padding: 4,
          gap: 4,
        }}
      >
        {(['WEEKLY', 'MONTHLY'] as const).map((p) => {
          const active = period === p;
          return (
            <button
              key={p}
              onClick={() => setPeriod(p)}
              style={{
                padding: '9px 10px',
                borderRadius: 9,
                border: 'none',
                background: active ? '#22C55E' : 'transparent',
                color: active ? '#FFFFFF' : 'var(--pulse-text-secondary)',
                fontWeight: 700,
                fontSize: 13,
                cursor: 'pointer',
              }}
            >
              {p === 'WEEKLY' ? 'Weekly (7D)' : 'Monthly (30D)'}
            </button>
          );
        })}
      </div>

      {report.totalSessions === 0 ? (
        <EmptyState
          title="Not enough report history yet"
          subtitle="Record sessions on Today to populate weekly and monthly comparisons."
        />
      ) : (
        <>
          <PulseCard>
            <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: 12 }}>
              <span className="t-title-medium">
                {period === 'WEEKLY' ? 'Weekly Report Card' : 'Monthly Report Card'}
              </span>
              <div style={{ display: 'flex', gap: 6 }}>
                {report.screenTimeDeltaPct !== null && (
                  <span
                    style={{
                      padding: '3px 8px',
                      borderRadius: 999,
                      fontSize: 11,
                      fontWeight: 700,
                      background: 'var(--pulse-surface-subtle)',
                      color: report.screenTimeDeltaPct <= 0 ? '#22C55E' : '#EA580C',
                    }}
                  >
                    {report.screenTimeDeltaPct > 0 ? '+' : ''}
                    {report.screenTimeDeltaPct}% time
                  </span>
                )}
                {report.openingsDeltaPct !== null && (
                  <span
                    style={{
                      padding: '3px 8px',
                      borderRadius: 999,
                      fontSize: 11,
                      fontWeight: 700,
                      background: 'var(--pulse-surface-subtle)',
                      color: report.openingsDeltaPct <= 0 ? '#22C55E' : '#EA580C',
                    }}
                  >
                    {report.openingsDeltaPct > 0 ? '+' : ''}
                    {report.openingsDeltaPct}% opens
                  </span>
                )}
              </div>
            </div>

            <div style={{ display: 'grid', gridTemplateColumns: 'repeat(3, 1fr)', gap: 8 }}>
              {[
                ['Total screen time', formatDurationShort(report.totalScreenTimeMillis)],
                ['App openings', String(report.totalOpenings)],
                ['Total sessions', String(report.totalSessions)],
                ['Avg session', formatDurationShort(report.avgSessionMillis)],
                ['Longest', formatDurationShort(report.longestSessionMillis)],
              ].map(([lbl, val]) => (
                <div key={lbl} style={{ background: 'var(--pulse-surface-subtle)', borderRadius: 12, padding: 10 }}>
                  <div className="t-label-small" style={{ color: 'var(--pulse-text-secondary)' }}>{lbl}</div>
                  <div className="t-title-small" style={{ marginTop: 2 }}>{val}</div>
                </div>
              ))}
            </div>
          </PulseCard>

          <PulseCard>
            <div className="t-title-medium" style={{ marginBottom: 12 }}>Period highlights</div>
            <div style={{ display: 'grid', gridTemplateColumns: '1fr 1fr', gap: 10 }}>
              <div
                onClick={() => report.mostOpenedApp && onNavigateToAppDetail(report.mostOpenedApp.packageName)}
                style={{ background: 'var(--pulse-surface-subtle)', borderRadius: 12, padding: 12, cursor: 'pointer' }}
              >
                <div className="t-label-small" style={{ color: 'var(--pulse-text-secondary)' }}>Most opened app</div>
                <div className="t-title-small" style={{ marginTop: 3 }}>
                  {report.mostOpenedApp ? `${report.mostOpenedApp.appName} (${report.mostOpenedApp.sessionCount}×)` : '—'}
                </div>
              </div>
              <div
                onClick={() => report.mostTimeApp && onNavigateToAppDetail(report.mostTimeApp.packageName)}
                style={{ background: 'var(--pulse-surface-subtle)', borderRadius: 12, padding: 12, cursor: 'pointer' }}
              >
                <div className="t-label-small" style={{ color: 'var(--pulse-text-secondary)' }}>Most time-consuming</div>
                <div className="t-title-small" style={{ marginTop: 3 }}>
                  {report.mostTimeApp
                    ? `${report.mostTimeApp.appName} (${formatDurationShort(report.mostTimeApp.totalDurationMillis)})`
                    : '—'}
                </div>
              </div>
              <div style={{ background: 'var(--pulse-surface-subtle)', borderRadius: 12, padding: 12 }}>
                <div className="t-label-small" style={{ color: 'var(--pulse-text-secondary)' }}>Most active hour</div>
                <div className="t-title-small" style={{ marginTop: 3 }}>
                  {report.mostActiveHour !== null ? formatHourCompact(report.mostActiveHour) : '—'}
                </div>
              </div>
              <div style={{ background: 'var(--pulse-surface-subtle)', borderRadius: 12, padding: 12 }}>
                <div className="t-label-small" style={{ color: 'var(--pulse-text-secondary)' }}>Most active day</div>
                <div className="t-title-small" style={{ marginTop: 3 }}>{report.mostActiveDayLabel ?? '—'}</div>
              </div>
            </div>
          </PulseCard>

          <PulseCard>
            <div className="t-title-medium" style={{ marginBottom: 12 }}>Daily usage trend</div>
            <svg width="100%" height="96" viewBox="0 0 300 96" preserveAspectRatio="none">
              <defs>
                <linearGradient id="trendGrad" x1="0" y1="0" x2="0" y2="1">
                  <stop offset="0%" stopColor="#22C55E" stopOpacity="0.4" />
                  <stop offset="100%" stopColor="#22C55E" stopOpacity="0.02" />
                </linearGradient>
              </defs>
              {(() => {
                const pts = report.dailyUsageTrend.map((d, i) => {
                  const x = (i / Math.max(1, report.dailyUsageTrend.length - 1)) * 300;
                  const y = 88 - Math.round((d.minutes / maxTrend) * 76);
                  return `${x},${y}`;
                });
                const area = `0,96 ${pts.join(' ')} 300,96`;
                return (
                  <>
                    <polygon points={area} fill="url(#trendGrad)" />
                    <polyline fill="none" stroke="#22C55E" strokeWidth="2.5" points={pts.join(' ')} />
                  </>
                );
              })()}
            </svg>
          </PulseCard>

          <PulseCard>
            <div className="t-title-medium" style={{ marginBottom: 12 }}>App usage &amp; opening comparison</div>
            <div style={{ display: 'flex', flexDirection: 'column', gap: 12 }}>
              {report.appComparisons.slice(0, 6).map((app) => {
                const tint = categoryColor(app.category);
                return (
                  <div
                    key={app.packageName}
                    onClick={() => onNavigateToAppDetail(app.packageName)}
                    style={{ cursor: 'pointer' }}
                  >
                    <div style={{ display: 'flex', alignItems: 'center', gap: 10, marginBottom: 5 }}>
                      <AppIconAvatar appName={app.appName} tintColor={tint} size={30} />
                      <span className="t-title-small" style={{ flex: 1 }}>{app.appName}</span>
                      <span className="t-body-small" style={{ color: 'var(--pulse-text-secondary)' }}>
                        {formatDurationShort(app.totalDurationMillis)} · {app.sessionCount} opens
                      </span>
                    </div>
                    <div style={{ height: 6, borderRadius: 999, background: 'var(--pulse-surface-subtle)', overflow: 'hidden' }}>
                      <div
                        style={{
                          width: `${Math.round((app.totalDurationMillis / maxAppMs) * 100)}%`,
                          height: '100%',
                          background: tint,
                        }}
                      />
                    </div>
                  </div>
                );
              })}
            </div>
          </PulseCard>
        </>
      )}

      <PulseCard>
        <div className="t-title-medium" style={{ marginBottom: 6 }}>Healthy usage guidelines &amp; stars</div>
        <div className="t-title-small" style={{ color: '#22C55E', marginBottom: 8 }}>
          Stars earned (30D): {wellnessRewards.totalStarsEarned} · Current streak: {wellnessRewards.currentStreakDays} days · Today:{' '}
          {wellnessRewards.todayPoints} pts
        </div>
        <p className="t-body-small" style={{ color: 'var(--pulse-text-secondary)', marginBottom: 10 }}>
          {wellnessRewards.guidelineTip} ({wellnessRewards.benchmarkStatusLabel})
        </p>
        <div style={{ display: 'flex', flexWrap: 'wrap', gap: 6 }}>
          {wellnessRewards.badges.map((b) => (
            <span
              key={b.id}
              style={{
                padding: '4px 10px',
                borderRadius: 999,
                fontSize: 11.5,
                fontWeight: 600,
                background: b.unlocked ? 'rgba(34, 197, 94, 0.16)' : 'var(--pulse-surface-subtle)',
                color: b.unlocked ? '#22C55E' : 'var(--pulse-text-tertiary)',
                border: `1px solid ${b.unlocked ? 'rgba(34, 197, 94, 0.4)' : 'var(--pulse-border)'}`,
              }}
            >
              {b.unlocked ? '★ ' : ''}
              {b.title}
            </span>
          ))}
        </div>
      </PulseCard>
    </div>
  );
};
