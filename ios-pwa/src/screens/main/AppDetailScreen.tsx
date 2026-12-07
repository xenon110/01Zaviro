import React, { useMemo, useState } from 'react';
import { ArrowLeft } from 'lucide-react';
import { AppIconAvatar, PulseCard, categoryColor } from '../../components/PulseComponents';
import { usePulse } from '../../data/pulseStore';
import { CATEGORY_LABELS, epochDayToDate, formatClockTime, formatDurationShort, formatHourCompact } from '../../domain/models';

type RangeFilter = 'TODAY' | 'YESTERDAY' | '7D' | '30D';

export const AppDetailScreen: React.FC<{
  packageName: string;
  onBack: () => void;
}> = ({ packageName, onBack }) => {
  const { db, appMap, todayDay, saveLimit, deleteLimit } = usePulse();
  const [range, setRange] = useState<RangeFilter>('TODAY');
  const [showAllSessions, setShowAllSessions] = useState(false);

  const app = appMap.get(packageName) ?? {
    packageName,
    appName: packageName,
    category: 'UTILITY' as const,
    isTracked: true,
  };
  const tint = categoryColor(app.category);

  const filteredSessions = useMemo(() => {
    return db.sessions
      .filter((s) => {
        if (s.packageName !== packageName) return false;
        if (range === 'TODAY') return s.sessionDate === todayDay;
        if (range === 'YESTERDAY') return s.sessionDate === todayDay - 1;
        if (range === '7D') return s.sessionDate >= todayDay - 6;
        return s.sessionDate >= todayDay - 29;
      })
      .sort((a, b) => a.startTime - b.startTime);
  }, [db.sessions, packageName, range, todayDay]);

  const totalMs = filteredSessions.reduce((a, s) => a + s.duration, 0);
  const count = filteredSessions.length;
  const avgMs = count ? Math.round(totalMs / count) : 0;
  const longestMs = count ? Math.max(...filteredSessions.map((s) => s.duration)) : 0;
  const shortestMs = count ? Math.min(...filteredSessions.map((s) => s.duration)) : 0;

  // Frequency metrics
  const activeHours = new Set(filteredSessions.map((s) => new Date(s.startTime).getHours())).size || 1;
  const opensPerHr = (count / activeHours).toFixed(1);
  let repeated5m = 0;
  const gapsMin: number[] = [];
  const hrFreq = Array(24).fill(0);
  for (let i = 0; i < filteredSessions.length; i++) {
    hrFreq[new Date(filteredSessions[i].startTime).getHours()] += 1;
    if (i > 0) {
      const g = filteredSessions[i].startTime - filteredSessions[i - 1].endTime;
      if (g >= 0 && g <= 5 * 60_000) repeated5m += 1;
      if (g >= 0 && g <= 240 * 60_000) gapsMin.push(g / 60_000);
    }
  }
  const avgGapMin = gapsMin.length ? Math.round(gapsMin.reduce((a, b) => a + b, 0) / gapsMin.length) : 0;
  const peakHr = hrFreq.indexOf(Math.max(...hrFreq));

  // Duration distribution
  const buckets = [
    { label: '< 30s', count: filteredSessions.filter((s) => s.duration < 30_000).length },
    { label: '30s – 2m', count: filteredSessions.filter((s) => s.duration >= 30_000 && s.duration < 120_000).length },
    { label: '2 – 5m', count: filteredSessions.filter((s) => s.duration >= 120_000 && s.duration < 300_000).length },
    { label: '5 – 15m', count: filteredSessions.filter((s) => s.duration >= 300_000 && s.duration < 900_000).length },
    { label: '15 – 30m', count: filteredSessions.filter((s) => s.duration >= 900_000 && s.duration < 1_800_000).length },
    { label: '> 30m', count: filteredSessions.filter((s) => s.duration >= 1_800_000).length },
  ];

  // 7-day history
  const sevenDays = Array.from({ length: 7 }, (_, i) => {
    const d = todayDay - (6 - i);
    const list = db.sessions.filter((s) => s.packageName === packageName && s.sessionDate === d);
    return {
      label: epochDayToDate(d).toLocaleDateString(undefined, { weekday: 'short' }),
      mins: Math.round(list.reduce((a, s) => a + s.duration, 0) / 60_000),
      opens: list.length,
    };
  });
  const max7d = Math.max(10, ...sevenDays.map((d) => d.mins));

  // Transition context
  const allSorted = [...db.sessions].sort((a, b) => a.startTime - b.startTime);
  const beforeMap = new Map<string, number>();
  const afterMap = new Map<string, number>();
  let matches = 0;
  for (let i = 0; i < allSorted.length; i++) {
    if (allSorted[i].packageName === packageName) {
      matches += 1;
      if (i > 0 && allSorted[i - 1].packageName !== packageName) {
        const nm = appMap.get(allSorted[i - 1].packageName)?.appName ?? allSorted[i - 1].packageName;
        beforeMap.set(nm, (beforeMap.get(nm) ?? 0) + 1);
      }
      if (i + 1 < allSorted.length && allSorted[i + 1].packageName !== packageName) {
        const nm = appMap.get(allSorted[i + 1].packageName)?.appName ?? allSorted[i + 1].packageName;
        afterMap.set(nm, (afterMap.get(nm) ?? 0) + 1);
      }
    }
  }
  const top3 = (m: Map<string, number>) =>
    [...m.entries()]
      .sort((a, b) => b[1] - a[1])
      .slice(0, 3)
      .map(([name, c]) => ({ name, pct: Math.round((c / Math.max(1, matches)) * 100) }));

  // Daily limit
  const existingLimit = db.limits.find((l) => l.packageName === packageName);
  const limitMins = existingLimit?.dailyLimitMinutes ?? 45;
  const limitEnabled = existingLimit?.enabled ?? false;

  const visibleSessions = showAllSessions ? filteredSessions : filteredSessions.slice(0, 6);

  return (
    <div className="screen-scroll no-bottom-bar">
      <div style={{ display: 'flex', alignItems: 'center', gap: 12 }}>
        <button className="circle-back-btn" onClick={onBack} aria-label="Back">
          <ArrowLeft size={18} />
        </button>
        <AppIconAvatar appName={app.appName} tintColor={tint} size={40} />
        <div>
          <div className="t-title-large">{app.appName}</div>
          <div className="t-body-small" style={{ color: tint, fontWeight: 600 }}>
            {CATEGORY_LABELS[app.category]}
          </div>
        </div>
      </div>

      <div className="chip-row">
        {(
          [
            ['TODAY', 'Today'],
            ['YESTERDAY', 'Yesterday'],
            ['7D', 'Last 7 days'],
            ['30D', 'Last 30 days'],
          ] as Array<[RangeFilter, string]>
        ).map(([key, lbl]) => (
          <button key={key} className={`filter-chip ${range === key ? 'active' : ''}`} onClick={() => setRange(key)}>
            {lbl}
          </button>
        ))}
      </div>

      <PulseCard>
        <div className="t-title-medium" style={{ marginBottom: 12 }}>Application overview</div>
        <div style={{ display: 'grid', gridTemplateColumns: 'repeat(3, 1fr)', gap: 8 }}>
          {[
            ['Total usage', formatDurationShort(totalMs)],
            ['Openings', String(count)],
            ['Avg session', formatDurationShort(avgMs)],
            ['Longest', formatDurationShort(longestMs)],
            ['Shortest', formatDurationShort(shortestMs)],
            ['Sessions', String(count)],
          ].map(([lbl, val]) => (
            <div key={lbl} style={{ background: 'var(--pulse-surface-subtle)', borderRadius: 12, padding: '10px 10px' }}>
              <div className="t-label-small" style={{ color: 'var(--pulse-text-secondary)' }}>{lbl}</div>
              <div className="t-title-small" style={{ marginTop: 2 }}>{val}</div>
            </div>
          ))}
        </div>
      </PulseCard>

      <PulseCard>
        <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: 10 }}>
          <span className="t-title-medium">Session breakdown</span>
          {filteredSessions.length > 6 && (
            <button
              onClick={() => setShowAllSessions(!showAllSessions)}
              style={{ background: 'none', border: 'none', color: 'var(--pulse-accent-blue)', fontSize: 12.5, fontWeight: 600, cursor: 'pointer' }}
            >
              {showAllSessions ? 'Show less' : `All (${filteredSessions.length})`}
            </button>
          )}
        </div>
        {filteredSessions.length === 0 ? (
          <div className="t-body-small" style={{ color: 'var(--pulse-text-secondary)' }}>No sessions in this range.</div>
        ) : (
          <div style={{ display: 'flex', flexDirection: 'column', gap: 6 }}>
            <div style={{ display: 'grid', gridTemplateColumns: '28px 1fr auto', fontSize: 11, color: 'var(--pulse-text-tertiary)' }}>
              <span>#</span><span>Opened at</span><span>Duration</span>
            </div>
            {visibleSessions.map((s, idx) => (
              <div
                key={s.id}
                style={{
                  display: 'grid',
                  gridTemplateColumns: '28px 1fr auto',
                  fontSize: 13,
                  padding: '6px 0',
                  borderTop: '1px solid var(--pulse-border)',
                }}
              >
                <span style={{ color: 'var(--pulse-text-tertiary)' }}>{idx + 1}</span>
                <span>{formatClockTime(s.startTime)}</span>
                <strong>{formatDurationShort(s.duration)}</strong>
              </div>
            ))}
          </div>
        )}
      </PulseCard>

      <PulseCard>
        <div className="t-title-medium" style={{ marginBottom: 12 }}>Usage frequency</div>
        <div style={{ display: 'grid', gridTemplateColumns: 'repeat(2, 1fr)', gap: 8 }}>
          {[
            ['Opens / active hr', opensPerHr],
            ['Avg gap', `${avgGapMin}m`],
            ['Repeated (≤5m)', String(repeated5m)],
            ['Peak period', count ? formatHourCompact(peakHr) : '—'],
            [
              'First / Last',
              count
                ? `${formatClockTime(filteredSessions[0].startTime)} / ${formatClockTime(filteredSessions[count - 1].startTime)}`
                : '—',
            ],
          ].map(([lbl, val]) => (
            <div key={lbl} style={{ background: 'var(--pulse-surface-subtle)', borderRadius: 12, padding: 10 }}>
              <div className="t-label-small" style={{ color: 'var(--pulse-text-secondary)' }}>{lbl}</div>
              <div className="t-title-small" style={{ marginTop: 2 }}>{val}</div>
            </div>
          ))}
        </div>
      </PulseCard>

      <PulseCard>
        <div className="t-title-medium" style={{ marginBottom: 12 }}>Session duration distribution</div>
        <div style={{ display: 'flex', flexDirection: 'column', gap: 8 }}>
          {buckets.map((b) => (
            <div key={b.label} style={{ display: 'grid', gridTemplateColumns: '76px 1fr 28px', alignItems: 'center', gap: 8, fontSize: 12 }}>
              <span style={{ color: 'var(--pulse-text-secondary)' }}>{b.label}</span>
              <div style={{ height: 7, borderRadius: 999, background: 'var(--pulse-surface-subtle)', overflow: 'hidden' }}>
                <div style={{ width: `${count ? (b.count / count) * 100 : 0}%`, height: '100%', background: tint }} />
              </div>
              <strong style={{ textAlign: 'right' }}>{b.count}</strong>
            </div>
          ))}
        </div>
      </PulseCard>

      <PulseCard>
        <div style={{ display: 'flex', justifyContent: 'space-between', marginBottom: 12 }}>
          <span className="t-title-medium">Historical analytics</span>
          <span className="t-body-small" style={{ color: 'var(--pulse-text-secondary)' }}>
            Today: {sevenDays[6].mins}m · Yesterday: {sevenDays[5].mins}m
          </span>
        </div>
        <div style={{ display: 'grid', gridTemplateColumns: 'repeat(7, 1fr)', gap: 8, height: 104, alignItems: 'end' }}>
          {sevenDays.map((d, idx) => (
            <div key={idx} style={{ display: 'flex', flexDirection: 'column', alignItems: 'center', gap: 4, height: '100%', justifyContent: 'flex-end' }}>
              <span style={{ fontSize: 10, color: 'var(--pulse-text-tertiary)' }}>{d.opens}×</span>
              <div
                style={{
                  width: '100%',
                  maxWidth: 20,
                  height: `${Math.max(6, Math.round((d.mins / max7d) * 64))}%`,
                  borderRadius: 4,
                  background: tint,
                }}
              />
              <span style={{ fontSize: 11, color: 'var(--pulse-text-secondary)' }}>{d.label}</span>
            </div>
          ))}
        </div>
      </PulseCard>

      <PulseCard>
        <div className="t-title-medium" style={{ marginBottom: 10 }}>Transition context</div>
        <div className="t-body-small" style={{ color: 'var(--pulse-text-secondary)', marginBottom: 6 }}>Usually opened after</div>
        {top3(beforeMap).length === 0 ? (
          <div className="t-body-small" style={{ color: 'var(--pulse-text-tertiary)', marginBottom: 10 }}>Not enough transitions yet</div>
        ) : (
          <div style={{ display: 'flex', flexWrap: 'wrap', gap: 6, marginBottom: 12 }}>
            {top3(beforeMap).map((x) => (
              <span key={x.name} className="filter-chip">{x.name} ({x.pct}%)</span>
            ))}
          </div>
        )}
        <div className="t-body-small" style={{ color: 'var(--pulse-text-secondary)', marginBottom: 6 }}>Usually followed by</div>
        {top3(afterMap).length === 0 ? (
          <div className="t-body-small" style={{ color: 'var(--pulse-text-tertiary)' }}>Not enough transitions yet</div>
        ) : (
          <div style={{ display: 'flex', flexWrap: 'wrap', gap: 6 }}>
            {top3(afterMap).map((x) => (
              <span key={x.name} className="filter-chip">{x.name} ({x.pct}%)</span>
            ))}
          </div>
        )}
      </PulseCard>

      <PulseCard>
        <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center' }}>
          <div>
            <div className="t-title-medium">Daily Usage Warning Limit</div>
            <div className="t-body-small" style={{ color: 'var(--pulse-text-secondary)' }}>
              Notifies at 80% of {limitMins}m
            </div>
          </div>
          <input
            type="checkbox"
            checked={limitEnabled}
            onChange={(e) => {
              if (e.target.checked) {
                saveLimit({ packageName, dailyLimitMinutes: limitMins, warningThresholdPercent: 80, enabled: true });
              } else {
                deleteLimit(packageName);
              }
            }}
            style={{ width: 22, height: 22, accentColor: '#22C55E' }}
          />
        </div>
        {limitEnabled && (
          <input
            type="range"
            min={10}
            max={180}
            step={5}
            value={limitMins}
            onChange={(e) =>
              saveLimit({
                packageName,
                dailyLimitMinutes: Number(e.target.value),
                warningThresholdPercent: 80,
                enabled: true,
              })
            }
            style={{ width: '100%', marginTop: 12, accentColor: '#22C55E' }}
          />
        )}
      </PulseCard>
    </div>
  );
};
