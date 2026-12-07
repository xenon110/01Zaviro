import React, { useState } from 'react';
import { Lock, PhoneAndroid, Shield, VisibilityOff } from '../../components/Icons';
import { PulseCard, PulsePrimaryButton, ZaviroBrandLogo } from '../../components/PulseComponents';

export const WelcomeScreen: React.FC<{ onNext: () => void }> = ({ onNext }) => {
  const [page, setPage] = useState(0);

  return (
    <div className="screen-scroll no-bottom-bar" style={{ padding: '20px 24px', justifyContent: 'space-between' }}>
      <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center' }}>
        <span style={{ fontSize: 20, fontWeight: 800, color: '#F97316' }}>zaviro</span>
        {page < 2 ? (
          <button
            onClick={() => setPage(2)}
            style={{
              background: 'none',
              border: 'none',
              color: 'var(--pulse-text-secondary)',
              fontSize: 14,
              fontWeight: 600,
              cursor: 'pointer',
            }}
          >
            Skip
          </button>
        ) : (
          <span />
        )}
      </div>

      <div style={{ flex: 1, display: 'flex', flexDirection: 'column', justifyContent: 'center', gap: 20, padding: '24px 0' }}>
        {page === 0 && (
          <div style={{ textAlign: 'center', display: 'flex', flexDirection: 'column', alignItems: 'center', gap: 18 }}>
            <div style={{ display: 'flex', alignItems: 'center', gap: 12 }}>
              <ZaviroBrandLogo color="#F97316" size={44} />
              <span style={{ fontSize: 34, fontWeight: 800, color: '#F97316' }}>zaviro</span>
            </div>
            <h1 className="t-display-small">Know your attention.</h1>
            <p className="t-body-large" style={{ color: 'var(--pulse-text-secondary)', maxWidth: 320 }}>
              Discover the habits behind your screen time and understand where your focus truly goes.
            </p>
          </div>
        )}

        {page === 1 && (
          <div style={{ display: 'flex', flexDirection: 'column', gap: 18 }}>
            <PulseCard>
              <div className="t-label-small" style={{ color: 'var(--pulse-accent-blue)', letterSpacing: 1, marginBottom: 14 }}>
                REAL-TIME TRACKING
              </div>
              <div style={{ display: 'flex', alignItems: 'flex-end', justifyContent: 'space-between', height: 84, gap: 8, marginBottom: 14 }}>
                {[38, 65, 52, 82, 46, 74, 58].map((h, idx) => (
                  <div
                    key={idx}
                    style={{
                      flex: 1,
                      height: `${h}%`,
                      borderRadius: 6,
                      background: idx % 2 === 0 ? 'var(--pulse-accent-blue)' : 'var(--zaviro-terracotta)',
                    }}
                  />
                ))}
              </div>
              <div style={{ display: 'flex', justifyContent: 'space-between', fontSize: 11.5, color: 'var(--pulse-text-secondary)' }}>
                <span>App openings</span>
                <span>Session length</span>
                <span>App switches</span>
              </div>
            </PulseCard>
            <h1 className="t-display-small">Every opening &amp; session.</h1>
            <p className="t-body-large" style={{ color: 'var(--pulse-text-secondary)' }}>
              Track how often you open apps, how long you stay, and what interrupts your deep focus.
            </p>
          </div>
        )}

        {page === 2 && (
          <div style={{ display: 'flex', flexDirection: 'column', alignItems: 'center', gap: 18 }}>
            <div
              className="pulse-animate"
              style={{
                width: 84,
                height: 84,
                borderRadius: '50%',
                background: 'rgba(34, 197, 94, 0.14)',
                border: '1px solid rgba(34, 197, 94, 0.35)',
                display: 'flex',
                alignItems: 'center',
                justifyContent: 'center',
                color: 'var(--pulse-accent-blue)',
              }}
            >
              <Shield size={38} />
            </div>
            <h1 className="t-display-small" style={{ textAlign: 'center' }}>Your attention. Your data.</h1>
            <PulseCard style={{ display: 'flex', flexDirection: 'column', gap: 14 }}>
              <div style={{ display: 'flex', alignItems: 'center', gap: 12 }}>
                <PhoneAndroid size={20} color="#22C55E" />
                <span className="t-body-medium">Processed locally on your phone</span>
              </div>
              <div style={{ display: 'flex', alignItems: 'center', gap: 12 }}>
                <Lock size={20} color="#22C55E" />
                <span className="t-body-medium">No account or login required</span>
              </div>
              <div style={{ display: 'flex', alignItems: 'center', gap: 12 }}>
                <VisibilityOff size={20} color="#22C55E" />
                <span className="t-body-medium">Zero cloud uploads, zero ads</span>
              </div>
            </PulseCard>
          </div>
        )}
      </div>

      <div style={{ display: 'flex', flexDirection: 'column', gap: 14, alignItems: 'center' }}>
        <div style={{ display: 'flex', gap: 8 }}>
          {[0, 1, 2].map((idx) => (
            <button
              key={idx}
              onClick={() => setPage(idx)}
              style={{
                width: page === idx ? 24 : 8,
                height: 8,
                borderRadius: 999,
                border: 'none',
                background: page === idx ? '#F97316' : 'var(--pulse-border)',
                transition: 'all 0.2s ease',
                cursor: 'pointer',
              }}
            />
          ))}
        </div>

        <PulsePrimaryButton
          text={page < 2 ? 'Next' : 'Get started'}
          onClick={() => (page < 2 ? setPage(page + 1) : onNext())}
        />

        <div className="t-body-small" style={{ color: 'var(--pulse-text-tertiary)', textAlign: 'center' }}>
          Private by design. Your data stays on your device.
        </div>
      </div>
    </div>
  );
};
