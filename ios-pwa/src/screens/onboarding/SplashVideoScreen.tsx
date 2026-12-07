import React, { useEffect } from 'react';
import { ZaviroBrandLogo } from '../../components/PulseComponents';

export const SplashVideoScreen: React.FC<{ onFinished: () => void }> = ({ onFinished }) => {
  useEffect(() => {
    const id = setTimeout(onFinished, 1300);
    return () => clearTimeout(id);
  }, [onFinished]);

  return (
    <div
      style={{
        minHeight: '100dvh',
        background: 'var(--pulse-bg)',
        display: 'flex',
        flexDirection: 'column',
        alignItems: 'center',
        justifyContent: 'space-between',
        padding: '40px 24px',
      }}
    >
      <div />
      <div style={{ display: 'flex', alignItems: 'center', gap: 14 }}>
        <ZaviroBrandLogo color="#F97316" size={46} />
        <span style={{ fontSize: 36, fontWeight: 700, color: '#F97316', letterSpacing: -0.5 }}>
          zaviro
        </span>
      </div>
      <div className="t-body-small" style={{ color: 'var(--pulse-text-secondary)' }}>
        Know your attention.
      </div>
    </div>
  );
};
