import React, { useState } from 'react';
import { ActivityOccurrence, AppSettings, RoutineItem } from '../types';
import { 
  exportDayTimelineToIcs, 
  exportAllRoutinesToIcs, 
  openGoogleCalendarEvent, 
  exportOccurrenceToIcs 
} from '../utils/calendarExport';
import { formatTimeDisplay } from '../utils/timeline';
import { 
  X, 
  Calendar, 
  Download, 
  ExternalLink, 
  CheckCircle2, 
  Clock, 
  Smartphone, 
  Layers,
  Sparkles
} from 'lucide-react';

interface CalendarExportModalProps {
  isOpen: boolean;
  onClose: () => void;
  occurrences: ActivityOccurrence[];
  routines: RoutineItem[];
  settings: AppSettings;
  selectedDate: Date;
}

export const CalendarExportModal: React.FC<CalendarExportModalProps> = ({
  isOpen,
  onClose,
  occurrences,
  routines,
  settings,
  selectedDate,
}) => {
  const [successToast, setSuccessToast] = useState<string | null>(null);

  if (!isOpen) return null;

  const showFeedback = (msg: string) => {
    setSuccessToast(msg);
    setTimeout(() => setSuccessToast(null), 3000);
  };

  const handleExportTodayIcs = () => {
    exportDayTimelineToIcs(occurrences, selectedDate);
    showFeedback("Downloaded today's timeline (.ics file)!");
  };

  const handleExportAllIcs = () => {
    exportAllRoutinesToIcs(routines, settings);
    showFeedback('Downloaded recurring routines schedule (.ics file)!');
  };

  const handleOpenGoogleCal = (occ: ActivityOccurrence) => {
    const routine = routines.find((r) => r.id === occ.routineId);
    openGoogleCalendarEvent(
      occ.title,
      occ.description,
      occ.scheduledTime,
      occ.endTime,
      routine?.repeatDays
    );
    showFeedback(`Opened Google Calendar event for "${occ.title}"!`);
  };

  const handleDownloadSingleIcs = (occ: ActivityOccurrence) => {
    exportOccurrenceToIcs(occ);
    showFeedback(`Downloaded .ics for "${occ.title}"!`);
  };

  const formattedDate = selectedDate.toLocaleDateString(undefined, {
    weekday: 'long',
    month: 'short',
    day: 'numeric',
  });

  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center p-3 sm:p-4 bg-slate-900/60 backdrop-blur-md overflow-y-auto">
      <div className="bg-white border border-slate-200 rounded-3xl w-full max-w-xl shadow-2xl text-slate-900 my-8 overflow-hidden">
        {/* Header */}
        <div className="px-6 py-5 border-b border-slate-100 flex items-center justify-between">
          <div className="flex items-center gap-3">
            <div className="w-10 h-10 rounded-2xl bg-indigo-50 text-indigo-600 border border-indigo-100 flex items-center justify-center font-bold text-sm">
              <Calendar className="w-5 h-5" />
            </div>
            <div>
              <span className="text-[10px] font-bold uppercase tracking-widest text-indigo-600 block">
                Device & Cloud Integration
              </span>
              <h2 className="text-base sm:text-lg font-bold text-slate-900">
                Export to Calendar
              </h2>
            </div>
          </div>
          <button
            id="close-calendar-modal-btn"
            onClick={onClose}
            className="p-2 rounded-xl text-slate-400 hover:text-slate-700 hover:bg-slate-100 transition-colors"
          >
            <X className="w-5 h-5" />
          </button>
        </div>

        {/* Content Body */}
        <div className="p-6 space-y-6 max-h-[75vh] overflow-y-auto">
          {successToast && (
            <div className="p-3 rounded-2xl bg-emerald-50 border border-emerald-200 text-emerald-700 text-xs flex items-center gap-2 animate-fade-in">
              <CheckCircle2 className="w-4 h-4 text-emerald-600 shrink-0" />
              <span>{successToast}</span>
            </div>
          )}

          {/* Quick Bulk Action Cards */}
          <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
            {/* Export Today's Timeline */}
            <div className="p-4 rounded-2xl bg-slate-50 border border-slate-200 flex flex-col justify-between space-y-3">
              <div>
                <span className="text-[10px] font-bold uppercase tracking-wider text-indigo-600">Daily Timeline</span>
                <h4 className="text-sm font-bold text-slate-900 mt-0.5">Export {formattedDate}</h4>
                <p className="text-xs text-slate-500 mt-1">
                  Generates an iCalendar (.ics) file with all {occurrences.length} scheduled routines for today.
                </p>
              </div>
              <button
                id="export-today-ics-btn"
                onClick={handleExportTodayIcs}
                disabled={occurrences.length === 0}
                className="w-full py-2.5 px-3 rounded-xl bg-indigo-600 hover:bg-indigo-700 text-white font-bold text-xs flex items-center justify-center gap-2 shadow-xs transition-colors disabled:opacity-40"
              >
                <Download className="w-4 h-4" />
                Download Today (.ics)
              </button>
            </div>

            {/* Export Recurring Schedules */}
            <div className="p-4 rounded-2xl bg-slate-50 border border-slate-200 flex flex-col justify-between space-y-3">
              <div>
                <span className="text-[10px] font-bold uppercase tracking-wider text-emerald-600">Master Schedule</span>
                <h4 className="text-sm font-bold text-slate-900 mt-0.5">Export All Routines</h4>
                <p className="text-xs text-slate-500 mt-1">
                  Exports all {routines.length} active recurring routines with weekday recurrence rules (RRULE).
                </p>
              </div>
              <button
                id="export-all-ics-btn"
                onClick={handleExportAllIcs}
                disabled={routines.length === 0}
                className="w-full py-2.5 px-3 rounded-xl bg-white hover:bg-slate-100 text-slate-800 border border-slate-300 font-bold text-xs flex items-center justify-center gap-2 shadow-2xs transition-colors disabled:opacity-40"
              >
                <Layers className="w-4 h-4 text-indigo-600" />
                Download Blueprint (.ics)
              </button>
            </div>
          </div>

          {/* Individual Routines Export */}
          <div className="space-y-3">
            <div className="flex items-center justify-between">
              <h4 className="text-xs font-bold uppercase tracking-wider text-slate-600">
                Individual Reminders & Routines ({occurrences.length})
              </h4>
              <span className="text-[11px] text-slate-400">1-Click Google Calendar or .ics</span>
            </div>

            {occurrences.length === 0 ? (
              <div className="p-6 text-center rounded-2xl bg-slate-50 border border-slate-200 text-xs text-slate-500">
                No scheduled activities for this date.
              </div>
            ) : (
              <div className="space-y-2">
                {occurrences.map((occ) => (
                  <div
                    key={occ.id}
                    className="p-3 rounded-2xl bg-white border border-slate-200 flex items-center justify-between gap-3 shadow-2xs hover:border-indigo-300 transition-colors"
                  >
                    <div className="min-w-0">
                      <div className="flex items-center gap-2">
                        <span className="text-xs font-mono font-bold text-indigo-600">
                          {formatTimeDisplay(occ.scheduledTime)}
                        </span>
                        <h5 className="text-xs font-bold text-slate-900 truncate">
                          {occ.title}
                        </h5>
                      </div>
                      {occ.description && (
                        <p className="text-[11px] text-slate-500 truncate mt-0.5">
                          {occ.description}
                        </p>
                      )}
                    </div>

                    <div className="flex items-center gap-1.5 shrink-0">
                      <button
                        onClick={() => handleOpenGoogleCal(occ)}
                        className="px-2.5 py-1 rounded-xl bg-indigo-50 hover:bg-indigo-100 text-indigo-700 text-xs font-bold flex items-center gap-1 border border-indigo-200 transition-colors"
                        title="Add to Google Calendar"
                      >
                        <ExternalLink className="w-3 h-3" />
                        <span className="hidden sm:inline">Google Cal</span>
                      </button>

                      <button
                        onClick={() => handleDownloadSingleIcs(occ)}
                        className="p-1.5 rounded-xl bg-slate-100 hover:bg-slate-200 text-slate-700 border border-slate-200 transition-colors"
                        title="Download .ics file"
                      >
                        <Download className="w-3.5 h-3.5" />
                      </button>
                    </div>
                  </div>
                ))}
              </div>
            )}
          </div>

          {/* Android & Device Tips */}
          <div className="p-4 rounded-2xl bg-indigo-50/70 border border-indigo-100 flex items-start gap-3">
            <Smartphone className="w-5 h-5 text-indigo-600 shrink-0 mt-0.5" />
            <div className="text-xs text-slate-600 space-y-1">
              <span className="font-bold text-slate-900 block">Universal Device Support:</span>
              <p>
                Opening the downloaded <span className="font-mono font-bold text-indigo-700">.ics</span> file on your phone will automatically prompt <strong>Google Calendar</strong>, <strong>Samsung Calendar</strong>, or <strong>Apple Calendar</strong> to import your alarms and reminders with notifications.
              </p>
            </div>
          </div>
        </div>
      </div>
    </div>
  );
};
