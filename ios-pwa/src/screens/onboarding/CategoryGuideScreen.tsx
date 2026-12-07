import React from 'react';
import { PulsePrimaryButton } from '../../components/PulseComponents';

const GROUPS = [
  {
    title: 'Productive',
    color: '#16A34A',
    pill: 'Study, Docs, Notes, Coding, Classroom',
    desc: 'Builds your Attention Score and earns Focus Points & Stars.',
  },
  {
    title: 'Normal',
    color: '#22C55E',
    pill: 'Phone, Settings, Maps, Camera, Banking',
    desc: 'Everyday utility tools with neutral impact on your score.',
  },
  {
    title: 'Social',
    color: '#D97706',
    pill: 'WhatsApp, Messages, Telegram, Gmail',
    desc: 'Tracked for frequent openings and quick check-in habits.',
  },
  {
    title: 'Distraction',
    color: '#EA580C',
    pill: 'Instagram, YouTube, Reels, Games',
    desc: 'Counts toward your 2h healthy limit and smart break alerts.',
  },
];

export const CategoryGuideScreen: React.FC<{ onNext: () => void }> = ({ onNext }) => {
  return (
    <div className="screen-scroll no-bottom-bar" style={{ padding: '20px 24px', justifyContent: 'space-between' }}>
      <div style={{ display: 'flex', flexDirection: 'column', gap: 14 }}>
        <div>
          <div className="t-label-small" style={{ color: 'var(--pulse-accent-blue)', letterSpacing: 1 }}>
            APP GROUPS
          </div>
          <h1 className="t-display-small" style={{ marginTop: 6 }}>
            Group your apps in 4 easy ways.
          </h1>
          <p className="t-body-medium" style={{ color: 'var(--pulse-text-secondary)', marginTop: 6 }}>
            zaviro uses these 4 simple groups to calculate your Attention Score, Focus Points, and healthy limit alerts.
          </p>
        </div>

        <div style={{ display: 'flex', flexDirection: 'column', gap: 12 }}>
          {GROUPS.map((g) => (
            <div
              key={g.title}
              style={{
                background: 'var(--pulse-surface)',
                borderRadius: 16,
                border: `1px solid ${g.color}4D`,
                padding: 16,
                display: 'flex',
                flexDirection: 'column',
                gap: 8,
              }}
            >
              <div style={{ display: 'flex', alignItems: 'center', justifyContent: 'space-between', gap: 8 }}>
                <div style={{ display: 'flex', alignItems: 'center', gap: 8 }}>
                  <span style={{ width: 10, height: 10, borderRadius: '50%', background: g.color }} />
                  <span className="t-title-medium" style={{ color: g.color }}>{g.title}</span>
                </div>
              </div>
              <div
                style={{
                  alignSelf: 'flex-start',
                  padding: '4px 10px',
                  borderRadius: 999,
                  background: `${g.color}1C`,
                  color: g.color,
                  fontSize: 11.5,
                  fontWeight: 600,
                }}
              >
                {g.pill}
              </div>
              <div className="t-body-small" style={{ color: 'var(--pulse-text-secondary)' }}>
                {g.desc}
              </div>
            </div>
          ))}
        </div>
      </div>

      <PulsePrimaryButton text="Choose my apps →" onClick={onNext} style={{ marginTop: 18 }} />
    </div>
  );
};
