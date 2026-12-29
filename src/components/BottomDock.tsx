import React from 'react';
import { Clock, Flame } from 'lucide-react';
import { ActiveTab } from '../types';

interface BottomDockProps {
  activeTab: ActiveTab;
  onChangeTab: (tab: ActiveTab) => void;
  focusLabel: string;
  habitsLabel: string;
}

export const FOCUS_TABS = ['today', 'habits'] as const;

export function BottomDock({
  activeTab,
  onChangeTab,
  focusLabel,
  habitsLabel,
}: BottomDockProps) {
  const tabs = {
    today: { label: focusLabel, Icon: Clock },
    habits: { label: habitsLabel, Icon: Flame },
  };
  return (
    <nav
      aria-label="Primary"
      className="fixed bottom-0 left-0 right-0 z-30 border-t border-black/12 dark:border-white/12 bg-[#FAFAFA]/92 dark:bg-[#050505]/92 backdrop-blur-md pb-safe"
    >
      <div className="mx-auto grid h-[60px] max-w-3xl grid-cols-2 items-center gap-2 px-4 sm:px-6">
        {FOCUS_TABS.map((id) => {
          const { label, Icon } = tabs[id];
          return <button
            key={id}
            type="button"
            aria-current={activeTab === id ? 'page' : undefined}
            onClick={() => onChangeTab(id)}
            className={`min-h-[46px] flex flex-col items-center justify-center gap-1 border transition-all duration-150 active:scale-[0.97] ${
              activeTab === id
                ? 'text-black dark:text-white bg-black/[0.06] dark:bg-white/[0.08] border-black/12 dark:border-white/15'
                : 'text-black/42 hover:text-black/75 dark:text-white/42 dark:hover:text-white/75 border-transparent'
            }`}
          >
            <Icon className="h-[19px] w-[19px]" strokeWidth={activeTab === id ? 2.15 : 1.6} />
            <span className="text-[11px] font-medium tracking-tight whitespace-nowrap">{label}</span>
          </button>;
        })}
      </div>
    </nav>
  );
}
