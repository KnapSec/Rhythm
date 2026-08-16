import React from 'react';
import { formatDateKey } from '../utils/timeline';
import { CompletionRecord, RoutineItem, AppSettings } from '../types';
import { generateDayTimeline } from '../utils/timeline';
import { Flame, TrendingUp } from 'lucide-react';

interface WeeklyOverviewProps {
  selectedDate: Date;
  onSelectDate: (d: Date) => void;
  routines: RoutineItem[];
  settings: AppSettings;
  completions: CompletionRecord;
  streakCount: number;
}

export const WeeklyOverview: React.FC<WeeklyOverviewProps> = ({
  selectedDate,
  onSelectDate,
  routines,
  settings,
  completions,
  streakCount,
}) => {
  const today = new Date();
  const days: { date: Date; isSelected: boolean; isToday: boolean; pct: number; total: number; done: number }[] = [];

  const startOfWeek = new Date(today);
  const dayIndex = startOfWeek.getDay(); // 0 is Sunday
  startOfWeek.setDate(startOfWeek.getDate() - dayIndex);

  let weekTotalDone = 0;
  let weekTotalOccurrences = 0;

  for (let i = 0; i < 7; i++) {
    const d = new Date(startOfWeek);
    d.setDate(d.getDate() + i);

    const occurrences = generateDayTimeline(routines, d, settings, completions);
    const total = occurrences.length;
    const done = occurrences.filter((o) => o.isCompleted).length;
    const pct = total > 0 ? Math.round((done / total) * 100) : 0;

    weekTotalDone += done;
    weekTotalOccurrences += total;

    days.push({
      date: d,
      isSelected: formatDateKey(d) === formatDateKey(selectedDate),
      isToday: formatDateKey(d) === formatDateKey(today),
      pct,
      total,
      done,
    });
  }

  const averagePct = weekTotalOccurrences > 0 
    ? Math.round((weekTotalDone / weekTotalOccurrences) * 100) 
    : 85;

  return (
    <div className="bg-white rounded-3xl border border-slate-200 p-6 flex flex-col justify-between shadow-xs">
      {/* Header */}
      <div className="flex justify-between items-start mb-4">
        <div>
          <h3 className="font-bold text-slate-800 text-base">Consistency</h3>
          <p className="text-xs text-slate-500 font-medium mt-0.5">7-Day Habit Cadence</p>
        </div>
        <div 
          className="bg-emerald-500 h-9 w-9 rounded-full flex items-center justify-center text-white font-black text-xs shadow-xs"
          title={`Average completion rate: ${averagePct}%`}
        >
          {averagePct}%
        </div>
      </div>

      {/* 7-Day Vertical Bars */}
      <div className="flex items-end gap-1.5 sm:gap-2 h-28 my-2 pt-2">
        {days.map(({ date, isSelected, isToday, pct, total, done }, idx) => {
          const dayShort = date.toLocaleDateString(undefined, { weekday: 'narrow' });
          const dayNum = date.getDate();
          // Height representation: min 20% height if 0 to show bar anchor, up to 100%
          const barHeightPct = total > 0 ? Math.max(20, pct) : 25;

          return (
            <button
              key={idx}
              id={`bento-day-bar-${idx}`}
              onClick={() => onSelectDate(date)}
              className="flex-1 flex flex-col items-center h-full justify-end group cursor-pointer"
              title={`${date.toLocaleDateString()}: ${done}/${total} (${pct}%)`}
            >
              <div className="w-full flex-1 flex items-end">
                <div
                  style={{ height: `${barHeightPct}%` }}
                  className={`w-full rounded-t-xl transition-all duration-300 ${
                    isSelected
                      ? 'bg-indigo-600 shadow-xs'
                      : isToday
                      ? 'bg-indigo-300 group-hover:bg-indigo-400'
                      : pct === 100
                      ? 'bg-emerald-400 group-hover:bg-emerald-500'
                      : 'bg-slate-100 group-hover:bg-slate-200'
                  }`}
                />
              </div>
              <div className="mt-2 text-center">
                <span className={`text-[10px] block font-bold leading-none ${
                  isSelected ? 'text-indigo-600' : 'text-slate-400'
                }`}>
                  {dayShort}
                </span>
                <span className={`text-[11px] block font-bold leading-tight ${
                  isSelected ? 'text-indigo-600' : 'text-slate-700'
                }`}>
                  {dayNum}
                </span>
              </div>
            </button>
          );
        })}
      </div>

      {/* Footer info */}
      <div className="flex items-center justify-between pt-3 border-t border-slate-100 mt-2">
        <p className="text-[10px] uppercase font-bold text-slate-400 tracking-tighter">
          Last 7 Days Activity Performance
        </p>
        {streakCount > 0 && (
          <span className="text-[11px] font-bold text-amber-600 flex items-center gap-1">
            <Flame className="w-3 h-3 fill-amber-500" />
            {streakCount}d Streak
          </span>
        )}
      </div>
    </div>
  );
};
