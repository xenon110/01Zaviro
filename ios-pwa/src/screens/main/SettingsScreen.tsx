import React, { useRef, useState } from 'react';
import { ChevronRight } from 'lucide-react';
import { PulseCard } from '../../components/PulseComponents';
import { usePulse } from '../../data/pulseStore';
import { APP_VERSION_CODE, APP_VERSION_NAME } from '../../data/updateManager';

export const SettingsScreen: React.FC<{
  onNavigateToAppCategories: () => void;
  onResetOnboarding: () => void;
}> = ({ onNavigateToAppCategories, onResetOnboarding }) => {
  const {
    db,
    notificationPermission,
    availableUpdate,
    requestNotificationPermission,
    setMonitoringEnabled,
    saveRoutineConfig,
    refreshUsage,
    exportLocalDataCsv,
    importCsv,
    deleteHistoricalData,
    resetAllSettingsAndData,
    checkForUpdates,
  } = usePulse();

  const [showHoursDialog, setShowHoursDialog] = useState(false);
  const [startHr, setStartHr] = useState(db.settings.focusHoursStart);
  const [endHr, setEndHr] = useState(db.settings.focusHoursEnd);
  const [showDeleteConfirm, setShowDeleteConfirm] = useState(false);
  const [showResetConfirm, setShowResetConfirm] = useState(false);
  const [statusMsg, setStatusMsg] = useState<string | null>(null);
  const fileInputRef = useRef<HTMLInputElement>(null);

  const lastSyncLabel = db.settings.lastSyncMs
    ? new Date(db.settings.lastSyncMs).toLocaleTimeString([], { hour: 'numeric', minute: '2-digit' })
    : 'Never';

  const handleExportCsv = () => {
    const csv = exportLocalDataCsv();
    const blob = new Blob([csv], { type: 'text/csv;charset=utf-8;' });
    const url = URL.createObjectURL(blob);
    const a = document.createElement('a');
    a.href = url;
    a.download = `zaviro-usage-${new Date().toISOString().slice(0, 10)}.csv`;
    a.click();
    URL.revokeObjectURL(url);
    setStatusMsg('Exported local CSV.');
  };

  const handleImportCsv = async (e: React.ChangeEvent<HTMLInputElement>) => {
    const file = e.target.files?.[0];
    if (!file) return;
    const text = await file.text();
    const count = importCsv(text);
    setStatusMsg(`Imported ${count} sessions from CSV.`);
    e.target.value = '';
  };

  const handleCheckUpdate = async () => {
    const info = await checkForUpdates(false);
    setStatusMsg(info ? `Update v${info.versionName} available!` : `You are on the latest version (v${APP_VERSION_NAME}).`);
  };

  const pad2 = (n: number) => String(n).padStart(2, '0');

  return (
    <div className="screen-scroll">
      <div>
        <div className="t-label-small" style={{ color: 'var(--pulse-accent-blue)', letterSpacing: 1 }}>
          CONFIGURATION
        </div>
        <h1 className="t-display-small" style={{ marginTop: 4 }}>Settings &amp; Privacy</h1>
      </div>

      {statusMsg && (
        <div
          style={{
            padding: '10px 14px',
            borderRadius: 12,
            background: 'rgba(34, 197, 94, 0.14)',
            border: '1px solid rgba(34, 197, 94, 0.35)',
            color: '#22C55E',
            fontSize: 13,
            fontWeight: 600,
          }}
        >
          {statusMsg}
        </div>
      )}

      {/* Card 1 — Permissions & Monitoring */}
      <PulseCard style={{ display: 'flex', flexDirection: 'column', gap: 14 }}>
        <label style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', cursor: 'pointer' }}>
          <div>
            <div className="t-title-small">Usage Monitoring</div>
            <div className="t-body-small" style={{ color: 'var(--pulse-text-secondary)' }}>
              {db.settings.monitoringEnabled ? `Active • ${lastSyncLabel}` : 'Paused by user'}
            </div>
          </div>
          <input
            type="checkbox"
            checked={db.settings.monitoringEnabled}
            onChange={(e) => setMonitoringEnabled(e.target.checked)}
            style={{ width: 22, height: 22, accentColor: '#22C55E' }}
          />
        </label>

        <div style={{ height: 1, background: 'var(--pulse-border)' }} />

        <button
          onClick={() => {
            refreshUsage();
            setStatusMsg('Synced local usage data.');
          }}
          style={{
            background: 'none',
            border: 'none',
            color: 'var(--pulse-text-primary)',
            display: 'flex',
            justifyContent: 'space-between',
            alignItems: 'center',
            cursor: 'pointer',
            padding: 0,
          }}
        >
          <span className="t-title-small">Sync Usage Data Now</span>
          <ChevronRight size={18} color="var(--pulse-text-secondary)" />
        </button>

        <div style={{ height: 1, background: 'var(--pulse-border)' }} />

        <div style={{ display: 'flex', justifyContent: 'space-between', fontSize: 13 }}>
          <span>Usage Access (iOS Safari)</span>
          <span style={{ color: '#EA580C', fontWeight: 700 }}>Manual / CSV</span>
        </div>
        <div style={{ display: 'flex', justifyContent: 'space-between', fontSize: 13 }}>
          <span>Notifications</span>
          <button
            onClick={() => requestNotificationPermission()}
            style={{
              background: 'none',
              border: 'none',
              color: notificationPermission === 'granted' ? '#22C55E' : '#EA580C',
              fontWeight: 700,
              cursor: 'pointer',
            }}
          >
            {notificationPermission === 'granted' ? 'Granted' : 'Action needed'}
          </button>
        </div>
        <div style={{ display: 'flex', justifyContent: 'space-between', fontSize: 13 }}>
          <span>Background Sync (PWA)</span>
          <span style={{ color: '#22C55E', fontWeight: 700 }}>Service Worker</span>
        </div>
      </PulseCard>

      {/* Card 2 — Apps & Schedule */}
      <PulseCard style={{ display: 'flex', flexDirection: 'column', gap: 14 }}>
        <button
          onClick={onNavigateToAppCategories}
          style={{
            background: 'none',
            border: 'none',
            color: 'var(--pulse-text-primary)',
            display: 'flex',
            justifyContent: 'space-between',
            alignItems: 'center',
            cursor: 'pointer',
            padding: 0,
          }}
        >
          <span className="t-title-small">Manage App Groups</span>
          <ChevronRight size={18} color="var(--pulse-text-secondary)" />
        </button>

        <div style={{ height: 1, background: 'var(--pulse-border)' }} />

        <button
          onClick={() => {
            setStartHr(db.settings.focusHoursStart);
            setEndHr(db.settings.focusHoursEnd);
            setShowHoursDialog(true);
          }}
          style={{
            background: 'none',
            border: 'none',
            color: 'var(--pulse-text-primary)',
            display: 'flex',
            justifyContent: 'space-between',
            alignItems: 'center',
            cursor: 'pointer',
            padding: 0,
          }}
        >
          <div style={{ textAlign: 'left' }}>
            <div className="t-title-small">Work / Focus Hours</div>
            <div className="t-body-small" style={{ color: 'var(--pulse-text-secondary)' }}>
              {pad2(db.settings.focusHoursStart)}:00 – {pad2(db.settings.focusHoursEnd)}:00
            </div>
          </div>
          <ChevronRight size={18} color="var(--pulse-text-secondary)" />
        </button>

        <div style={{ height: 1, background: 'var(--pulse-border)' }} />

        <label style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', gap: 12, cursor: 'pointer' }}>
          <div>
            <div className="t-title-small">Daily Limit Alerts</div>
            <div className="t-body-small" style={{ color: 'var(--pulse-text-secondary)' }}>
              Notify when an app reaches its daily warning limit
            </div>
          </div>
          <input
            type="checkbox"
            checked={db.settings.distractionWarningsEnabled}
            onChange={(e) => {
              if (e.target.checked) requestNotificationPermission();
              saveRoutineConfig(
                db.settings.focusHoursStart,
                db.settings.focusHoursEnd,
                db.settings.dailyInsightsEnabled,
                e.target.checked
              );
            }}
            style={{ width: 22, height: 22, accentColor: '#22C55E' }}
          />
        </label>
      </PulseCard>

      {/* Card 3 — Privacy & Local Data */}
      <PulseCard style={{ display: 'flex', flexDirection: 'column', gap: 12 }}>
        <p className="t-body-small" style={{ color: 'var(--pulse-text-secondary)' }}>
          All data is stored privately on-device in local browser storage and automatically pruned after 30 days. Zero cloud uploads.
        </p>

        <button
          onClick={handleExportCsv}
          style={{ background: 'none', border: 'none', color: '#22C55E', textAlign: 'left', fontWeight: 600, fontSize: 14, cursor: 'pointer' }}
        >
          Export Local Data (CSV)
        </button>

        <button
          onClick={() => fileInputRef.current?.click()}
          style={{ background: 'none', border: 'none', color: 'var(--pulse-text-primary)', textAlign: 'left', fontWeight: 600, fontSize: 14, cursor: 'pointer' }}
        >
          Import Android CSV Backup
        </button>
        <input ref={fileInputRef} type="file" accept=".csv,text/csv" onChange={handleImportCsv} style={{ display: 'none' }} />

        <button
          onClick={() => setShowDeleteConfirm(true)}
          style={{ background: 'none', border: 'none', color: '#EF4444', textAlign: 'left', fontWeight: 600, fontSize: 14, cursor: 'pointer' }}
        >
          Delete Historical Data
        </button>

        <button
          onClick={() => setShowResetConfirm(true)}
          style={{ background: 'none', border: 'none', color: '#EF4444', textAlign: 'left', fontWeight: 600, fontSize: 14, cursor: 'pointer' }}
        >
          Reset All Settings &amp; Data
        </button>
      </PulseCard>

      {/* Card 4 — About zaviro */}
      <PulseCard style={{ display: 'flex', flexDirection: 'column', gap: 10 }}>
        <div className="t-title-small">
          Version {APP_VERSION_NAME} (Build {APP_VERSION_CODE}) · Know your attention. Take it back.
        </div>
        <button
          onClick={handleCheckUpdate}
          style={{ background: 'none', border: 'none', color: '#22C55E', textAlign: 'left', fontWeight: 600, fontSize: 14, cursor: 'pointer' }}
        >
          {availableUpdate ? `Update Available (v${availableUpdate.versionName})` : 'Check for Updates'}
        </button>
        <div className="t-body-small" style={{ color: 'var(--pulse-text-secondary)' }}>
          Privacy Policy &amp; Terms: Usage data stays strictly on your device and auto-deletes after 30 days.
        </div>
      </PulseCard>

      {showHoursDialog && (
        <div className="modal-backdrop" onClick={() => setShowHoursDialog(false)}>
          <div className="modal-card" onClick={(e) => e.stopPropagation()}>
            <h2 className="t-title-large" style={{ marginBottom: 12 }}>Work / Focus Hours</h2>
            <div style={{ display: 'grid', gridTemplateColumns: '1fr 1fr', gap: 8, marginBottom: 14 }}>
              {[
                [9, 18],
                [7, 15],
                [13, 21],
                [19, 23],
              ].map(([s, e]) => (
                <button
                  key={`${s}-${e}`}
                  className="filter-chip"
                  onClick={() => {
                    setStartHr(s);
                    setEndHr(e);
                  }}
                >
                  {pad2(s)}:00–{pad2(e)}:00
                </button>
              ))}
            </div>
            <label style={{ display: 'block', fontSize: 13, marginBottom: 10 }}>
              Start: <strong>{pad2(startHr)}:00</strong>
              <input type="range" min={0} max={23} value={startHr} onChange={(e) => setStartHr(Number(e.target.value))} style={{ width: '100%' }} />
            </label>
            <label style={{ display: 'block', fontSize: 13, marginBottom: 16 }}>
              End: <strong>{pad2(endHr)}:00</strong>
              <input type="range" min={0} max={23} value={endHr} onChange={(e) => setEndHr(Number(e.target.value))} style={{ width: '100%' }} />
            </label>
            <div style={{ display: 'flex', gap: 10 }}>
              <button className="pulse-primary-btn" style={{ background: 'var(--pulse-surface-subtle)' }} onClick={() => setShowHoursDialog(false)}>
                Cancel
              </button>
              <button
                className="pulse-primary-btn"
                onClick={() => {
                  saveRoutineConfig(startHr, endHr, db.settings.dailyInsightsEnabled, db.settings.distractionWarningsEnabled);
                  setShowHoursDialog(false);
                }}
              >
                Save
              </button>
            </div>
          </div>
        </div>
      )}

      {showDeleteConfirm && (
        <div className="modal-backdrop" onClick={() => setShowDeleteConfirm(false)}>
          <div className="modal-card" onClick={(e) => e.stopPropagation()}>
            <h2 className="t-title-large" style={{ marginBottom: 8 }}>Delete Historical Data?</h2>
            <p className="t-body-small" style={{ color: 'var(--pulse-text-secondary)', marginBottom: 16 }}>
              This deletes all recorded sessions, transitions, and metrics while preserving your app groups and limits.
            </p>
            <div style={{ display: 'flex', gap: 10 }}>
              <button className="pulse-primary-btn" style={{ background: 'var(--pulse-surface-subtle)' }} onClick={() => setShowDeleteConfirm(false)}>
                Cancel
              </button>
              <button
                className="pulse-primary-btn"
                style={{ background: '#EF4444' }}
                onClick={() => {
                  deleteHistoricalData();
                  setShowDeleteConfirm(false);
                  setStatusMsg('Historical data deleted.');
                }}
              >
                Delete
              </button>
            </div>
          </div>
        </div>
      )}

      {showResetConfirm && (
        <div className="modal-backdrop" onClick={() => setShowResetConfirm(false)}>
          <div className="modal-card" onClick={(e) => e.stopPropagation()}>
            <h2 className="t-title-large" style={{ marginBottom: 8 }}>Reset Everything?</h2>
            <p className="t-body-small" style={{ color: 'var(--pulse-text-secondary)', marginBottom: 16 }}>
              This clears all sessions, app groups, limits, and restarts onboarding.
            </p>
            <div style={{ display: 'flex', gap: 10 }}>
              <button className="pulse-primary-btn" style={{ background: 'var(--pulse-surface-subtle)' }} onClick={() => setShowResetConfirm(false)}>
                Cancel
              </button>
              <button
                className="pulse-primary-btn"
                style={{ background: '#EF4444' }}
                onClick={() => {
                  resetAllSettingsAndData();
                  setShowResetConfirm(false);
                  onResetOnboarding();
                }}
              >
                Reset
              </button>
            </div>
          </div>
        </div>
      )}
    </div>
  );
};
