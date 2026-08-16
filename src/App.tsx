import React, { useState, useEffect, useMemo, useRef } from 'react';
import confetti from 'canvas-confetti';
import { 
  RoutineItem, 
  AppSettings, 
  CompletionRecord, 
  ActivityOccurrence, 
  StreakData,
  GamificationState,
  Badge
} from './types';
import { 
  DEFAULT_ROUTINES, 
  DEFAULT_APP_SETTINGS 
} from './data/defaultTemplates';
import { 
  generateDayTimeline, 
  formatDateKey, 
  formatTimeDisplay 
} from './utils/timeline';
import { 
  INITIAL_GAMIFICATION_STATE, 
  evaluateGamification, 
  fireCelebrationConfetti 
} from './utils/gamification';

import { Header } from './components/Header';
import { NowBanner } from './components/NowBanner';
import { WeeklyOverview } from './components/WeeklyOverview';
import { TimelineItem, IntervalGroupCard } from './components/TimelineItem';
import { RoutineFormModal } from './components/RoutineFormModal';
import { SettingsModal } from './components/SettingsModal';
import { AndroidChecklistModal } from './components/AndroidChecklistModal';
import { TemplatesModal } from './components/TemplatesModal';
import { ProfileStatsModal } from './components/ProfileStatsModal';
import { CalendarExportModal } from './components/CalendarExportModal';
import { NotificationBanner } from './components/NotificationBanner';
import { ActiveNotification, triggerNotificationAlert } from './utils/notifications';

import { 
  Plus, 
  Clock, 
  Layers, 
  Sparkles,
  Trophy,
  Calendar
} from 'lucide-react';
import { sound } from './utils/audio';

const STORAGE_KEY_ROUTINES = 'rhythm_routines_v1';
const STORAGE_KEY_SETTINGS = 'rhythm_settings_v1';
const STORAGE_KEY_COMPLETIONS = 'rhythm_completions_v1';
const STORAGE_KEY_STREAK = 'rhythm_streak_v1';
const STORAGE_KEY_GAMIFICATION = 'rhythm_gamification_v1';

export default function App() {
  // Pure local state initialized from localStorage
  const [routines, setRoutines] = useState<RoutineItem[]>(() => {
    try {
      const saved = localStorage.getItem(STORAGE_KEY_ROUTINES);
      return saved ? JSON.parse(saved) : DEFAULT_ROUTINES;
    } catch {
      return DEFAULT_ROUTINES;
    }
  });

  const [settings, setSettings] = useState<AppSettings>(() => {
    try {
      const saved = localStorage.getItem(STORAGE_KEY_SETTINGS);
      return saved ? JSON.parse(saved) : DEFAULT_APP_SETTINGS;
    } catch {
      return DEFAULT_APP_SETTINGS;
    }
  });

  const [completions, setCompletions] = useState<CompletionRecord>(() => {
    try {
      const saved = localStorage.getItem(STORAGE_KEY_COMPLETIONS);
      return saved ? JSON.parse(saved) : {};
    } catch {
      return {};
    }
  });

  const [streak, setStreak] = useState<StreakData>(() => {
    try {
      const saved = localStorage.getItem(STORAGE_KEY_STREAK);
      return saved ? JSON.parse(saved) : { currentStreak: 3, bestStreak: 7, lastActiveDate: '' };
    } catch {
      return { currentStreak: 3, bestStreak: 7, lastActiveDate: '' };
    }
  });

  const [gamification, setGamification] = useState<GamificationState>(() => {
    try {
      const saved = localStorage.getItem(STORAGE_KEY_GAMIFICATION);
      return saved ? JSON.parse(saved) : INITIAL_GAMIFICATION_STATE;
    } catch {
      return INITIAL_GAMIFICATION_STATE;
    }
  });

  const [selectedDate, setSelectedDate] = useState<Date>(new Date());
  const [filterMode, setFilterMode] = useState<'all' | 'upcoming' | 'completed'>('all');
  const [groupIntervals, setGroupIntervals] = useState<boolean>(true);

  // Modals & UI
  const [editingRoutine, setEditingRoutine] = useState<RoutineItem | null | 'new'>(null);
  const [isSettingsOpen, setIsSettingsOpen] = useState(false);
  const [isPhoneGuideOpen, setIsPhoneGuideOpen] = useState(false);
  const [isTemplatesOpen, setIsTemplatesOpen] = useState(false);
  const [isProfileStatsOpen, setIsProfileStatsOpen] = useState(false);
  const [isCalendarExportOpen, setIsCalendarExportOpen] = useState(false);
  const [activeBanner, setActiveBanner] = useState<ActiveNotification | null>(null);
  const [badgeUnlockedToast, setBadgeUnlockedToast] = useState<Badge | null>(null);

  // Minute ticker for checking alarms
  const [currentNowTime, setCurrentNowTime] = useState<Date>(new Date());
  const firedOccurrencesRef = useRef<Set<string>>(new Set());

  // Save changes to localStorage immediately
  useEffect(() => {
    try {
      localStorage.setItem(STORAGE_KEY_ROUTINES, JSON.stringify(routines));
    } catch {}
  }, [routines]);

  useEffect(() => {
    try {
      localStorage.setItem(STORAGE_KEY_SETTINGS, JSON.stringify(settings));
    } catch {}
  }, [settings]);

  useEffect(() => {
    try {
      localStorage.setItem(STORAGE_KEY_COMPLETIONS, JSON.stringify(completions));
    } catch {}

    // Evaluate gamification when completions change
    const { updatedState, newlyUnlockedBadges } = evaluateGamification(gamification, completions, routines);
    setGamification(updatedState);
    setStreak({
      currentStreak: updatedState.currentStreak,
      bestStreak: updatedState.bestStreak,
      lastActiveDate: updatedState.lastActiveDate,
    });

    if (newlyUnlockedBadges.length > 0) {
      fireCelebrationConfetti();
      sound.playChime('completion');
      setBadgeUnlockedToast(newlyUnlockedBadges[0]);
      setTimeout(() => setBadgeUnlockedToast(null), 5000);
    }
  }, [completions]);

  useEffect(() => {
    try {
      localStorage.setItem(STORAGE_KEY_STREAK, JSON.stringify(streak));
    } catch {}
  }, [streak]);

  useEffect(() => {
    try {
      localStorage.setItem(STORAGE_KEY_GAMIFICATION, JSON.stringify(gamification));
    } catch {}
  }, [gamification]);

  // Generate timeline for the selected date
  const occurrences = useMemo(() => {
    return generateDayTimeline(routines, selectedDate, settings, completions);
  }, [routines, selectedDate, settings, completions]);

  // Real-time alarm scheduler check (runs every 10 seconds)
  useEffect(() => {
    const checkSchedule = () => {
      const now = new Date();
      setCurrentNowTime(now);

      const todayKey = formatDateKey(now);
      const todayOccurrences = generateDayTimeline(routines, now, settings, completions);

      todayOccurrences.forEach((occ) => {
        if (occ.isCompleted) return;
        const diffMs = Math.abs(now.getTime() - occ.scheduledTime.getTime());
        // If scheduled within the last 60 seconds and hasn't fired yet
        if (diffMs <= 60 * 1000 && !firedOccurrencesRef.current.has(`${todayKey}_${occ.id}`)) {
          firedOccurrencesRef.current.add(`${todayKey}_${occ.id}`);
          triggerNotificationAlert(
            `🔔 ${occ.title}`,
            occ.description || `Routine scheduled for ${formatTimeDisplay(occ.scheduledTime)}`,
            occ.category,
            settings,
            (notif) => setActiveBanner(notif),
            false,
            occ.priority === 'urgent'
          );
        }
      });
    };

    const interval = setInterval(checkSchedule, 10000);
    return () => clearInterval(interval);
  }, [routines, settings, completions]);

  // Toggle completion
  const handleToggleComplete = (occurrenceId: string) => {
    const dateKey = formatDateKey(selectedDate);
    const dayRecord = { ...(completions[dateKey] || {}) };
    const nextState = !dayRecord[occurrenceId];
    dayRecord[occurrenceId] = nextState;

    const newCompletions = {
      ...completions,
      [dateKey]: dayRecord,
    };
    setCompletions(newCompletions);

    // If completed all today tasks
    const isToday = dateKey === formatDateKey(new Date());
    if (isToday && nextState) {
      const todayOccurrences = generateDayTimeline(routines, selectedDate, settings, newCompletions);
      const allDone = todayOccurrences.length > 0 && todayOccurrences.every((o) => o.isCompleted);
      
      if (allDone) {
        fireCelebrationConfetti();
      }
    }
  };

  // Snooze
  const handleSnooze = (occurrenceId: string, mins: number) => {
    triggerNotificationAlert(
      '⏰ Routine Snoozed',
      `Snoozed for ${mins} minutes. Reminder will alert you shortly.`,
      'general',
      settings,
      (notif) => setActiveBanner(notif),
      true
    );
  };

  // Edit / Delete / Save Routine
  const handleSaveRoutine = (routine: RoutineItem) => {
    if (editingRoutine === 'new') {
      setRoutines((prev) => [...prev, routine]);
    } else {
      setRoutines((prev) => prev.map((r) => (r.id === routine.id ? routine : r)));
    }
    setEditingRoutine(null);
  };

  const handleDeleteRoutine = (routineId: string) => {
    if (confirm('Are you sure you want to delete this routine?')) {
      setRoutines((prev) => prev.filter((r) => r.id !== routineId));
    }
  };

  const handleApplyTemplate = (newRoutines: Omit<RoutineItem, 'id' | 'createdAt'>[]) => {
    const created: RoutineItem[] = newRoutines.map((r, i) => ({
      ...r,
      id: `routine-tmpl-${Date.now()}-${i}`,
      createdAt: Date.now() + i,
    }));
    setRoutines(created);
  };

  const handleResetDefaults = () => {
    setRoutines(DEFAULT_ROUTINES);
    setSettings(DEFAULT_APP_SETTINGS);
    setCompletions({});
    setGamification(INITIAL_GAMIFICATION_STATE);
  };

  // Filtered timeline occurrences
  const filteredOccurrences = useMemo(() => {
    const nowTime = currentNowTime.getTime();
    if (filterMode === 'completed') {
      return occurrences.filter((o) => o.isCompleted);
    }
    if (filterMode === 'upcoming') {
      return occurrences.filter((o) => !o.isCompleted && o.scheduledTime.getTime() >= nowTime - 10 * 60 * 1000);
    }
    return occurrences;
  }, [occurrences, filterMode, currentNowTime]);

  // Group interval nudges if enabled
  const renderedTimelineContent = useMemo(() => {
    if (!groupIntervals) {
      return filteredOccurrences.map((occ) => {
        const isNow = Math.abs(currentNowTime.getTime() - occ.scheduledTime.getTime()) < 10 * 60 * 1000;
        return (
          <TimelineItem
            key={occ.id}
            occurrence={occ}
            onToggleComplete={handleToggleComplete}
            onEditRoutine={(id) => {
              const target = routines.find((r) => r.id === id);
              if (target) setEditingRoutine(target);
            }}
            onDeleteRoutine={handleDeleteRoutine}
            onSnooze={handleSnooze}
            isNow={isNow}
          />
        );
      });
    }

    // Grouping logic: group consecutive interval occurrences belonging to the same routineId
    const elements: React.ReactNode[] = [];
    let currentIntervalGroup: ActivityOccurrence[] = [];
    let currentRoutineId: string | null = null;

    const flushGroup = () => {
      if (currentIntervalGroup.length > 0) {
        if (currentIntervalGroup.length === 1) {
          const occ = currentIntervalGroup[0];
          const isNow = Math.abs(currentNowTime.getTime() - occ.scheduledTime.getTime()) < 10 * 60 * 1000;
          elements.push(
            <TimelineItem
              key={occ.id}
              occurrence={occ}
              onToggleComplete={handleToggleComplete}
              onEditRoutine={(id) => {
                const target = routines.find((r) => r.id === id);
                if (target) setEditingRoutine(target);
              }}
              onDeleteRoutine={handleDeleteRoutine}
              onSnooze={handleSnooze}
              isNow={isNow}
            />
          );
        } else {
          elements.push(
            <IntervalGroupCard
              key={`group-${currentRoutineId}-${currentIntervalGroup[0].id}`}
              title={currentIntervalGroup[0].title}
              category={currentIntervalGroup[0].category}
              occurrences={currentIntervalGroup}
              onToggleComplete={handleToggleComplete}
              onEditRoutine={(id) => {
                const target = routines.find((r) => r.id === id);
                if (target) setEditingRoutine(target);
              }}
              onDeleteRoutine={handleDeleteRoutine}
              onSnooze={handleSnooze}
              currentNowTime={currentNowTime}
            />
          );
        }
        currentIntervalGroup = [];
        currentRoutineId = null;
      }
    };

    filteredOccurrences.forEach((occ) => {
      if (occ.type === 'interval') {
        if (currentRoutineId === occ.routineId) {
          currentIntervalGroup.push(occ);
        } else {
          flushGroup();
          currentRoutineId = occ.routineId;
          currentIntervalGroup = [occ];
        }
      } else {
        flushGroup();
        const isNow = Math.abs(currentNowTime.getTime() - occ.scheduledTime.getTime()) < 10 * 60 * 1000;
        elements.push(
          <TimelineItem
            key={occ.id}
            occurrence={occ}
            onToggleComplete={handleToggleComplete}
            onEditRoutine={(id) => {
              const target = routines.find((r) => r.id === id);
              if (target) setEditingRoutine(target);
            }}
            onDeleteRoutine={handleDeleteRoutine}
            onSnooze={handleSnooze}
            isNow={isNow}
          />
        );
      }
    });

    flushGroup();
    return elements;
  }, [filteredOccurrences, groupIntervals, currentNowTime, routines]);

  const completedCount = occurrences.filter((o) => o.isCompleted).length;
  const upcomingCount = occurrences.filter((o) => !o.isCompleted).length;

  return (
    <div className="min-h-screen bg-slate-50 text-slate-900 font-sans selection:bg-indigo-500/20 selection:text-indigo-900">
      {/* Heads-up Toast Notifications */}
      <NotificationBanner
        notification={activeBanner}
        onDismiss={() => setActiveBanner(null)}
        onComplete={() => {
          const firstUncompleted = occurrences.find((o) => !o.isCompleted);
          if (firstUncompleted) handleToggleComplete(firstUncompleted.id);
        }}
        onSnooze={(mins) => handleSnooze('banner', mins)}
      />

      {/* Badge Unlocked Floating Toast */}
      {badgeUnlockedToast && (
        <div 
          onClick={() => setIsProfileStatsOpen(true)}
          className="fixed top-20 right-4 sm:right-8 z-50 p-4 rounded-3xl bg-linear-to-r from-indigo-900 to-slate-900 text-white shadow-2xl border border-indigo-400/40 flex items-center gap-3.5 max-w-sm cursor-pointer animate-bounce"
        >
          <div className="w-12 h-12 rounded-2xl bg-amber-400 text-slate-950 font-black text-2xl flex items-center justify-center shrink-0 shadow-md">
            {badgeUnlockedToast.icon}
          </div>
          <div>
            <div className="flex items-center gap-1.5">
              <span className="text-[10px] font-bold uppercase tracking-wider text-amber-300">
                Milestone Unlocked!
              </span>
              <Trophy className="w-3 h-3 text-amber-400" />
            </div>
            <h4 className="text-sm font-bold text-white">{badgeUnlockedToast.name}</h4>
            <p className="text-[11px] text-indigo-200 mt-0.5">{badgeUnlockedToast.description}</p>
          </div>
        </div>
      )}

      {/* Main Header */}
      <Header
        selectedDate={selectedDate}
        onDateChange={setSelectedDate}
        onOpenNewRoutine={() => setEditingRoutine('new')}
        onOpenTemplates={() => setIsTemplatesOpen(true)}
        onOpenSettings={() => setIsSettingsOpen(true)}
        onOpenPhoneGuide={() => setIsPhoneGuideOpen(true)}
        onOpenProfileStats={() => setIsProfileStatsOpen(true)}
        onOpenCalendarExport={() => setIsCalendarExportOpen(true)}
        streakCount={streak.currentStreak}
        gamification={gamification}
      />

      {/* Main Content Container */}
      <main className="max-w-5xl mx-auto px-4 sm:px-6 py-6 space-y-6">
        {/* Weekly Consistency Bar */}
        <WeeklyOverview
          selectedDate={selectedDate}
          onSelectDate={setSelectedDate}
          routines={routines}
          settings={settings}
          completions={completions}
          streakCount={streak.currentStreak}
        />

        {/* Live "Now" & Radar Banner */}
        <NowBanner
          occurrences={occurrences}
          onToggleComplete={handleToggleComplete}
          settings={settings}
          selectedDate={selectedDate}
          onOpenNewRoutine={() => setEditingRoutine('new')}
        />

        {/* Timeline Control Header & Filter Tabs */}
        <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-3 pb-3 border-b border-slate-200">
          <div className="flex items-center gap-3">
            <h2 className="text-base sm:text-lg font-bold text-slate-900 tracking-tight flex items-center gap-2">
              <span>Today's Timeline</span>
              <span className="text-xs font-mono font-bold px-2.5 py-0.5 rounded-full bg-indigo-50 text-indigo-700 border border-indigo-200">
                {occurrences.length} activities
              </span>
            </h2>
          </div>

          <div className="flex flex-wrap items-center gap-2">
            {/* Filter Tabs */}
            <div className="flex items-center p-1 rounded-2xl bg-white border border-slate-200 shadow-xs text-xs">
              <button
                id="filter-all-btn"
                onClick={() => setFilterMode('all')}
                className={`px-3 py-1.5 rounded-xl font-bold transition-all ${
                  filterMode === 'all'
                    ? 'bg-indigo-600 text-white shadow-xs'
                    : 'text-slate-500 hover:text-slate-900'
                }`}
              >
                All ({occurrences.length})
              </button>
              <button
                id="filter-upcoming-btn"
                onClick={() => setFilterMode('upcoming')}
                className={`px-3 py-1.5 rounded-xl font-bold transition-all ${
                  filterMode === 'upcoming'
                    ? 'bg-indigo-600 text-white shadow-xs'
                    : 'text-slate-500 hover:text-slate-900'
                }`}
              >
                Upcoming ({upcomingCount})
              </button>
              <button
                id="filter-completed-btn"
                onClick={() => setFilterMode('completed')}
                className={`px-3 py-1.5 rounded-xl font-bold transition-all ${
                  filterMode === 'completed'
                    ? 'bg-indigo-600 text-white shadow-xs'
                    : 'text-slate-500 hover:text-slate-900'
                }`}
              >
                Completed ({completedCount})
              </button>
            </div>

            {/* Group Interval Nudges toggle */}
            <button
              id="toggle-group-intervals-btn"
              onClick={() => setGroupIntervals(!groupIntervals)}
              className={`px-3 py-1.5 rounded-2xl border text-xs font-bold flex items-center gap-1.5 transition-all shadow-xs ${
                groupIntervals
                  ? 'bg-indigo-50 border-indigo-300 text-indigo-700'
                  : 'bg-white border-slate-200 text-slate-600 hover:bg-slate-50'
              }`}
              title="Group recurring interval nudges into expandable accordion cards"
            >
              <Layers className="w-3.5 h-3.5" />
              {groupIntervals ? 'Grouped Nudges' : 'Flat Timeline'}
            </button>

            {/* Quick Export to Calendar Button */}
            <button
              id="main-calendar-export-btn"
              onClick={() => setIsCalendarExportOpen(true)}
              className="px-3 py-1.5 rounded-2xl bg-white hover:bg-slate-50 border border-slate-200 text-xs font-bold flex items-center gap-1.5 shadow-xs text-slate-700 transition-colors"
              title="Export to Google Calendar or .ics"
            >
              <Calendar className="w-3.5 h-3.5 text-indigo-600" />
              <span className="hidden sm:inline">Export</span>
            </button>
          </div>
        </div>

        {/* Chronological Timeline Cards */}
        {occurrences.length === 0 ? (
          <div className="p-8 sm:p-12 text-center rounded-3xl bg-white border border-dashed border-slate-300 my-4 space-y-4 shadow-xs">
            <div className="w-12 h-12 rounded-2xl bg-indigo-50 border border-indigo-100 text-indigo-600 flex items-center justify-center mx-auto shadow-xs">
              <Clock className="w-6 h-6" />
            </div>
            <div>
              <h3 className="text-base font-bold text-slate-900">No routines scheduled for this day</h3>
              <p className="text-xs text-slate-500 max-w-md mx-auto mt-1">
                Add fixed alarms, anchor routines relative to wake/sleep, or load a preset blueprint to kickstart your schedule.
              </p>
            </div>
            <div className="flex items-center justify-center gap-3 pt-2">
              <button
                id="empty-create-routine-btn"
                onClick={() => setEditingRoutine('new')}
                className="px-4 py-2 rounded-2xl bg-indigo-600 hover:bg-indigo-700 text-white text-xs font-bold flex items-center gap-1.5 shadow-xs"
              >
                <Plus className="w-4 h-4" />
                Create Routine
              </button>
              <button
                id="empty-templates-btn"
                onClick={() => setIsTemplatesOpen(true)}
                className="px-4 py-2 rounded-2xl bg-white hover:bg-slate-50 text-slate-700 text-xs font-bold flex items-center gap-1.5 border border-slate-200 shadow-xs"
              >
                <Sparkles className="w-3.5 h-3.5 text-indigo-600" />
                Explore Templates
              </button>
            </div>
          </div>
        ) : filteredOccurrences.length === 0 ? (
          <div className="p-8 text-center rounded-3xl bg-white border border-slate-200 my-4 text-xs text-slate-500 shadow-xs">
            No routines match the current "{filterMode}" filter.
          </div>
        ) : (
          <div className="space-y-3 relative">
            {/* Timeline vertical guide line on left */}
            <div className="absolute left-[38px] sm:left-[43px] top-4 bottom-4 w-px bg-slate-200 -z-0 pointer-events-none hidden sm:block" />
            {renderedTimelineContent}
          </div>
        )}

        {/* Quick Floating Add Button for Mobile */}
        <button
          id="mobile-fab-add-routine"
          onClick={() => setEditingRoutine('new')}
          className="md:hidden fixed bottom-6 right-6 w-14 h-14 rounded-2xl bg-indigo-600 text-white shadow-xl shadow-indigo-600/30 flex items-center justify-center font-bold text-xl active:scale-95 transition-transform z-40 border border-indigo-500"
          aria-label="Add new routine"
        >
          <Plus className="w-6 h-6 stroke-[2.5]" />
        </button>
      </main>

      {/* Modals */}
      {editingRoutine && (
        <RoutineFormModal
          initialRoutine={editingRoutine === 'new' ? null : editingRoutine}
          onSave={handleSaveRoutine}
          onClose={() => setEditingRoutine(null)}
          wakeTime={settings.wakeTime}
          sleepTime={settings.sleepTime}
        />
      )}

      {isSettingsOpen && (
        <SettingsModal
          settings={settings}
          onUpdateSettings={setSettings}
          onClose={() => setIsSettingsOpen(false)}
          onOpenPhoneGuide={() => {
            setIsSettingsOpen(false);
            setIsPhoneGuideOpen(true);
          }}
          routines={routines}
          onImportRoutines={(imported) => setRoutines(imported)}
          onResetDefaults={handleResetDefaults}
          onTriggerBanner={(notif) => setActiveBanner(notif)}
        />
      )}

      {isPhoneGuideOpen && (
        <AndroidChecklistModal onClose={() => setIsPhoneGuideOpen(false)} />
      )}

      {isTemplatesOpen && (
        <TemplatesModal
          onApplyTemplate={handleApplyTemplate}
          onClose={() => setIsTemplatesOpen(false)}
        />
      )}

      <ProfileStatsModal
        isOpen={isProfileStatsOpen}
        onClose={() => setIsProfileStatsOpen(false)}
        gamification={gamification}
        onOpenCalendarExport={() => {
          setIsProfileStatsOpen(false);
          setIsCalendarExportOpen(true);
        }}
      />

      <CalendarExportModal
        isOpen={isCalendarExportOpen}
        onClose={() => setIsCalendarExportOpen(false)}
        occurrences={occurrences}
        routines={routines}
        settings={settings}
        selectedDate={selectedDate}
      />
    </div>
  );
}
