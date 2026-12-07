import React, { useState } from 'react';
import { PulseCard, PulsePrimaryButton } from '../../components/PulseComponents';

const SCHEDULES = [
  { label: 'Standard Day', range: '09:00 – 18:00', start: 9, end: 18 },
  { label: 'Early Morning', range: '07:00 – 15:00', start: 7, end: 15 },
  { label: 'Afternoon – Evening', range: '13:00 – 21:00', start: 13, end: 21 },
  { label: 'Late Study', range: '19:00 – 23:00', start: 19, end: 23 },
];

export const InitialConfigScreen: React.FC<{
  onComplete: (start: number, end: number, insights: boolean, warnings: boolean) => void;
}> = ({ onComplete }) => {
  const [selectedIdx, setSelectedIdx] = useState(0);
  const [insights, setInsights] = useState(true);
  const [warnings, setWarnings] = useState(true);

  const sched = SCHEDULES[selectedIdx];

  return (
    <div className="screen-scroll no-bottom-bar" style={{ justifyContent: 'space-between' }}>
      <div style={{ display: 'flex', flexDirection: 'column', gap: 16 }}>
        <div>
          <div className="t-label-small" style={{ color: 'var(--pulse-accent-blue)', letterSpacing: 1 }}>
            CONFIGURATION
          </div>
          <h1 className="t-display-small" style={{ marginTop: 6 }}>Your Work &amp; Focus Hours</h1>
          <p className="t-body-medium" style={{ color: 'var(--pulse-text-secondary)', marginTop: 6 }}>
            Used to contextualise distractions during study or work hours. Editable anytime in Settings.
          </p>
        </div>

        <PulseCard style={{ display: 'flex', flexDirection: 'column', gap: 10 }}>
          <div className="t-title-medium" style={{ marginBottom: 4 }}>Typical Study / Work Schedule</div>
          {SCHEDULES.map((s, idx) => {
            const active = selectedIdx === idx;
            return (
              <button
                key={s.label}
                onClick={() => setSelectedIdx(idx)}
                style={{
                  display: 'flex',
                  justifyContent: 'space-between',
                  alignItems: 'center',
                  padding: '12px 14px',
                  borderRadius: 12,
                  border: `1px solid ${active ? 'var(--pulse-accent-blue)' : 'var(--pulse-border)'}`,
                  background: active ? 'rgba(34, 197, 94, 0.12)' : 'var(--pulse-surface-subtle)',
                  color: 'var(--pulse-text-primary)',
                  cursor: 'pointer',
                }}
              >
                <span className="t-title-small">{s.label}</span>
                <span className="t-body-small" style={{ color: active ? 'var(--pulse-accent-blue)' : 'var(--pulse-text-secondary)' }}>
                  {s.range}
                </span>
              </button>
            );
          })}
        </PulseCard>

        <PulseCard style={{ display: 'flex', flexDirection: 'column', gap: 14 }}>
          <label style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', gap: 12, cursor: 'pointer' }}>
            <div>
              <div className="t-title-small">Daily Insights</div>
              <div className="t-body-small" style={{ color: 'var(--pulse-text-secondary)' }}>
                Show daily behavioural observations.
              </div>
            </div>
            <input type="checkbox" checked={insights} onChange={(e) => setInsights(e.target.checked)} style={{ width: 20, height: 20, accentColor: '#22C55E' }} />
          </label>

          <div style={{ height: 1, background: 'var(--pulse-border)' }} />

          <label style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', gap: 12, cursor: 'pointer' }}>
            <div>
              <div className="t-title-small">Distraction Warnings</div>
              <div className="t-body-small" style={{ color: 'var(--pulse-text-secondary)' }}>
                Notify when approaching daily app limits.
              </div>
            </div>
            <input type="checkbox" checked={warnings} onChange={(e) => setWarnings(e.target.checked)} style={{ width: 20, height: 20, accentColor: '#22C55E' }} />
          </label>
        </PulseCard>
      </div>

      <PulsePrimaryButton
        text="Finish Setup"
        onClick={() => onComplete(sched.start, sched.end, insights, warnings)}
      />
    </div>
  );
};
