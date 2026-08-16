import React from 'react';
import { ActivityOccurrence, AppSettings } from '../types';
import { formatTimeDisplay, isWithinQuietHours } from '../utils/timeline';
import { CheckCircle2, Clock, Moon, Flame, Plus, Sparkles, ArrowRight } from 'lucide-react';
import { sound } from '../utils/audio';

interface NowBannerProps {
  occurrences: ActivityOccurrence[];
  onToggleComplete: (id: string) => void;
  settings: AppSettings;
  selectedDate: Date;
  onOpenNewRoutine: () => void;
}

export const NowBanner: React.FC<NowBannerProps> = ({
  occurrences,
  onToggleComplete,
  settings,
  selectedDate,
  onOpenNewRoutine,
}) => {
  const now = new Date();
  const isSelectedToday = selectedDate.toDateString() === now.toDateString();

  const completedCount = occurrences.filter((o) => o.isCompleted).length;
  const totalCount = occurrences.length;
  const progressPct = totalCount > 0 ? Math.round((completedCount / totalCount) * 100) : 0;

  // Find currently active range or next upcoming uncompleted occurrence
  const currentTimestamp = now.getTime();

  // Range in progress?
  const activeRange = occurrences.find(
    (o) => o.type === 'range' && o.endTime && currentTimestamp >= o.scheduledTime.getTime() && currentTimestamp <= o.endTime.getTime()
  );

  // Next upcoming uncompleted activity
  const nextOccurrence = occurrences.find(
    (o) => !o.isCompleted && o.scheduledTime.getTime() >= currentTimestamp - 10 * 60 * 1000
  );

  const inQuietHours = isWithinQuietHours(now, settings);

  const getRemainingMinutes = (targetDate: Date) => {
    const diffMs = targetDate.getTime() - currentTimestamp;
    const diffMins = Math.round(diffMs / (60 * 1000));
    if (diffMins <= 0 && diffMins > -10) return 'Active Now';
    if (diffMins < 0) return `${Math.abs(diffMins)}m ago`;
    if (diffMins < 60) return `${diffMins}m remaining`;
    const h = Math.floor(diffMins / 60);
    const m = diffMins % 60;
    return m === 0 ? `${h}h remaining` : `${h}h ${m}m remaining`;
  };

  const activeOrNext = activeRange || nextOccurrence;

  return (
    <div className="bg-white rounded-3xl border border-slate-200 p-6 sm:p-8 shadow-xs flex flex-col justify-between relative overflow-hidden">
      {/* Subtle Bento Watermark */}
      <div className="absolute -right-4 -bottom-8 opacity-[0.03] text-[12rem] sm:text-[16rem] font-black pointer-events-none text-slate-900 select-none leading-none">
        01
      </div>

      <div className="z-10 relative">
        <div className="flex flex-wrap items-center justify-between gap-2 mb-2">
          <div className="flex items-center gap-2">
            <span className="text-xs font-bold text-indigo-600 uppercase tracking-widest">
              {activeRange ? 'Active Window' : 'Current Activity'}
            </span>
            <span className="w-1.5 h-1.5 rounded-full bg-indigo-500 animate-pulse" />
          </div>

          <div className="flex items-center gap-2">
            {inQuietHours && (
              <span className="inline-flex items-center gap-1 px-2.5 py-0.5 rounded-full text-xs font-semibold bg-indigo-50 text-indigo-700 border border-indigo-100">
                <Moon className="w-3 h-3 text-indigo-600" />
                Quiet Hours
              </span>
            )}
            <span className="text-xs font-bold text-slate-500">
              {completedCount}/{totalCount} Completed ({progressPct}%)
            </span>
          </div>
        </div>

        {activeOrNext ? (
          <div>
            <h2 className="text-2xl sm:text-4xl lg:text-5xl font-black mt-1 text-slate-900 tracking-tight">
              {activeOrNext.title}
            </h2>
            <p className="text-slate-500 mt-2 text-sm sm:text-base font-medium flex flex-wrap items-center gap-2">
              <span className="text-indigo-600 font-bold font-mono">
                {formatTimeDisplay(activeOrNext.scheduledTime)}
                {activeOrNext.endTime && ` – ${formatTimeDisplay(activeOrNext.endTime)}`}
              </span>
              <span>&middot;</span>
              <span className="bg-slate-100 text-slate-700 px-2.5 py-0.5 rounded-full text-xs font-semibold">
                {getRemainingMinutes(activeOrNext.scheduledTime)}
              </span>
              {activeOrNext.description && (
                <>
                  <span>&middot;</span>
                  <span className="text-slate-500">{activeOrNext.description}</span>
                </>
              )}
            </p>
          </div>
        ) : totalCount > 0 ? (
          <div>
            <h2 className="text-2xl sm:text-4xl font-bold mt-1 text-emerald-600 tracking-tight flex items-center gap-2">
              <Flame className="w-7 h-7 text-emerald-500" />
              All Routines Complete!
            </h2>
            <p className="text-slate-500 mt-2 text-sm sm:text-base font-medium">
              Every scheduled routine for this timeline has been achieved. Rest and recharge.
            </p>
          </div>
        ) : (
          <div>
            <h2 className="text-2xl sm:text-4xl font-bold mt-1 text-slate-800 tracking-tight">
              No Routines Scheduled
            </h2>
            <p className="text-slate-500 mt-2 text-sm sm:text-base font-medium">
              Add your anchor habits, interval nudges, and time blocks to build your daily momentum.
            </p>
          </div>
        )}
      </div>

      {/* Action Buttons & Progress Bar */}
      <div className="z-10 mt-6 pt-5 border-t border-slate-100 flex flex-col sm:flex-row sm:items-center justify-between gap-4">
        <div className="flex flex-wrap items-center gap-3">
          {activeOrNext && !activeOrNext.isCompleted ? (
            <>
              <button
                id={`bento-complete-${activeOrNext.id}`}
                onClick={() => {
                  onToggleComplete(activeOrNext.id);
                  sound.playChime('completion');
                  sound.triggerHaptic('success');
                }}
                className="bg-indigo-600 hover:bg-indigo-700 text-white px-7 py-3 rounded-2xl font-bold text-sm shadow-md shadow-indigo-100 flex items-center gap-2 active:scale-95 transition-all"
              >
                <CheckCircle2 className="w-4 h-4" />
                Mark Routine Done
              </button>
              <button
                onClick={onOpenNewRoutine}
                className="bg-slate-100 hover:bg-slate-200 text-slate-700 px-6 py-3 rounded-2xl font-bold text-sm transition-colors"
              >
                Add Routine Block
              </button>
            </>
          ) : (
            <button
              onClick={onOpenNewRoutine}
              className="bg-indigo-600 hover:bg-indigo-700 text-white px-7 py-3 rounded-2xl font-bold text-sm shadow-md shadow-indigo-100 flex items-center gap-2 active:scale-95 transition-all"
            >
              <Plus className="w-4 h-4" />
              Create New Routine
            </button>
          )}
        </div>

        {/* Mini progress bar */}
        {totalCount > 0 && (
          <div className="flex items-center gap-3 min-w-[180px]">
            <div className="flex-1 bg-slate-100 h-2.5 rounded-full overflow-hidden">
              <div
                className="bg-indigo-600 h-full rounded-full transition-all duration-500"
                style={{ width: `${progressPct}%` }}
              />
            </div>
            <span className="text-xs font-bold text-slate-700 font-mono">{progressPct}%</span>
          </div>
        )}
      </div>
    </div>
  );
};
