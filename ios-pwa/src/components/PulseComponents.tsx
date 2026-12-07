import React, { useState } from 'react';
import { AppCategory, CATEGORY_COLORS, UsageSessionEntity, AppEntity, formatDurationShort, formatHourCompact } from '../domain/models';

export const categoryColor = (cat: AppCategory): string => CATEGORY_COLORS[cat];

export const PulseCard: React.FC<{
  children: React.ReactNode;
  className?: string;
  style?: React.CSSProperties;
  onClick?: () => void;
}> = ({ children, className = '', style, onClick }) => (
  <div
    className={`pulse-card ${className}`}
    style={onClick ? { cursor: 'pointer', ...style } : style}
    onClick={onClick}
  >
    {children}
  </div>
);

export const PulsePrimaryButton: React.FC<{
  text: string;
  onClick: () => void;
  disabled?: boolean;
  style?: React.CSSProperties;
}> = ({ text, onClick, disabled = false, style }) => (
  <button className="pulse-primary-btn" onClick={onClick} disabled={disabled} style={style}>
    {text}
  </button>
);

export const PulseTopBar: React.FC<{
  title: string;
  subtitle?: string;
  trailing?: React.ReactNode;
}> = ({ title, subtitle, trailing }) => (
  <div className="pulse-topbar">
    <div>
      <div className="pulse-topbar-title">{title}</div>
      {subtitle && <div className="pulse-topbar-sub">{subtitle}</div>}
    </div>
    {trailing}
  </div>
);

export const ZaviroBrandLogo: React.FC<{ color?: string; size?: number }> = ({
  color = '#FAF6EE',
  size = 20,
}) => (
  <svg width={size * 1.45} height={size} viewBox="0 0 29 20" fill="none" aria-hidden="true">
    <circle cx="10" cy="10" r="7" stroke={color} strokeWidth="2.8" />
    <rect x="22" y="2" width="3.2" height="16" rx="1.6" fill={color} />
  </svg>
);

export const AppIconAvatar: React.FC<{
  appName: string;
  tintColor: string;
  size?: number;
}> = ({ appName, tintColor, size = 38 }) => (
  <div
    style={{
      width: size,
      height: size,
      borderRadius: '50%',
      background: `${tintColor}1F`,
      border: `1px solid ${tintColor}44`,
      color: tintColor,
      display: 'flex',
      alignItems: 'center',
      justifyContent: 'center',
      fontWeight: 700,
      fontSize: Math.round(size * 0.42),
      flexShrink: 0,
    }}
  >
    {(appName.trim()[0] ?? 'A').toUpperCase()}
  </div>
);

export const EmptyState: React.FC<{ title: string; subtitle: string }> = ({ title, subtitle }) => (
  <PulseCard style={{ textAlign: 'center', padding: '28px 20px' }}>
    <div className="t-title-medium" style={{ color: 'var(--pulse-text-primary)', marginBottom: 6 }}>
      {title}
    </div>
    <div className="t-body-small" style={{ color: 'var(--pulse-text-secondary)' }}>
      {subtitle}
    </div>
  </PulseCard>
);

export const ActivityTimeline24h: React.FC<{
  sessions: UsageSessionEntity[];
  appMap: Map<string, AppEntity>;
}> = ({ sessions, appMap }) => {
  const [selectedHour, setSelectedHour] = useState<number | null>(null);
  const buckets = Array.from({ length: 24 }, () => ({ focus: 0, utility: 0, distract: 0, total: 0 }));

  for (const s of sessions) {
    const hr = new Date(s.startTime).getHours();
    const cat = appMap.get(s.packageName)?.category ?? 'UTILITY';
    if (cat === 'FOCUS') buckets[hr].focus += s.duration;
    else if (cat === 'DISTRACTING') buckets[hr].distract += s.duration;
    else buckets[hr].utility += s.duration;
    buckets[hr].total += s.duration;
  }

  const maxTotal = Math.max(60_000, ...buckets.map((b) => b.total));

  return (
    <div>
      <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: 12 }}>
        <span className="t-title-medium">Hourly activity</span>
        {selectedHour !== null ? (
          <span className="t-body-small" style={{ color: 'var(--pulse-accent-blue)', fontWeight: 600 }}>
            {formatHourCompact(selectedHour)}: {formatDurationShort(buckets[selectedHour].total)}
          </span>
        ) : (
          <div style={{ display: 'flex', gap: 10, fontSize: 11, color: 'var(--pulse-text-secondary)' }}>
            <span><i style={{ color: '#22C55E' }}>●</i> High</span>
            <span><i style={{ color: '#EA580C' }}>●</i> Distract</span>
          </div>
        )}
      </div>

      <div style={{ display: 'grid', gridTemplateColumns: 'repeat(24, 1fr)', gap: 3, height: 92, alignItems: 'end' }}>
        {buckets.map((b, hr) => {
          const hPct = Math.max(4, Math.round((b.total / maxTotal) * 100));
          const isHigh = b.distract > b.focus;
          const color = b.total === 0 ? 'var(--pulse-surface-subtle)' : isHigh ? '#EA580C' : '#22C55E';
          return (
            <button
              key={hr}
              onClick={() => setSelectedHour(selectedHour === hr ? null : hr)}
              title={`${formatHourCompact(hr)}: ${formatDurationShort(b.total)}`}
              style={{
                height: `${b.total === 0 ? 6 : hPct}%`,
                background: color,
                border: selectedHour === hr ? '1px solid #F3F5F8' : 'none',
                borderRadius: 2,
                cursor: 'pointer',
                padding: 0,
              }}
            />
          );
        })}
      </div>

      <div style={{ display: 'flex', justifyContent: 'space-between', marginTop: 6, fontSize: 10.5, color: 'var(--pulse-text-tertiary)' }}>
        <span>12A</span><span>6A</span><span>12P</span><span>6P</span><span>11P</span>
      </div>
    </div>
  );
};

export const DangerHoursHeatmap: React.FC<{
  matrix: number[][];
  rawCounts: number[][];
  rawMins: number[][];
}> = ({ matrix, rawCounts, rawMins }) => {
  const [selected, setSelected] = useState<{ day: number; hour: number } | null>(null);
  const days = ['S', 'M', 'T', 'W', 'T', 'F', 'S'];
  const fullDays = ['Sun', 'Mon', 'Tue', 'Wed', 'Thu', 'Fri', 'Sat'];

  const cellColor = (val: number) => {
    if (val <= 0.01) return 'var(--pulse-surface-subtle)';
    if (val < 0.35) return 'rgba(234, 88, 12, 0.42)';
    if (val < 0.70) return 'rgba(234, 88, 12, 0.82)';
    return 'rgba(239, 68, 68, 0.90)';
  };

  return (
    <div>
      <div style={{ display: 'flex', flexDirection: 'column', gap: 3 }}>
        {matrix.map((row, dIdx) => (
          <div key={dIdx} style={{ display: 'grid', gridTemplateColumns: '14px repeat(24, 1fr)', gap: 2, alignItems: 'center' }}>
            <span style={{ fontSize: 10, color: 'var(--pulse-text-tertiary)', fontWeight: 600 }}>{days[dIdx]}</span>
            {row.map((val, hIdx) => {
              const isSel = selected?.day === dIdx && selected?.hour === hIdx;
              return (
                <button
                  key={hIdx}
                  onClick={() => setSelected(isSel ? null : { day: dIdx, hour: hIdx })}
                  style={{
                    height: 15,
                    borderRadius: 3,
                    background: cellColor(val),
                    border: isSel ? '2px solid #22C55E' : 'none',
                    cursor: 'pointer',
                    padding: 0,
                  }}
                />
              );
            })}
          </div>
        ))}
      </div>

      <div style={{ display: 'flex', justifyContent: 'space-between', marginTop: 6, paddingLeft: 16, fontSize: 10, color: 'var(--pulse-text-tertiary)' }}>
        <span>12A</span><span>6A</span><span>12P</span><span>6P</span><span>11P</span>
      </div>

      {selected && (
        <div
          style={{
            marginTop: 10,
            padding: '8px 12px',
            borderRadius: 10,
            background: 'var(--pulse-surface-subtle)',
            fontSize: 12.5,
            display: 'flex',
            justifyContent: 'space-between',
          }}
        >
          <strong>{fullDays[selected.day]} {formatHourCompact(selected.hour)}</strong>
          <span style={{ color: 'var(--pulse-text-secondary)' }}>
            {rawCounts[selected.day][selected.hour] > 0
              ? `${rawCounts[selected.day][selected.hour]} sessions (${Math.round(rawMins[selected.day][selected.hour])}m)`
              : 'No activity recorded'}
          </span>
        </div>
      )}
    </div>
  );
};
