import React, { useState } from 'react';
import { AppIconAvatar, DangerHoursHeatmap, PulseCard, PulseTopBar, categoryColor } from '../../components/PulseComponents';
import { usePulse } from '../../data/pulseStore';
import { formatClockTime, formatDurationShort, formatHourCompact } from '../../domain/models';

export const PatternsScreen: React.FC<{
  onNavigateToAppDetail: (pkg: string) => void;
}> = ({ onNavigateToAppDetail }) => {
  const { db, appMap, weekSessions, fragmentation, capacitySummary, repeatedSequences, dangerHeatmap } = usePulse();
  const [selectedSwitchHr, setSelectedSwitchHr] = useState<number | null>(null);

  const longSessions = [...weekSessions]
    .filter((s) => s.duration >= 10 * 60_000)
    .sort((a, b) => b.duration - a.duration)
    .slice(0, 5);
  const longestSession = longSessions[0] ?? null;
  const maxLongMs = Math.max(600_000, longestSession?.duration ?? 600_000);

  const switchHours = Array(24).fill(0);
  const weekCutoff = Date.now() - 7 * 86_400_000;
  for (const t of db.transitions) {
    if (t.timestamp >= weekCutoff && t.previousPackage !== 'UNLOCK') {
      switchHours[new Date(t.timestamp).getHours()] += 1;
    }
  }
  const maxSwitchHr = Math.max(1, ...switchHours);

  return (
    <div className="screen-scroll">
      <PulseTopBar
        title="Attention patterns"
        subtitle="How your attention moves between applications."
      />

      <div style={{ display: 'grid', gridTemplateColumns: 'repeat(3, 1fr)', gap: 10 }}>
        <PulseCard style={{ padding: 14 }}>
          <div className="t-label-small" style={{ color: 'var(--pulse-text-secondary)' }}>Switches (7d)</div>
          <div className="t-title-large" style={{ color: '#22C55E', marginTop: 4 }}>{fragmentation.switchCount}</div>
        </PulseCard>
        <PulseCard style={{ padding: 14 }}>
          <div className="t-label-small" style={{ color: 'var(--pulse-text-secondary)' }}>Interruptions</div>
          <div className="t-title-large" style={{ color: '#EA580C', marginTop: 4 }}>
            {fragmentation.focusInterruptionsByDistracting}
          </div>
        </PulseCard>
        <PulseCard
          style={{ padding: 14 }}
          onClick={longestSession ? () => onNavigateToAppDetail(longestSession.packageName) : undefined}
        >
          <div className="t-label-small" style={{ color: 'var(--pulse-text-secondary)' }}>Longest block</div>
          <div className="t-title-large" style={{ marginTop: 4 }}>
            {capacitySummary.longestUninterruptedFocusMinutes}m
          </div>
        </PulseCard>
      </div>

      <PulseCard>
        <div className="t-title-medium">Repeated application sequences</div>
        <div className="t-body-small" style={{ color: 'var(--pulse-text-secondary)', marginTop: 2, marginBottom: 12 }}>
          Observed multi-app sequences and when they occur most.
        </div>
        {repeatedSequences.length === 0 ? (
          <div className="t-body-small" style={{ color: 'var(--pulse-text-tertiary)' }}>
            Not enough multi-app sequences recorded yet.
          </div>
        ) : (
          <div style={{ display: 'flex', flexDirection: 'column', gap: 12 }}>
            {repeatedSequences.map((seq, i) => (
              <div key={i} style={{ background: 'var(--pulse-surface-subtle)', borderRadius: 12, padding: 12 }}>
                <div style={{ display: 'flex', flexWrap: 'wrap', alignItems: 'center', gap: 6, marginBottom: 6 }}>
                  {seq.appNames.map((name, idx) => (
                    <React.Fragment key={idx}>
                      <button
                        onClick={() => onNavigateToAppDetail(seq.packageNames[idx])}
                        style={{
                          padding: '3px 9px',
                          borderRadius: 999,
                          border: '1px solid var(--pulse-border)',
                          background: 'var(--pulse-surface)',
                          color: 'var(--pulse-text-primary)',
                          fontSize: 12,
                          fontWeight: 600,
                          cursor: 'pointer',
                        }}
                      >
                        {name}
                      </button>
                      {idx < seq.appNames.length - 1 && (
                        <span style={{ color: 'var(--pulse-text-tertiary)', fontSize: 12 }}>→</span>
                      )}
                    </React.Fragment>
                  ))}
                </div>
                <div className="t-label-small" style={{ color: 'var(--pulse-text-secondary)' }}>
                  Observed {seq.count}× · Peak window: {seq.peakWindowLabel}
                </div>
              </div>
            ))}
          </div>
        )}
      </PulseCard>

      <PulseCard>
        <div className="t-title-medium" style={{ marginBottom: 12 }}>Most common app transitions</div>
        {fragmentation.topTransitions.length === 0 ? (
          <div className="t-body-small" style={{ color: 'var(--pulse-text-tertiary)' }}>
            No transitions recorded yet.
          </div>
        ) : (
          <div style={{ display: 'flex', flexDirection: 'column', gap: 10 }}>
            {fragmentation.topTransitions.slice(0, 5).map((tr, idx) => (
              <div
                key={idx}
                onClick={() => onNavigateToAppDetail(tr.currentPackage)}
                style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', cursor: 'pointer', fontSize: 13 }}
              >
                <span>
                  {tr.previousAppName} <span style={{ color: '#22C55E' }}>→</span> <strong>{tr.currentAppName}</strong>
                </span>
                <span style={{ color: 'var(--pulse-text-secondary)', fontWeight: 600 }}>
                  {tr.count}× ({tr.probabilityPercent}%)
                </span>
              </div>
            ))}
          </div>
        )}
      </PulseCard>

      <PulseCard>
        <div style={{ display: 'flex', justifyContent: 'space-between', marginBottom: 12 }}>
          <span className="t-title-medium">Frequent switching hours</span>
          {selectedSwitchHr !== null && (
            <span className="t-body-small" style={{ color: '#EA580C', fontWeight: 600 }}>
              {formatHourCompact(selectedSwitchHr)}: {switchHours[selectedSwitchHr]} switches
            </span>
          )}
        </div>
        <div style={{ display: 'grid', gridTemplateColumns: 'repeat(24, 1fr)', gap: 3, height: 84, alignItems: 'end' }}>
          {switchHours.map((cnt, hr) => (
            <button
              key={hr}
              onClick={() => setSelectedSwitchHr(selectedSwitchHr === hr ? null : hr)}
              style={{
                height: `${cnt === 0 ? 6 : Math.max(8, Math.round((cnt / maxSwitchHr) * 100))}%`,
                background: cnt === 0 ? 'var(--pulse-surface-subtle)' : '#EA580C',
                border: selectedSwitchHr === hr ? '1px solid #F3F5F8' : 'none',
                borderRadius: 2,
                cursor: 'pointer',
                padding: 0,
              }}
            />
          ))}
        </div>
      </PulseCard>

      <PulseCard>
        <div className="t-title-medium" style={{ marginBottom: 12 }}>Long uninterrupted usage sessions</div>
        {longSessions.length === 0 ? (
          <div className="t-body-small" style={{ color: 'var(--pulse-text-tertiary)' }}>
            No sessions ≥ 10 minutes recorded this week.
          </div>
        ) : (
          <div style={{ display: 'flex', flexDirection: 'column', gap: 12 }}>
            {longSessions.map((s) => {
              const app = appMap.get(s.packageName);
              const tint = categoryColor(app?.category ?? 'UTILITY');
              return (
                <div
                  key={s.id}
                  onClick={() => onNavigateToAppDetail(s.packageName)}
                  style={{ cursor: 'pointer' }}
                >
                  <div style={{ display: 'flex', alignItems: 'center', gap: 10, marginBottom: 5 }}>
                    <AppIconAvatar appName={app?.appName ?? s.packageName} tintColor={tint} size={28} />
                    <span className="t-title-small" style={{ flex: 1 }}>{app?.appName ?? s.packageName}</span>
                    <span className="t-body-small" style={{ color: 'var(--pulse-text-secondary)' }}>
                      {formatClockTime(s.startTime)} · <strong style={{ color: tint }}>{formatDurationShort(s.duration)}</strong>
                    </span>
                  </div>
                  <div style={{ height: 6, borderRadius: 999, background: 'var(--pulse-surface-subtle)', overflow: 'hidden' }}>
                    <div style={{ width: `${Math.round((s.duration / maxLongMs) * 100)}%`, height: '100%', background: tint }} />
                  </div>
                </div>
              );
            })}
          </div>
        )}
      </PulseCard>

      <PulseCard>
        <div style={{ display: 'flex', justifyContent: 'space-between', marginBottom: 12 }}>
          <span className="t-title-medium">7-day distraction heatmap</span>
          <span className="t-label-small" style={{ color: 'var(--pulse-text-tertiary)' }}>Tap a cell</span>
        </div>
        <DangerHoursHeatmap
          matrix={dangerHeatmap.matrix}
          rawCounts={dangerHeatmap.rawCounts}
          rawMins={dangerHeatmap.rawMins}
        />
      </PulseCard>
    </div>
  );
};
