import React, { useState } from 'react';
import { BarChart3, Brain, Calendar, ExternalLink, Settings } from 'lucide-react';
import { PulseProvider, usePulse } from './data/pulseStore';
import { SplashVideoScreen } from './screens/onboarding/SplashVideoScreen';
import { WelcomeScreen } from './screens/onboarding/WelcomeScreen';
import { PermissionExplainerScreen } from './screens/onboarding/PermissionExplainerScreen';
import { CategoryGuideScreen } from './screens/onboarding/CategoryGuideScreen';
import { AppCategorizationScreen } from './screens/onboarding/AppCategorizationScreen';
import { InitialConfigScreen } from './screens/onboarding/InitialConfigScreen';
import { TodayScreen } from './screens/main/TodayScreen';
import { AppsScreen } from './screens/main/AppsScreen';
import { AppDetailScreen } from './screens/main/AppDetailScreen';
import { AppOpeningBehaviourScreen } from './screens/main/AppOpeningBehaviourScreen';
import { PatternsScreen } from './screens/main/PatternsScreen';
import { ReportsScreen } from './screens/main/ReportsScreen';
import { SettingsScreen } from './screens/main/SettingsScreen';

type Route =
  | { name: 'splash' }
  | { name: 'welcome' }
  | { name: 'permissions' }
  | { name: 'category_guide' }
  | { name: 'categorise' }
  | { name: 'initial_config' }
  | { name: 'today' }
  | { name: 'opening' }
  | { name: 'patterns' }
  | { name: 'reports' }
  | { name: 'settings' }
  | { name: 'apps' }
  | { name: 'manage_categories' }
  | { name: 'app_detail'; packageName: string };

const TAB_ROUTES = ['today', 'opening', 'patterns', 'reports', 'settings'] as const;

const NavHost: React.FC = () => {
  const { db, completeOnboarding } = usePulse();
  const [history, setHistory] = useState<Route[]>([{ name: 'splash' }]);
  const current = history[history.length - 1];

  const navigate = (route: Route) => setHistory((prev) => [...prev, route]);
  const replaceRoot = (route: Route) => setHistory([route]);
  const pop = () => setHistory((prev) => (prev.length > 1 ? prev.slice(0, -1) : prev));

  const showBottomBar = (TAB_ROUTES as readonly string[]).includes(current.name);

  return (
    <div className="app-frame">
      {current.name === 'splash' && (
        <SplashVideoScreen
          onFinished={() =>
            replaceRoot(db.settings.onboardingCompleted ? { name: 'today' } : { name: 'welcome' })
          }
        />
      )}

      {current.name === 'welcome' && (
        <WelcomeScreen onNext={() => navigate({ name: 'permissions' })} />
      )}

      {current.name === 'permissions' && (
        <PermissionExplainerScreen onContinue={() => navigate({ name: 'category_guide' })} />
      )}

      {current.name === 'category_guide' && (
        <CategoryGuideScreen onNext={() => navigate({ name: 'categorise' })} />
      )}

      {current.name === 'categorise' && (
        <AppCategorizationScreen
          isFromSettings={false}
          onComplete={() => {
            completeOnboarding(9, 18, true, true);
            replaceRoot({ name: 'today' });
          }}
        />
      )}

      {current.name === 'initial_config' && (
        <InitialConfigScreen
          onComplete={(s, e, ins, warn) => {
            completeOnboarding(s, e, ins, warn);
            replaceRoot({ name: 'today' });
          }}
        />
      )}

      {current.name === 'today' && (
        <TodayScreen
          onNavigateToApps={() => navigate({ name: 'apps' })}
          onNavigateToManageApps={() => navigate({ name: 'manage_categories' })}
          onNavigateToAppDetail={(pkg) => navigate({ name: 'app_detail', packageName: pkg })}
          onNavigateToTab={(tab) => replaceRoot({ name: tab })}
        />
      )}

      {current.name === 'opening' && (
        <AppOpeningBehaviourScreen
          onNavigateToAppDetail={(pkg) => navigate({ name: 'app_detail', packageName: pkg })}
        />
      )}

      {current.name === 'patterns' && (
        <PatternsScreen
          onNavigateToAppDetail={(pkg) => navigate({ name: 'app_detail', packageName: pkg })}
        />
      )}

      {current.name === 'reports' && (
        <ReportsScreen
          onNavigateToAppDetail={(pkg) => navigate({ name: 'app_detail', packageName: pkg })}
        />
      )}

      {current.name === 'settings' && (
        <SettingsScreen
          onNavigateToAppCategories={() => navigate({ name: 'manage_categories' })}
          onResetOnboarding={() => replaceRoot({ name: 'welcome' })}
        />
      )}

      {current.name === 'apps' && (
        <AppsScreen
          onBack={pop}
          onManageApps={() => navigate({ name: 'manage_categories' })}
          onNavigateToAppDetail={(pkg) => navigate({ name: 'app_detail', packageName: pkg })}
        />
      )}

      {current.name === 'manage_categories' && (
        <AppCategorizationScreen isFromSettings onBack={pop} onComplete={pop} />
      )}

      {current.name === 'app_detail' && (
        <AppDetailScreen packageName={current.packageName} onBack={pop} />
      )}

      {showBottomBar && (
        <nav className="pulse-bottom-bar" aria-label="Primary Navigation">
          {(
            [
              { id: 'today', label: 'Today', Icon: Calendar },
              { id: 'opening', label: 'Opening', Icon: ExternalLink },
              { id: 'patterns', label: 'Patterns', Icon: Brain },
              { id: 'reports', label: 'Reports', Icon: BarChart3 },
              { id: 'settings', label: 'Settings', Icon: Settings },
            ] as const
          ).map(({ id, label, Icon }) => {
            const active = current.name === id;
            return (
              <button
                key={id}
                className={`pulse-nav-item ${active ? 'active' : ''}`}
                onClick={() => replaceRoot({ name: id })}
              >
                <Icon size={20} />
                <span>{label}</span>
              </button>
            );
          })}
        </nav>
      )}
    </div>
  );
};

export const App: React.FC = () => (
  <PulseProvider>
    <NavHost />
  </PulseProvider>
);

export default App;
