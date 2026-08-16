import React, { useEffect, useState } from 'react';
import { 
  Calendar, 
  ChevronLeft, 
  ChevronRight, 
  Clock, 
  Plus, 
  Sparkles, 
  Settings, 
  Trophy, 
  Flame 
} from 'lucide-react';
import { formatDateKey } from '../utils/timeline';
import { GamificationState } from '../types';

interface HeaderProps {
  selectedDate: Date;
  onDateChange: (d: Date) => void;
  onOpenNewRoutine: () => void;
  onOpenTemplates: () => void;
  onOpenSettings: () => void;
  onOpenPhoneGuide: () => void;
  onOpenProfileStats: () => void;
  onOpenCalendarExport: () => void;
  streakCount: number;
  gamification: GamificationState;
}

export const Header: React.FC<HeaderProps> = ({
  selectedDate,
  onDateChange,
  onOpenNewRoutine,
  onOpenTemplates,
  onOpenSettings,
  onOpenPhoneGuide,
  onOpenProfileStats,
  onOpenCalendarExport,
  streakCount,
  gamification,
}) => {
  const [currentTime, setCurrentTime] = useState<Date>(new Date());

  useEffect(() => {
    const timer = setInterval(() => {
      setCurrentTime(new Date());
    }, 1000);
    return () => clearInterval(timer);
  }, []);

  const isToday = formatDateKey(selectedDate) === formatDateKey(new Date());

  const handlePrevDay = () => {
    const prev = new Date(selectedDate);
    prev.setDate(prev.getDate() - 1);
    onDateChange(prev);
  };

  const handleNextDay = () => {
    const next = new Date(selectedDate);
    next.setDate(next.getDate() + 1);
    onDateChange(next);
  };

  const handleTodayClick = () => {
    onDateChange(new Date());
  };

  const formattedDate = selectedDate.toLocaleDateString(undefined, {
    weekday: 'short',
    month: 'short',
    day: 'numeric',
  });

  const unlockedBadgesCount = gamification.badges.filter((b) => b.unlocked).length;

  return (
    <header className="bg-white/90 backdrop-blur-md border-b border-slate-200 sticky top-0 z-30 shadow-xs">
      <div className="max-w-7xl mx-auto px-4 sm:px-6 lg:px-8 py-3.5 flex flex-col md:flex-row md:items-center justify-between gap-3 sm:gap-4">
        {/* Brand & Stats Trigger */}
        <div className="flex items-center justify-between">
          <div className="flex flex-col">
            <div className="flex items-center gap-2">
              <span className="text-[10px] sm:text-[11px] font-bold uppercase tracking-widest text-indigo-600">
                Routine Rhythm
              </span>
              {streakCount > 0 && (
                <button
                  onClick={onOpenProfileStats}
                  className="text-[11px] font-bold px-2 py-0.5 rounded-full bg-amber-50 hover:bg-amber-100 text-amber-800 border border-amber-200 flex items-center gap-1 transition-colors cursor-pointer"
                  title="View streaks and milestone badges"
                >
                  <Flame className="w-3 h-3 text-amber-500 fill-amber-400" />
                  <span>{streakCount}d streak</span>
                </button>
              )}
            </div>
            <div className="flex items-baseline gap-2">
              <h1 className="text-2xl sm:text-3xl font-black tracking-tight text-slate-900 flex items-center">
                Rhythm<span className="text-indigo-600">.</span>
              </h1>
              <span className="text-xs text-slate-400 font-mono hidden sm:inline-flex items-center gap-1">
                <Clock className="w-3 h-3 text-slate-400" />
                {currentTime.toLocaleTimeString([], { hour: '2-digit', minute: '2-digit', second: '2-digit' })}
              </span>
            </div>
          </div>

          {/* Mobile Action Icons */}
          <div className="flex items-center gap-1.5 md:hidden">
            <button
              id="profile-stats-btn-mobile"
              onClick={onOpenProfileStats}
              aria-label="Achievements"
              className="p-2 rounded-xl bg-amber-50 text-amber-700 border border-amber-200 relative"
              title="Gamification & Badges"
            >
              <Trophy className="w-4 h-4" />
              {unlockedBadgesCount > 0 && (
                <span className="absolute -top-1 -right-1 w-4 h-4 bg-indigo-600 text-white text-[9px] font-bold rounded-full flex items-center justify-center">
                  {unlockedBadgesCount}
                </span>
              )}
            </button>
            <button
              id="calendar-export-btn-mobile"
              onClick={onOpenCalendarExport}
              aria-label="Export Calendar"
              className="p-2 rounded-xl bg-slate-100 text-slate-700 hover:text-slate-900 border border-slate-200"
              title="Export to Calendar"
            >
              <Calendar className="w-4 h-4 text-indigo-600" />
            </button>
            <button
              id="settings-btn-mobile"
              onClick={onOpenSettings}
              aria-label="Settings"
              className="p-2 rounded-xl bg-slate-100 text-slate-700 hover:text-slate-900 border border-slate-200"
            >
              <Settings className="w-4 h-4" />
            </button>
          </div>
        </div>

        {/* Date Selector Navigation */}
        <div className="flex items-center justify-between sm:justify-center gap-1 bg-slate-100/90 p-1.5 rounded-2xl border border-slate-200 shadow-2xs">
          <button
            id="prev-day-btn"
            onClick={handlePrevDay}
            className="p-1.5 text-slate-500 hover:text-slate-900 hover:bg-white rounded-xl transition-all shadow-2xs"
            title="Previous Day"
          >
            <ChevronLeft className="w-4 h-4" />
          </button>

          <div className="flex items-center gap-2 px-3 py-1 bg-white rounded-xl shadow-2xs border border-slate-200/60">
            <Calendar className="w-3.5 h-3.5 text-indigo-600" />
            <span className="text-xs sm:text-sm font-bold text-slate-800">{formattedDate}</span>
          </div>

          <button
            id="next-day-btn"
            onClick={handleNextDay}
            className="p-1.5 text-slate-500 hover:text-slate-900 hover:bg-white rounded-xl transition-all shadow-2xs"
            title="Next Day"
          >
            <ChevronRight className="w-4 h-4" />
          </button>

          {!isToday && (
            <button
              id="today-shortcut-btn"
              onClick={handleTodayClick}
              className="ml-1 text-xs font-bold px-2.5 py-1 rounded-xl bg-indigo-50 text-indigo-700 hover:bg-indigo-100 transition-colors"
            >
              Today
            </button>
          )}
        </div>

        {/* Bento Header Badges & Actions Desktop */}
        <div className="hidden md:flex items-center gap-2">
          {/* Achievements & Level Badge */}
          <button
            id="open-profile-stats-btn"
            onClick={onOpenProfileStats}
            className="px-3 py-1.5 bg-amber-50 hover:bg-amber-100 border border-amber-200 rounded-2xl flex items-center gap-2 shadow-2xs transition-colors cursor-pointer"
            title="View Gamification Stats, Streaks, and Milestone Badges"
          >
            <Trophy className="w-4 h-4 text-amber-600" />
            <div className="flex flex-col items-start leading-none">
              <span className="text-[10px] font-bold uppercase tracking-tight text-amber-800">
                Level {gamification.level}
              </span>
              <span className="text-[11px] font-bold text-amber-950 mt-0.5">
                {unlockedBadgesCount} Badges • {gamification.xp} XP
              </span>
            </div>
          </button>

          {/* Calendar Export Button */}
          <button
            id="open-calendar-export-btn"
            onClick={onOpenCalendarExport}
            className="px-3 py-1.5 bg-white hover:bg-slate-50 border border-slate-200 rounded-2xl flex items-center gap-1.5 shadow-2xs text-slate-700 transition-colors text-xs font-bold"
            title="Export routines to Google Calendar or Apple Calendar (.ics)"
          >
            <Calendar className="w-3.5 h-3.5 text-indigo-600" />
            <span>Export Cal</span>
          </button>

          <button
            id="open-templates-btn"
            onClick={onOpenTemplates}
            className="p-2 rounded-xl bg-slate-100 text-slate-700 hover:text-slate-900 hover:bg-slate-200 border border-slate-200 transition-colors"
            title="Starter Templates"
          >
            <Sparkles className="w-4 h-4 text-amber-500" />
          </button>

          <button
            id="open-settings-btn"
            onClick={onOpenSettings}
            className="p-2 rounded-xl bg-slate-100 text-slate-700 hover:text-slate-900 hover:bg-slate-200 border border-slate-200 transition-colors"
            title="Settings & Test Alarm"
          >
            <Settings className="w-4 h-4" />
          </button>

          <button
            id="add-routine-btn"
            onClick={onOpenNewRoutine}
            className="inline-flex items-center gap-1.5 text-xs font-bold px-3.5 py-2 rounded-2xl bg-indigo-600 text-white hover:bg-indigo-700 transition-all shadow-md shadow-indigo-100 active:scale-95"
          >
            <Plus className="w-4 h-4" />
            New Routine
          </button>
        </div>
      </div>
    </header>
  );
};
