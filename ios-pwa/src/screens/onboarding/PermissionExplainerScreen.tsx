import React from 'react';
import { PulseCard, PulsePrimaryButton } from '../../components/PulseComponents';
import { usePulse } from '../../data/pulseStore';

export const PermissionExplainerScreen: React.FC<{ onContinue: () => void }> = ({ onContinue }) => {
  const { notificationPermission, requestNotificationPermission } = usePulse();
  const hasNotifications = notificationPermission === 'granted';

  return (
    <div className="screen-scroll no-bottom-bar" style={{ padding: '28px 24px', justifyContent: 'space-between' }}>
      <div style={{ display: 'flex', flexDirection: 'column', gap: 16 }}>
        <div>
          <div className="t-label-small" style={{ color: 'var(--pulse-accent-blue)', letterSpacing: 1 }}>
            PERMISSIONS
          </div>
          <h1 className="t-display-small" style={{ marginTop: 6 }}>
            Let zaviro understand your usage.
          </h1>
          <p className="t-body-medium" style={{ color: 'var(--pulse-text-secondary)', marginTop: 8 }}>
            Usage Access lets zaviro observe app transitions and durations locally. It never reads messages, typed text, or screenshots.
          </p>
        </div>

        <PulseCard style={{ display: 'flex', flexDirection: 'column', gap: 16 }}>
          <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', gap: 12 }}>
            <div>
              <div className="t-title-small">Usage access (iOS Web)</div>
              <div className="t-body-small" style={{ color: 'var(--pulse-text-secondary)', marginTop: 2 }}>
                iOS Safari restricts automatic background reading of other apps. Use the built-in Live Tracker or CSV import.
              </div>
            </div>
            <span
              style={{
                padding: '4px 10px',
                borderRadius: 999,
                fontSize: 11.5,
                fontWeight: 700,
                background: 'rgba(234, 88, 12, 0.16)',
                color: '#EA580C',
                whiteSpace: 'nowrap',
              }}
            >
              iOS Manual
            </span>
          </div>

          <div style={{ height: 1, background: 'var(--pulse-border)' }} />

          <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', gap: 12 }}>
            <div>
              <div className="t-title-small">Notifications</div>
              <div className="t-body-small" style={{ color: 'var(--pulse-text-secondary)', marginTop: 2 }}>
                Optional alerts for app limit warnings and daily insights.
              </div>
            </div>
            <button
              onClick={() => requestNotificationPermission()}
              style={{
                padding: '5px 12px',
                borderRadius: 999,
                border: 'none',
                fontSize: 11.5,
                fontWeight: 700,
                cursor: 'pointer',
                background: hasNotifications ? 'rgba(34, 197, 94, 0.16)' : 'rgba(234, 88, 12, 0.16)',
                color: hasNotifications ? '#22C55E' : '#EA580C',
                whiteSpace: 'nowrap',
              }}
            >
              {hasNotifications ? 'Granted' : 'Grant'}
            </button>
          </div>

          <div style={{ height: 1, background: 'var(--pulse-border)' }} />

          <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', gap: 12 }}>
            <div>
              <div className="t-title-small">Monitoring status</div>
              <div className="t-body-small" style={{ color: 'var(--pulse-text-secondary)', marginTop: 2 }}>
                Ready to record sessions &amp; transitions locally in IndexedDB/storage.
              </div>
            </div>
            <span
              style={{
                padding: '4px 10px',
                borderRadius: 999,
                fontSize: 11.5,
                fontWeight: 700,
                background: 'rgba(34, 197, 94, 0.16)',
                color: '#22C55E',
                whiteSpace: 'nowrap',
              }}
            >
              Ready
            </span>
          </div>
        </PulseCard>
      </div>

      <div style={{ display: 'flex', flexDirection: 'column', gap: 10 }}>
        {!hasNotifications && notificationPermission !== 'unsupported' && (
          <PulsePrimaryButton text="Enable notifications" onClick={() => requestNotificationPermission()} />
        )}
        <PulsePrimaryButton text="Continue" onClick={onContinue} />
      </div>
    </div>
  );
};
