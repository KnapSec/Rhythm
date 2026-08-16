import React, { useState } from 'react';
import { ActivityOccurrence, RoutineCategory } from '../types';
import { formatTimeDisplay } from '../utils/timeline';
import { 
  Check, 
  Clock, 
  Anchor, 
  Repeat, 
  Layers, 
  MoreVertical, 
  Trash2, 
  Edit3, 
  ChevronDown,
  ChevronUp,
  Calendar,
  Download
} from 'lucide-react';
import { sound } from '../utils/audio';
import { openGoogleCalendarEvent, exportOccurrenceToIcs } from '../utils/calendarExport';

interface TimelineItemProps {
  occurrence: ActivityOccurrence;
  onToggleComplete: (id: string) => void;
  onEditRoutine?: (routineId: string) => void;
  onDeleteRoutine?: (routineId: string) => void;
  onSnooze?: (id: string, mins: number) => void;
  isNow?: boolean;
}

export const getCategoryStyles = (category: RoutineCategory) => {
  switch (category) {
    case 'health':
      return { label: 'Health', bg: 'bg-emerald-50', text: 'text-emerald-700', border: 'border-emerald-200', dot: 'bg-emerald-500' };
    case 'focus':
      return { label: 'Focus', bg: 'bg-indigo-50', text: 'text-indigo-700', border: 'border-indigo-200', dot: 'bg-indigo-500' };
    case 'mindfulness':
      return { label: 'Mindfulness', bg: 'bg-purple-50', text: 'text-purple-700', border: 'border-purple-200', dot: 'bg-purple-500' };
    case 'movement':
      return { label: 'Movement', bg: 'bg-amber-50', text: 'text-amber-700', border: 'border-amber-200', dot: 'bg-amber-500' };
    case 'nutrition':
      return { label: 'Nutrition', bg: 'bg-cyan-50', text: 'text-cyan-700', border: 'border-cyan-200', dot: 'bg-cyan-500' };
    case 'sleep':
      return { label: 'Sleep', bg: 'bg-blue-50', text: 'text-blue-700', border: 'border-blue-200', dot: 'bg-blue-500' };
    default:
      return { label: 'General', bg: 'bg-slate-100', text: 'text-slate-700', border: 'border-slate-200', dot: 'bg-slate-500' };
  }
};

export const TimelineItem: React.FC<TimelineItemProps> = ({
  occurrence,
  onToggleComplete,
  onEditRoutine,
  onDeleteRoutine,
  onSnooze,
  isNow = false,
}) => {
  const [menuOpen, setMenuOpen] = useState(false);
  const catStyle = getCategoryStyles(occurrence.category);

  const handleCheckboxClick = () => {
    onToggleComplete(occurrence.id);
    if (!occurrence.isCompleted) {
      sound.playChime('completion');
      sound.triggerHaptic('tick');
    }
  };

  const handleExportGoogleCal = () => {
    openGoogleCalendarEvent(
      occurrence.title,
      occurrence.description,
      occurrence.scheduledTime,
      occurrence.endTime
    );
    setMenuOpen(false);
  };

  const handleExportIcs = () => {
    exportOccurrenceToIcs(occurrence);
    setMenuOpen(false);
  };

  return (
    <div
      id={`timeline-card-${occurrence.id}`}
      className={`group relative flex items-start gap-3.5 p-3.5 sm:p-4 rounded-3xl transition-all duration-200 ${
        occurrence.isCompleted
          ? 'bg-slate-50/80 border border-slate-200/80 opacity-60'
          : isNow
          ? 'bg-white border-2 border-indigo-600 shadow-md ring-2 ring-indigo-500/20'
          : 'bg-white hover:bg-slate-50/80 border border-slate-200 shadow-xs hover:border-slate-300'
      }`}
    >
      {/* Time Column */}
      <div className="flex flex-col items-end min-w-[62px] sm:min-w-[68px] pt-0.5 shrink-0">
        <span className={`text-xs font-mono font-bold tracking-tight ${
          isNow ? 'text-indigo-600' : occurrence.isCompleted ? 'text-slate-400 line-through' : 'text-slate-900'
        }`}>
          {formatTimeDisplay(occurrence.scheduledTime)}
        </span>
        {occurrence.endTime && (
          <span className="text-[10px] font-mono text-slate-500">
            to {formatTimeDisplay(occurrence.endTime)}
          </span>
        )}
        {occurrence.priority === 'urgent' && !occurrence.isCompleted && (
          <span className="mt-1 text-[9px] font-bold uppercase tracking-wider px-1.5 py-0.2 rounded-full bg-rose-50 text-rose-700 border border-rose-200">
            Urgent
          </span>
        )}
      </div>

      {/* Checkbox */}
      <button
        id={`check-occurrence-${occurrence.id}`}
        onClick={handleCheckboxClick}
        aria-label={`Mark ${occurrence.title} as ${occurrence.isCompleted ? 'incomplete' : 'complete'}`}
        className={`mt-0.5 w-5 h-5 rounded-lg flex items-center justify-center border transition-all shrink-0 ${
          occurrence.isCompleted
            ? 'bg-indigo-600 border-indigo-600 text-white shadow-2xs'
            : 'border-slate-300 hover:border-indigo-500 bg-white text-transparent hover:text-indigo-500'
        }`}
      >
        <Check className={`w-3.5 h-3.5 stroke-[3] ${occurrence.isCompleted ? 'text-white' : ''}`} />
      </button>

      {/* Content */}
      <div className="flex-1 min-w-0">
        <div className="flex flex-wrap items-center gap-1.5 mb-1">
          {/* Routine Type Badge */}
          {occurrence.type === 'anchor' && (
            <span className="inline-flex items-center gap-1 px-2 py-0.2 rounded-full text-[10px] font-bold bg-amber-50 text-amber-800 border border-amber-200">
              <Anchor className="w-2.5 h-2.5" />
              Anchor
            </span>
          )}
          {occurrence.type === 'fixed' && (
            <span className="inline-flex items-center gap-1 px-2 py-0.2 rounded-full text-[10px] font-bold bg-slate-100 text-slate-700 border border-slate-200">
              <Clock className="w-2.5 h-2.5" />
              Fixed
            </span>
          )}
          {occurrence.type === 'range' && (
            <span className="inline-flex items-center gap-1 px-2 py-0.2 rounded-full text-[10px] font-bold bg-indigo-50 text-indigo-700 border border-indigo-200">
              <Layers className="w-2.5 h-2.5" />
              Window
            </span>
          )}
          {occurrence.type === 'interval' && (
            <span className="inline-flex items-center gap-1 px-2 py-0.2 rounded-full text-[10px] font-bold bg-cyan-50 text-cyan-800 border border-cyan-200">
              <Repeat className="w-2.5 h-2.5" />
              Nudge {occurrence.intervalIndex && occurrence.intervalTotal ? `${occurrence.intervalIndex}/${occurrence.intervalTotal}` : ''}
            </span>
          )}

          {/* Category Tag */}
          <span className={`inline-flex items-center gap-1 px-2 py-0.2 rounded-full text-[10px] font-bold ${catStyle.bg} ${catStyle.text} border ${catStyle.border}`}>
            <span className={`w-1.5 h-1.5 rounded-full ${catStyle.dot}`} />
            {catStyle.label}
          </span>
        </div>

        <h3 className={`text-sm font-bold leading-snug break-words ${
          occurrence.isCompleted ? 'text-slate-400 line-through' : 'text-slate-900'
        }`}>
          {occurrence.title}
        </h3>

        {occurrence.description && (
          <p className="text-xs text-slate-500 mt-0.5 line-clamp-2">
            {occurrence.description}
          </p>
        )}
      </div>

      {/* Actions menu */}
      <div className="relative shrink-0 flex items-center gap-1">
        {onSnooze && !occurrence.isCompleted && (
          <button
            id={`snooze-btn-${occurrence.id}`}
            onClick={() => onSnooze(occurrence.id, 15)}
            className="hidden sm:inline-flex text-[10px] font-bold px-2.5 py-1 rounded-xl bg-slate-100 hover:bg-slate-200 text-slate-700 border border-slate-200 transition-colors"
            title="Snooze for 15 minutes"
          >
            +15m
          </button>
        )}

        <button
          id={`menu-toggle-${occurrence.id}`}
          onClick={() => setMenuOpen(!menuOpen)}
          className="p-1.5 rounded-xl text-slate-400 hover:text-slate-700 hover:bg-slate-100 transition-colors"
          title="More actions"
        >
          <MoreVertical className="w-4 h-4" />
        </button>

        {menuOpen && (
          <>
            <div className="fixed inset-0 z-40" onClick={() => setMenuOpen(false)} />
            <div className="absolute right-0 top-8 w-48 bg-white border border-slate-200 rounded-2xl shadow-xl z-50 py-1.5 text-xs text-slate-800 animate-fade-in">
              {/* Calendar Exports */}
              <button
                onClick={handleExportGoogleCal}
                className="w-full text-left px-3.5 py-2 hover:bg-slate-50 flex items-center gap-2 text-indigo-700 font-bold"
              >
                <Calendar className="w-3.5 h-3.5 text-indigo-600" />
                Google Calendar
              </button>
              <button
                onClick={handleExportIcs}
                className="w-full text-left px-3.5 py-2 hover:bg-slate-50 flex items-center gap-2 text-slate-700"
              >
                <Download className="w-3.5 h-3.5 text-slate-500" />
                Download .ics Event
              </button>
              
              <div className="h-px bg-slate-100 my-1" />

              {onSnooze && !occurrence.isCompleted && (
                <>
                  <button
                    onClick={() => {
                      onSnooze(occurrence.id, 10);
                      setMenuOpen(false);
                    }}
                    className="w-full text-left px-3.5 py-2 hover:bg-slate-50 flex items-center gap-2"
                  >
                    <Clock className="w-3.5 h-3.5 text-slate-400" />
                    Snooze 10 mins
                  </button>
                  <button
                    onClick={() => {
                      onSnooze(occurrence.id, 30);
                      setMenuOpen(false);
                    }}
                    className="w-full text-left px-3.5 py-2 hover:bg-slate-50 flex items-center gap-2"
                  >
                    <Clock className="w-3.5 h-3.5 text-slate-400" />
                    Snooze 30 mins
                  </button>
                  <div className="h-px bg-slate-100 my-1" />
                </>
              )}

              {onEditRoutine && (
                <button
                  onClick={() => {
                    onEditRoutine(occurrence.routineId);
                    setMenuOpen(false);
                  }}
                  className="w-full text-left px-3.5 py-2 hover:bg-slate-50 flex items-center gap-2"
                >
                  <Edit3 className="w-3.5 h-3.5 text-slate-400" />
                  Edit Routine
                </button>
              )}

              {onDeleteRoutine && (
                <button
                  onClick={() => {
                    onDeleteRoutine(occurrence.routineId);
                    setMenuOpen(false);
                  }}
                  className="w-full text-left px-3.5 py-2 hover:bg-rose-50 text-rose-600 flex items-center gap-2 font-medium"
                >
                  <Trash2 className="w-3.5 h-3.5" />
                  Delete Routine
                </button>
              )}
            </div>
          </>
        )}
      </div>
    </div>
  );
};

export const IntervalGroupCard: React.FC<{
  title: string;
  category: RoutineCategory;
  occurrences: ActivityOccurrence[];
  onToggleComplete: (id: string) => void;
  onEditRoutine?: (routineId: string) => void;
  onDeleteRoutine?: (routineId: string) => void;
  onSnooze?: (id: string, mins: number) => void;
  currentNowTime: Date;
}> = ({
  title,
  category,
  occurrences,
  onToggleComplete,
  onEditRoutine,
  onDeleteRoutine,
  onSnooze,
  currentNowTime,
}) => {
  const [isExpanded, setIsExpanded] = useState(false);
  const catStyle = getCategoryStyles(category);

  const completedCount = occurrences.filter((o) => o.isCompleted).length;
  const totalCount = occurrences.length;
  const pct = totalCount > 0 ? Math.round((completedCount / totalCount) * 100) : 0;

  const firstOccurrence = occurrences[0];
  const lastOccurrence = occurrences[occurrences.length - 1];

  return (
    <div className="bg-white border border-slate-200 rounded-3xl overflow-hidden shadow-xs">
      {/* Group Header Bar */}
      <div
        onClick={() => setIsExpanded(!isExpanded)}
        className="p-4 flex items-center justify-between gap-3 cursor-pointer hover:bg-slate-50 transition-colors"
      >
        <div className="flex items-center gap-3 min-w-0">
          <div className="w-9 h-9 rounded-2xl bg-cyan-50 border border-cyan-200 flex items-center justify-center shrink-0">
            <Repeat className="w-4 h-4 text-cyan-700" />
          </div>
          <div className="min-w-0">
            <div className="flex items-center gap-2">
              <h3 className="text-sm font-bold text-slate-900 truncate">{title}</h3>
              <span className={`px-2 py-0.2 rounded-full text-[10px] font-bold ${catStyle.bg} ${catStyle.text} border ${catStyle.border}`}>
                {catStyle.label}
              </span>
            </div>
            <p className="text-xs text-slate-500 mt-0.5">
              {formatTimeDisplay(firstOccurrence.scheduledTime)} to {formatTimeDisplay(lastOccurrence.scheduledTime)} • {completedCount}/{totalCount} checked ({pct}%)
            </p>
          </div>
        </div>

        <div className="flex items-center gap-2 shrink-0">
          {/* Mini progress pill */}
          <div className="w-16 sm:w-20 bg-slate-100 h-2 rounded-full overflow-hidden border border-slate-200">
            <div className="bg-cyan-500 h-full transition-all duration-300" style={{ width: `${pct}%` }} />
          </div>

          <button
            id={`toggle-interval-expand-${firstOccurrence.routineId}`}
            className="p-1 rounded-lg text-slate-400 hover:text-slate-700"
          >
            {isExpanded ? <ChevronUp className="w-4 h-4" /> : <ChevronDown className="w-4 h-4" />}
          </button>
        </div>
      </div>

      {/* Expanded occurrences */}
      {isExpanded && (
        <div className="border-t border-slate-100 p-3 sm:p-4 space-y-2.5 bg-slate-50/50">
          {occurrences.map((occ) => {
            const isNow = Math.abs(currentNowTime.getTime() - occ.scheduledTime.getTime()) < 10 * 60 * 1000;
            return (
              <TimelineItem
                key={occ.id}
                occurrence={occ}
                onToggleComplete={onToggleComplete}
                onEditRoutine={onEditRoutine}
                onDeleteRoutine={onDeleteRoutine}
                onSnooze={onSnooze}
                isNow={isNow}
              />
            );
          })}
        </div>
      )}
    </div>
  );
};
