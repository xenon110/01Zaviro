import React, { useState } from 'react';
import { AppIconAvatar, EmptyState, PulseCard, PulseTopBar, categoryColor } from '../../components/PulseComponents';
import { usePulse } from '../../data/pulseStore';
import { formatClockTime, formatDurationShort, formatHourCompact } from '../../domain/models';

export const AppOpeningBehaviourScreen: React.FC<{
  onNavigateToAppDetail: (pkg: string) => void;
}> = ({ onNavigateToAppDetail }) => {
  const { openingSummary } = usePulse();
  const [selectedHour, setSelectedHour] = useState<number | null>(null);

  const topOpened = openingSummary.appStats[0] ?? null;
  const peakWindowApp =
    [...openingSummary.appStats].sort((a, b) => b.peakTwoHourCount - a.peakTwoHourCount)[0] ?? null;
  const totalShort = openingSummary.appStats.reduce((a, s) => a + s.shortSessionCount, 0);
  const maxHr = Math.max(1, ...openingSummary.hourlyOpenings);
  const max7d = Math.max(1, ...openingSummary.sevenDayDailyOpenings.map((d) => d.count));

  return (
    <div className="screen-scroll">
      <PulseTopBar
        title="App opening behaviour"
        subtitle="How often and how rapidly you return to applications."
      />

      {openingSummary.totalOpenings === 0 ? (
        <EmptyState
          title="No openings recorded today"
          subtitle="Record or start a session on Today to analyse your opening frequency and habits."
        />
      ) : (
        <>
          {topOpened && (
            <PulseCard
              onClick={() => onNavigateToAppDetail(topOpened.packageName)}
              style={{ background: 'rgba(34, 197, 94, 0.08)', borderColor: 'rgba(34, 197, 94, 0.35)' }}
            >
              <div className="t-body-medium">
                You opened <strong>{topOpened.appName}</strong> {topOpened.openings} times today. Your average session lasted{' '}
                <strong>{formatDurationShort(topOpened.averageDurationMillis)}</strong>.
              </div>
            </PulseCard>
          )}

          {peakWindowApp && peakWindowApp.peakTwoHourStart !== null && peakWindowApp.peakTwoHourCount >= 2 && (
            <PulseCard
              onClick={() => onNavigateToAppDetail(peakWindowApp.packageName)}
              style={{ background: 'rgba(234, 88, 12, 0.08)', borderColor: 'rgba(234, 88, 12, 0.35)' }}
            >
              <div className="t-body-medium">
                You opened <strong>{peakWindowApp.appName}</strong> {peakWindowApp.peakTwoHourCount} times between{' '}
                {formatHourCompact(peakWindowApp.peakTwoHourStart)} and{' '}
                {formatHourCompact((peakWindowApp.peakTwoHourStart + 2) % 24)}.
              </div>
            </PulseCard>
          )}

          <div style={{ display: 'grid', gridTemplateColumns: 'repeat(3, 1fr)', gap: 10 }}>
            <PulseCard style={{ padding: 14 }}>
              <div className="t-label-small" style={{ color: 'var(--pulse-text-secondary)' }}>Total openings</div>
              <div className="t-title-large" style={{ color: '#22C55E', marginTop: 4 }}>{openingSummary.totalOpenings}</div>
            </PulseCard>
            <PulseCard style={{ padding: 14 }}>
              <div className="t-label-small" style={{ color: 'var(--pulse-text-secondary)' }}>Avg gap</div>
              <div className="t-title-large" style={{ marginTop: 4 }}>
                {Math.round(openingSummary.avgMinutesBetweenOpenings)}m
              </div>
            </PulseCard>
            <PulseCard style={{ padding: 14 }}>
              <div className="t-label-small" style={{ color: 'var(--pulse-text-secondary)' }}>Short (&lt;2m)</div>
              <div className="t-title-large" style={{ color: '#EA580C', marginTop: 4 }}>{totalShort}</div>
            </PulseCard>
          </div>

          <PulseCard>
            <div style={{ display: 'flex', justifyContent: 'space-between', marginBottom: 12 }}>
              <span className="t-title-medium">Hourly opening frequency</span>
              {selectedHour !== null && (
                <span className="t-body-small" style={{ color: '#22C55E', fontWeight: 600 }}>
                  {formatHourCompact(selectedHour)}: {openingSummary.hourlyOpenings[selectedHour]} opens
                </span>
              )}
            </div>
            <div style={{ display: 'grid', gridTemplateColumns: 'repeat(24, 1fr)', gap: 3, height: 92, alignItems: 'end' }}>
              {openingSummary.hourlyOpenings.map((cnt, hr) => (
                <button
                  key={hr}
                  onClick={() => setSelectedHour(selectedHour === hr ? null : hr)}
                  style={{
                    height: `${cnt === 0 ? 6 : Math.max(8, Math.round((cnt / maxHr) * 100))}%`,
                    background: cnt === 0 ? 'var(--pulse-surface-subtle)' : '#22C55E',
                    border: selectedHour === hr ? '1px solid #F3F5F8' : 'none',
                    borderRadius: 2,
                    cursor: 'pointer',
                    padding: 0,
                  }}
                />
              ))}
            </div>
            <div style={{ display: 'flex', justifyContent: 'space-between', marginTop: 6, fontSize: 10.5, color: 'var(--pulse-text-tertiary)' }}>
              <span>12A</span><span>6A</span><span>12P</span><span>6P</span><span>11P</span>
            </div>
          </PulseCard>

          <PulseCard>
            <div className="t-title-medium" style={{ marginBottom: 12 }}>Daily opening comparison</div>
            <div style={{ display: 'grid', gridTemplateColumns: 'repeat(7, 1fr)', gap: 8, height: 96, alignItems: 'end' }}>
              {openingSummary.sevenDayDailyOpenings.map((d, idx) => (
                <div key={idx} style={{ display: 'flex', flexDirection: 'column', alignItems: 'center', gap: 4, height: '100%', justifyContent: 'flex-end' }}>
                  <span style={{ fontSize: 10, color: 'var(--pulse-text-tertiary)' }}>{d.count}</span>
                  <div
                    style={{
                      width: '100%',
                      maxWidth: 20,
                      height: `${Math.max(6, Math.round((d.count / max7d) * 65))}%`,
                      borderRadius: 4,
                      background: idx === 6 ? '#22C55E' : 'var(--pulse-surface-subtle)',
                    }}
                  />
                  <span style={{ fontSize: 11, color: 'var(--pulse-text-secondary)' }}>{d.label}</span>
                </div>
              ))}
            </div>
          </PulseCard>

          <PulseCard>
            <div className="t-title-medium" style={{ marginBottom: 12 }}>Most frequently opened apps</div>
            <div style={{ display: 'flex', flexDirection: 'column', gap: 12 }}>
              {openingSummary.appStats.slice(0, 5).map((app) => {
                const tint = categoryColor(app.category);
                return (
                  <div
                    key={app.packageName}
                    onClick={() => onNavigateToAppDetail(app.packageName)}
                    style={{ display: 'flex', alignItems: 'center', gap: 12, cursor: 'pointer' }}
                  >
                    <AppIconAvatar appName={app.appName} tintColor={tint} size={36} />
                    <div style={{ flex: 1 }}>
                      <div className="t-title-small">{app.appName}</div>
                      <div className="t-body-small" style={{ color: 'var(--pulse-text-secondary)' }}>
                        {formatDurationShort(app.averageDurationMillis)} avg · {Math.round(app.avgMinutesBetweenOpenings)}m gap
                      </div>
                    </div>
                    <strong style={{ color: tint, fontSize: 13 }}>{app.openings} opens</strong>
                  </div>
                );
              })}
            </div>
          </PulseCard>

          <PulseCard>
            <div className="t-title-medium" style={{ marginBottom: 12 }}>Short sessions &amp; rapid re-opens</div>
            <div style={{ display: 'flex', flexDirection: 'column', gap: 10 }}>
              {[...openingSummary.appStats]
                .sort((a, b) => b.shortSessionCount + b.repeatedOpeningsCount - (a.shortSessionCount + a.repeatedOpeningsCount))
                .slice(0, 4)
                .map((app) => (
                  <div
                    key={app.packageName}
                    onClick={() => onNavigateToAppDetail(app.packageName)}
                    style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', cursor: 'pointer' }}
                  >
                    <span className="t-title-small">{app.appName}</span>
                    <span className="t-body-small" style={{ color: '#EA580C', fontWeight: 600 }}>
                      {app.shortSessionCount} short · {app.repeatedOpeningsCount} rapid
                    </span>
                  </div>
                ))}
            </div>
          </PulseCard>

          <PulseCard>
            <div className="t-title-medium" style={{ marginBottom: 10 }}>Day boundaries</div>
            <div style={{ display: 'flex', justifyContent: 'space-between', marginBottom: 6, fontSize: 13 }}>
              <span style={{ color: 'var(--pulse-text-secondary)' }}>First opened</span>
              <strong>
                {openingSummary.firstOpenedApp
                  ? `${openingSummary.firstOpenedApp.name} · ${formatClockTime(openingSummary.firstOpenedApp.timestamp)}`
                  : '—'}
              </strong>
            </div>
            <div style={{ display: 'flex', justifyContent: 'space-between', fontSize: 13 }}>
              <span style={{ color: 'var(--pulse-text-secondary)' }}>Last opened</span>
              <strong>
                {openingSummary.lastOpenedApp
                  ? `${openingSummary.lastOpenedApp.name} · ${formatClockTime(openingSummary.lastOpenedApp.timestamp)}`
                  : '—'}
              </strong>
            </div>
          </PulseCard>
        </>
      )}
    </div>
  );
};
