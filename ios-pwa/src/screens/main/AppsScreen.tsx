import React, { useMemo, useState } from 'react';
import { ArrowLeft, Plus, Search, X } from 'lucide-react';
import { APP_CATEGORIES, AppCategory, CATEGORY_LABELS, formatDurationShort, localEpochDay } from '../../domain/models';
import { AppIconAvatar, EmptyState, categoryColor } from '../../components/PulseComponents';
import { usePulse } from '../../data/pulseStore';

export const AppsScreen: React.FC<{
  onBack: () => void;
  onManageApps: () => void;
  onNavigateToAppDetail: (pkg: string) => void;
}> = ({ onBack, onManageApps, onNavigateToAppDetail }) => {
  const { db, todayAppStats, todayDay } = usePulse();
  const [filterCat, setFilterCat] = useState<AppCategory | 'ALL'>('ALL');
  const [searchQuery, setSearchQuery] = useState('');

  const filtered = useMemo(() => {
    const q = searchQuery.trim().toLowerCase();
    return todayAppStats.filter((s) => {
      if (filterCat !== 'ALL' && s.category !== filterCat) return false;
      if (q && !s.appName.toLowerCase().includes(q)) return false;
      return true;
    });
  }, [todayAppStats, filterCat, searchQuery]);

  const sparklineFor = (pkg: string) => {
    const pts: number[] = [];
    for (let i = 6; i >= 0; i--) {
      const d = todayDay - i;
      const ms = db.sessions
        .filter((s) => s.packageName === pkg && s.sessionDate === d)
        .reduce((a, s) => a + s.duration, 0);
      pts.push(ms / 60_000);
    }
    const mx = Math.max(10, ...pts);
    return pts.map((v, idx) => `${(idx / 6) * 56},${22 - Math.round((v / mx) * 18)}`).join(' ');
  };

  return (
    <div className="screen-scroll no-bottom-bar">
      <div style={{ display: 'flex', alignItems: 'center', justifyContent: 'space-between', gap: 10 }}>
        <div style={{ display: 'flex', alignItems: 'center', gap: 10 }}>
          <button className="circle-back-btn" onClick={onBack} aria-label="Back">
            <ArrowLeft size={18} />
          </button>
          <div>
            <div className="t-title-large">Your applications</div>
            <div className="t-body-small" style={{ color: 'var(--pulse-text-secondary)' }}>
              Understand where your attention goes.
            </div>
          </div>
        </div>

        <button
          onClick={onManageApps}
          style={{
            padding: '6px 11px',
            borderRadius: 999,
            border: '1px solid var(--pulse-border)',
            background: 'var(--pulse-surface)',
            color: 'var(--pulse-accent-blue)',
            fontSize: 12,
            fontWeight: 600,
            display: 'flex',
            alignItems: 'center',
            gap: 4,
            cursor: 'pointer',
            whiteSpace: 'nowrap',
          }}
        >
          <Plus size={14} /> Add / Manage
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

      <div className="search-box" style={{ height: 42 }}>
        <Search size={16} color="var(--pulse-text-tertiary)" />
        <input
          value={searchQuery}
          onChange={(e) => setSearchQuery(e.target.value)}
          placeholder="Search applications..."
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

      {filtered.length === 0 ? (
        <EmptyState
          title="No usage recorded today"
          subtitle="Record or start a session on the Today tab to see per-app breakdowns."
        />
      ) : (
        <div
          style={{
            background: 'var(--pulse-surface)',
            border: '1px solid var(--pulse-border)',
            borderRadius: 16,
            overflow: 'hidden',
          }}
        >
          {filtered.map((stat, idx) => {
            const tint = categoryColor(stat.category);
            return (
              <div
                key={stat.packageName}
                onClick={() => onNavigateToAppDetail(stat.packageName)}
                style={{
                  padding: '13px 14px',
                  borderTop: idx > 0 ? '1px solid var(--pulse-border)' : 'none',
                  display: 'flex',
                  alignItems: 'center',
                  gap: 12,
                  cursor: 'pointer',
                }}
              >
                <AppIconAvatar appName={stat.appName} tintColor={tint} size={38} />
                <div style={{ flex: 1, minWidth: 0 }}>
                  <div className="t-title-small">{stat.appName}</div>
                  <div className="t-body-small" style={{ color: 'var(--pulse-text-secondary)' }}>
                    {CATEGORY_LABELS[stat.category]} · {formatDurationShort(stat.totalDurationMillis)}
                  </div>
                </div>
                <div style={{ textAlign: 'right', display: 'flex', flexDirection: 'column', alignItems: 'flex-end', gap: 3 }}>
                  <svg width="56" height="24" viewBox="0 0 56 24">
                    <polyline fill="none" stroke={tint} strokeWidth="2" points={sparklineFor(stat.packageName)} />
                  </svg>
                  <span className="t-label-small" style={{ color: 'var(--pulse-text-tertiary)' }}>
                    {stat.sessionCount} sessions
                  </span>
                </div>
              </div>
            );
          })}
        </div>
      )}
    </div>
  );
};
