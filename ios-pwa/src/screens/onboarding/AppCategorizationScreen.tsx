import React, { useMemo, useState } from 'react';
import { ArrowLeft, Plus, Search, X } from 'lucide-react';
import {
  APP_CATEGORIES,
  AppCategory,
  AppEntity,
  CATEGORY_LABELS,
} from '../../domain/models';
import { AppIconAvatar, PulsePrimaryButton, categoryColor } from '../../components/PulseComponents';
import { usePulse } from '../../data/pulseStore';

export const AppCategorizationScreen: React.FC<{
  isFromSettings?: boolean;
  onBack?: () => void;
  onComplete: () => void;
}> = ({ isFromSettings = false, onBack, onComplete }) => {
  const { db, saveApps, addCustomApp } = usePulse();
  const [appsList, setAppsList] = useState<AppEntity[]>(() => [...db.apps]);
  const [searchQuery, setSearchQuery] = useState('');
  const [filterCat, setFilterCat] = useState<AppCategory | 'ALL'>('ALL');
  const [selectedPackages, setSelectedPackages] = useState<Set<string>>(new Set());
  const [newAppName, setNewAppName] = useState('');

  const filteredApps = useMemo(() => {
    const q = searchQuery.trim().toLowerCase();
    return appsList.filter((a) => {
      if (filterCat !== 'ALL' && a.category !== filterCat) return false;
      if (q && !a.appName.toLowerCase().includes(q) && !a.packageName.toLowerCase().includes(q)) return false;
      return true;
    });
  }, [appsList, searchQuery, filterCat]);

  const setAppCategory = (pkg: string, cat: AppCategory) => {
    setAppsList((prev) => prev.map((a) => (a.packageName === pkg ? { ...a, category: cat } : a)));
  };

  const toggleSelected = (pkg: string) => {
    setSelectedPackages((prev) => {
      const next = new Set(prev);
      if (next.has(pkg)) next.delete(pkg);
      else next.add(pkg);
      return next;
    });
  };

  const bulkMove = (cat: AppCategory) => {
    setAppsList((prev) =>
      prev.map((a) => (selectedPackages.has(a.packageName) ? { ...a, category: cat } : a))
    );
    setSelectedPackages(new Set());
  };

  const handleAddCustom = () => {
    const clean = newAppName.trim();
    if (!clean) return;
    addCustomApp(clean);
    const pkg = 'ios.custom.' + clean.toLowerCase().replace(/[^a-z0-9]+/g, '.');
    if (!appsList.some((a) => a.packageName === pkg)) {
      setAppsList((prev) => [
        { packageName: pkg, appName: clean, category: 'UTILITY', isTracked: true },
        ...prev,
      ]);
    }
    setNewAppName('');
  };

  const handleSave = () => {
    saveApps(appsList);
    onComplete();
  };

  return (
    <div className="screen-scroll no-bottom-bar" style={{ gap: 12 }}>
      {isFromSettings ? (
        <div style={{ display: 'flex', alignItems: 'center', gap: 12 }}>
          <button className="circle-back-btn" onClick={onBack} aria-label="Back">
            <ArrowLeft size={18} />
          </button>
          <div>
            <div className="t-title-large">App Groups</div>
            <div className="t-body-small" style={{ color: 'var(--pulse-text-secondary)' }}>
              Productive, Normal, Social, or Distraction
            </div>
          </div>
        </div>
      ) : (
        <div>
          <div className="t-label-small" style={{ color: 'var(--pulse-accent-blue)', letterSpacing: 1 }}>
            CHOOSE YOUR APPS
          </div>
          <h1 className="t-display-small" style={{ marginTop: 4 }}>Put apps in the right group.</h1>
          <p className="t-body-small" style={{ color: 'var(--pulse-text-secondary)', marginTop: 4 }}>
            Tap a group pill on any app, or check multiple apps to move them together.
          </p>
        </div>
      )}

      <div className="search-box">
        <Search size={16} color="var(--pulse-text-tertiary)" />
        <input
          value={searchQuery}
          onChange={(e) => setSearchQuery(e.target.value)}
          placeholder="Search installed applications..."
        />
        {searchQuery && (
          <button
            onClick={() => setSearchQuery('')}
            style={{ background: 'none', border: 'none', color: 'var(--pulse-text-secondary)', cursor: 'pointer' }}
          >
            <X size={16} />
          </button>
        )}
      </div>

      {/* Add custom iOS app */}
      <div style={{ display: 'flex', gap: 8 }}>
        <div className="search-box" style={{ flex: 1, height: 40 }}>
          <input
            value={newAppName}
            onChange={(e) => setNewAppName(e.target.value)}
            onKeyDown={(e) => e.key === 'Enter' && handleAddCustom()}
            placeholder="Add another iPhone app (e.g. Duolingo)..."
          />
        </div>
        <button
          onClick={handleAddCustom}
          style={{
            height: 40,
            padding: '0 12px',
            borderRadius: 12,
            border: '1px solid var(--pulse-border)',
            background: 'var(--pulse-surface)',
            color: 'var(--pulse-accent-blue)',
            fontWeight: 600,
            fontSize: 13,
            display: 'flex',
            alignItems: 'center',
            gap: 4,
            cursor: 'pointer',
          }}
        >
          <Plus size={15} /> Add
        </button>
      </div>

      <div className="chip-row">
        <button className={`filter-chip ${filterCat === 'ALL' ? 'active' : ''}`} onClick={() => setFilterCat('ALL')}>
          All
        </button>
        {APP_CATEGORIES.map((c) => (
          <button
            key={c}
            className={`filter-chip ${filterCat === c ? 'active' : ''}`}
            onClick={() => setFilterCat(c)}
          >
            {CATEGORY_LABELS[c]}
          </button>
        ))}
      </div>

      {selectedPackages.size > 0 && (
        <div
          style={{
            background: 'var(--pulse-surface-subtle)',
            border: '1px solid var(--pulse-border)',
            borderRadius: 14,
            padding: 12,
            display: 'flex',
            flexDirection: 'column',
            gap: 8,
          }}
        >
          <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', fontSize: 12.5 }}>
            <strong>Move {selectedPackages.size} selected into:</strong>
            <button
              onClick={() => setSelectedPackages(new Set())}
              style={{ background: 'none', border: 'none', color: '#EA580C', fontWeight: 600, cursor: 'pointer' }}
            >
              Clear
            </button>
          </div>
          <div className="chip-row">
            {APP_CATEGORIES.map((c) => (
              <button
                key={c}
                onClick={() => bulkMove(c)}
                style={{
                  padding: '5px 11px',
                  borderRadius: 999,
                  border: `1px solid ${categoryColor(c)}`,
                  background: `${categoryColor(c)}22`,
                  color: categoryColor(c),
                  fontSize: 12,
                  fontWeight: 600,
                  cursor: 'pointer',
                }}
              >
                {CATEGORY_LABELS[c]}
              </button>
            ))}
          </div>
        </div>
      )}

      <div
        style={{
          background: 'var(--pulse-surface)',
          border: '1px solid var(--pulse-border)',
          borderRadius: 16,
          overflow: 'hidden',
        }}
      >
        {filteredApps.map((app, idx) => {
          const tint = categoryColor(app.category);
          return (
            <div
              key={app.packageName}
              style={{
                padding: '12px 14px',
                borderTop: idx > 0 ? '1px solid var(--pulse-border)' : 'none',
                display: 'flex',
                alignItems: 'center',
                gap: 10,
              }}
            >
              <input
                type="checkbox"
                checked={selectedPackages.has(app.packageName)}
                onChange={() => toggleSelected(app.packageName)}
                style={{ width: 17, height: 17, accentColor: '#22C55E', cursor: 'pointer' }}
              />
              <AppIconAvatar appName={app.appName} tintColor={tint} size={34} />
              <div style={{ flex: 1, minWidth: 0 }}>
                <div className="t-title-small" style={{ whiteSpace: 'nowrap', overflow: 'hidden', textOverflow: 'ellipsis' }}>
                  {app.appName}
                </div>
                <div style={{ display: 'grid', gridTemplateColumns: '1fr 1fr', gap: 5, marginTop: 6 }}>
                  {APP_CATEGORIES.map((c) => {
                    const active = app.category === c;
                    const cc = categoryColor(c);
                    return (
                      <button
                        key={c}
                        onClick={() => setAppCategory(app.packageName, c)}
                        style={{
                          padding: '4px 6px',
                          borderRadius: 8,
                          border: `1px solid ${active ? cc : 'var(--pulse-border)'}`,
                          background: active ? `${cc}24` : 'var(--pulse-surface-subtle)',
                          color: active ? cc : 'var(--pulse-text-secondary)',
                          fontSize: 11,
                          fontWeight: active ? 700 : 500,
                          cursor: 'pointer',
                        }}
                      >
                        {CATEGORY_LABELS[c]}
                      </button>
                    );
                  })}
                </div>
              </div>
            </div>
          );
        })}
      </div>

      <PulsePrimaryButton
        text={isFromSettings ? 'Save App Groups' : 'Complete setup'}
        onClick={handleSave}
      />
    </div>
  );
};
