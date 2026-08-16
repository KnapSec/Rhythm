import React, { useState } from 'react';
import { 
  RoutineItem, 
  RoutineType, 
  AnchorType, 
  RoutineCategory, 
  PriorityLevel 
} from '../types';
import { 
  X, 
  Clock, 
  Anchor, 
  Repeat, 
  Layers, 
  Sparkles, 
  Bell, 
  Volume2, 
  Vibrate, 
  Check 
} from 'lucide-react';

interface RoutineFormModalProps {
  initialRoutine?: RoutineItem | null;
  onSave: (routine: RoutineItem) => void;
  onClose: () => void;
  wakeTime: string;
  sleepTime: string;
}

const CATEGORIES: { id: RoutineCategory; label: string; color: string }[] = [
  { id: 'health', label: 'Health & Meds', color: 'text-emerald-400 border-emerald-500/40 bg-emerald-500/10' },
  { id: 'focus', label: 'Deep Focus', color: 'text-indigo-400 border-indigo-500/40 bg-indigo-500/10' },
  { id: 'mindfulness', label: 'Mindfulness', color: 'text-purple-400 border-purple-500/40 bg-purple-500/10' },
  { id: 'movement', label: 'Movement & Fitness', color: 'text-amber-400 border-amber-500/40 bg-amber-500/10' },
  { id: 'nutrition', label: 'Nutrition & Water', color: 'text-cyan-400 border-cyan-500/40 bg-cyan-500/10' },
  { id: 'sleep', label: 'Sleep & Wind Down', color: 'text-blue-400 border-blue-500/40 bg-blue-500/10' },
  { id: 'general', label: 'General Task', color: 'text-slate-300 border-slate-600 bg-slate-800' },
];

const DAYS = [
  { day: 0, label: 'Sun', short: 'S' },
  { day: 1, label: 'Mon', short: 'M' },
  { day: 2, label: 'Tue', short: 'T' },
  { day: 3, label: 'Wed', short: 'W' },
  { day: 4, label: 'Thu', short: 'T' },
  { day: 5, label: 'Fri', short: 'F' },
  { day: 6, label: 'Sat', short: 'S' },
];

export const RoutineFormModal: React.FC<RoutineFormModalProps> = ({
  initialRoutine,
  onSave,
  onClose,
  wakeTime,
  sleepTime,
}) => {
  const [title, setTitle] = useState(initialRoutine?.title || '');
  const [description, setDescription] = useState(initialRoutine?.description || '');
  const [type, setType] = useState<RoutineType>(initialRoutine?.type || 'fixed');
  const [category, setCategory] = useState<RoutineCategory>(initialRoutine?.category || 'health');
  const [priority, setPriority] = useState<PriorityLevel>(initialRoutine?.priority || 'normal');
  const [repeatDays, setRepeatDays] = useState<number[]>(initialRoutine?.repeatDays || [0, 1, 2, 3, 4, 5, 6]);

  // Fixed
  const [fixedTime, setFixedTime] = useState(initialRoutine?.fixedTime || '08:00');

  // Anchor
  const [anchor, setAnchor] = useState<AnchorType>(initialRoutine?.anchor || 'wake');
  const [anchorOffsetMinutes, setAnchorOffsetMinutes] = useState<number>(
    initialRoutine?.anchorOffsetMinutes !== undefined ? initialRoutine.anchorOffsetMinutes : 15
  );

  // Interval
  const [intervalStartTime, setIntervalStartTime] = useState(initialRoutine?.intervalStartTime || '09:00');
  const [intervalEndTime, setIntervalEndTime] = useState(initialRoutine?.intervalEndTime || '18:00');
  const [intervalMinutes, setIntervalMinutes] = useState<number>(initialRoutine?.intervalMinutes || 60);

  // Range
  const [rangeStartTime, setRangeStartTime] = useState(initialRoutine?.rangeStartTime || '09:30');
  const [rangeEndTime, setRangeEndTime] = useState(initialRoutine?.rangeEndTime || '11:30');

  const [soundEnabled, setSoundEnabled] = useState(initialRoutine?.soundEnabled ?? true);
  const [vibrateEnabled, setVibrateEnabled] = useState(initialRoutine?.vibrateEnabled ?? true);

  const toggleDay = (day: number) => {
    if (repeatDays.includes(day)) {
      if (repeatDays.length > 1) {
        setRepeatDays(repeatDays.filter((d) => d !== day));
      }
    } else {
      setRepeatDays([...repeatDays, day].sort());
    }
  };

  const handleSelectPresetDays = (preset: 'everyday' | 'weekdays' | 'weekends') => {
    if (preset === 'everyday') setRepeatDays([0, 1, 2, 3, 4, 5, 6]);
    if (preset === 'weekdays') setRepeatDays([1, 2, 3, 4, 5]);
    if (preset === 'weekends') setRepeatDays([0, 6]);
  };

  const handleSubmit = (e: React.FormEvent) => {
    e.preventDefault();
    if (!title.trim()) return;

    const routine: RoutineItem = {
      id: initialRoutine?.id || `routine-${Date.now()}`,
      title: title.trim(),
      description: description.trim() || undefined,
      type,
      category,
      priority,
      enabled: initialRoutine?.enabled ?? true,
      repeatDays,
      fixedTime: type === 'fixed' ? fixedTime : undefined,
      anchor: type === 'anchor' ? anchor : undefined,
      anchorOffsetMinutes: type === 'anchor' ? anchorOffsetMinutes : undefined,
      intervalStartTime: type === 'interval' ? intervalStartTime : undefined,
      intervalEndTime: type === 'interval' ? intervalEndTime : undefined,
      intervalMinutes: type === 'interval' ? intervalMinutes : undefined,
      rangeStartTime: type === 'range' ? rangeStartTime : undefined,
      rangeEndTime: type === 'range' ? rangeEndTime : undefined,
      soundEnabled,
      vibrateEnabled,
      createdAt: initialRoutine?.createdAt || Date.now(),
    };

    onSave(routine);
  };

  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center p-3 sm:p-4 bg-slate-900/60 backdrop-blur-md overflow-y-auto">
      <div className="bg-white border border-slate-200 rounded-3xl w-full max-w-lg shadow-2xl text-slate-900 my-8 overflow-hidden">
        {/* Header */}
        <div className="px-6 py-5 border-b border-slate-100 flex items-center justify-between">
          <div className="flex items-center gap-3">
            <div className="w-10 h-10 rounded-2xl bg-indigo-50 text-indigo-600 border border-indigo-100 flex items-center justify-center font-bold text-sm">
              {initialRoutine ? '✎' : '+'}
            </div>
            <div>
              <span className="text-[10px] font-bold uppercase tracking-widest text-indigo-600 block">
                {initialRoutine ? 'Modify Schedule' : 'Schedule Configuration'}
              </span>
              <h2 className="text-base sm:text-lg font-bold text-slate-900">
                {initialRoutine ? 'Edit Routine' : 'Create New Routine'}
              </h2>
            </div>
          </div>
          <button
            id="close-modal-btn"
            onClick={onClose}
            className="p-2 rounded-xl text-slate-400 hover:text-slate-700 hover:bg-slate-100 transition-colors"
          >
            <X className="w-5 h-5" />
          </button>
        </div>

        {/* Form Body */}
        <form onSubmit={handleSubmit} className="p-6 space-y-5 max-h-[75vh] overflow-y-auto">
          {/* Title & Notes */}
          <div className="space-y-3">
            <div>
              <label className="block text-xs font-bold uppercase tracking-wider text-slate-500 mb-1">
                Routine Title *
              </label>
              <input
                id="routine-title-input"
                type="text"
                required
                value={title}
                onChange={(e) => setTitle(e.target.value)}
                placeholder="e.g. Morning Supplements & Water"
                className="w-full px-3.5 py-2.5 rounded-2xl bg-slate-50 border border-slate-200 text-slate-900 placeholder-slate-400 focus:outline-none focus:border-indigo-500 focus:ring-2 focus:ring-indigo-500/20 text-sm font-medium"
              />
            </div>

            <div>
              <label className="block text-xs font-bold uppercase tracking-wider text-slate-500 mb-1">
                Details or Instructions (Optional)
              </label>
              <input
                id="routine-desc-input"
                type="text"
                value={description}
                onChange={(e) => setDescription(e.target.value)}
                placeholder="e.g. 500ml water, Vitamin D3 with light breakfast"
                className="w-full px-3.5 py-2 rounded-2xl bg-slate-50 border border-slate-200 text-slate-900 placeholder-slate-400 focus:outline-none focus:border-indigo-500 focus:ring-2 focus:ring-indigo-500/20 text-xs"
              />
            </div>
          </div>

          {/* Routine Type Selector */}
          <div>
            <label className="block text-xs font-bold uppercase tracking-wider text-slate-500 mb-2">
              Timing Mode
            </label>
            <div className="grid grid-cols-2 sm:grid-cols-4 gap-2">
              <button
                type="button"
                id="type-fixed-btn"
                onClick={() => setType('fixed')}
                className={`p-3 rounded-2xl border text-left flex flex-col justify-between transition-all ${
                  type === 'fixed'
                    ? 'bg-indigo-50/80 border-indigo-400 text-indigo-900 ring-2 ring-indigo-500/20 shadow-xs'
                    : 'bg-slate-50 border-slate-200 text-slate-600 hover:border-slate-300'
                }`}
              >
                <Clock className="w-4 h-4 mb-2 text-indigo-600" />
                <div>
                  <div className="text-xs font-bold text-slate-900">Fixed Time</div>
                  <div className="text-[10px] text-slate-500">Exact clock time</div>
                </div>
              </button>

              <button
                type="button"
                id="type-anchor-btn"
                onClick={() => setType('anchor')}
                className={`p-3 rounded-2xl border text-left flex flex-col justify-between transition-all ${
                  type === 'anchor'
                    ? 'bg-indigo-50/80 border-indigo-400 text-indigo-900 ring-2 ring-indigo-500/20 shadow-xs'
                    : 'bg-slate-50 border-slate-200 text-slate-600 hover:border-slate-300'
                }`}
              >
                <Anchor className="w-4 h-4 mb-2 text-indigo-600" />
                <div>
                  <div className="text-xs font-bold text-slate-900">Anchor Block</div>
                  <div className="text-[10px] text-slate-500">Relative to Wake/Sleep</div>
                </div>
              </button>

              <button
                type="button"
                id="type-interval-btn"
                onClick={() => setType('interval')}
                className={`p-3 rounded-2xl border text-left flex flex-col justify-between transition-all ${
                  type === 'interval'
                    ? 'bg-indigo-50/80 border-indigo-400 text-indigo-900 ring-2 ring-indigo-500/20 shadow-xs'
                    : 'bg-slate-50 border-slate-200 text-slate-600 hover:border-slate-300'
                }`}
              >
                <Repeat className="w-4 h-4 mb-2 text-indigo-600" />
                <div>
                  <div className="text-xs font-bold text-slate-900">Interval Nudge</div>
                  <div className="text-[10px] text-slate-500">Every X minutes</div>
                </div>
              </button>

              <button
                type="button"
                id="type-range-btn"
                onClick={() => setType('range')}
                className={`p-3 rounded-2xl border text-left flex flex-col justify-between transition-all ${
                  type === 'range'
                    ? 'bg-indigo-50/80 border-indigo-400 text-indigo-900 ring-2 ring-indigo-500/20 shadow-xs'
                    : 'bg-slate-50 border-slate-200 text-slate-600 hover:border-slate-300'
                }`}
              >
                <Layers className="w-4 h-4 mb-2 text-indigo-600" />
                <div>
                  <div className="text-xs font-bold text-slate-900">Time Window</div>
                  <div className="text-[10px] text-slate-500">Start to End range</div>
                </div>
              </button>
            </div>
          </div>

          {/* Dynamic Configuration per Type */}
          <div className="p-4 rounded-2xl bg-slate-50 border border-slate-200 space-y-3">
            {type === 'fixed' && (
              <div>
                <label className="block text-xs font-bold text-slate-700 mb-1.5">
                  Alarm / Reminder Time
                </label>
                <input
                  type="time"
                  id="fixed-time-input"
                  value={fixedTime}
                  onChange={(e) => setFixedTime(e.target.value)}
                  className="px-3.5 py-2 rounded-xl bg-white border border-slate-200 text-slate-900 font-mono text-sm focus:border-indigo-500 focus:outline-none focus:ring-2 focus:ring-indigo-500/20"
                />
              </div>
            )}

            {type === 'anchor' && (
              <div className="space-y-3">
                <div className="grid grid-cols-2 gap-3">
                  <div>
                    <label className="block text-xs font-bold text-slate-700 mb-1">
                      Anchor Event
                    </label>
                    <select
                      id="anchor-type-select"
                      value={anchor}
                      onChange={(e) => setAnchor(e.target.value as AnchorType)}
                      className="w-full px-3 py-2 rounded-xl bg-white border border-slate-200 text-slate-900 text-xs font-medium focus:outline-none focus:border-indigo-500"
                    >
                      <option value="wake">Wake Up Time (Currently {wakeTime})</option>
                      <option value="sleep">Bedtime / Sleep (Currently {sleepTime})</option>
                    </select>
                  </div>

                  <div>
                    <label className="block text-xs font-bold text-slate-700 mb-1">
                      Offset (Minutes)
                    </label>
                    <div className="flex items-center gap-1.5">
                      <input
                        type="number"
                        id="anchor-offset-input"
                        value={anchorOffsetMinutes}
                        onChange={(e) => setAnchorOffsetMinutes(parseInt(e.target.value, 10) || 0)}
                        placeholder="+30 or -15"
                        className="w-full px-3 py-2 rounded-xl bg-white border border-slate-200 text-slate-900 text-xs font-mono focus:outline-none focus:border-indigo-500"
                      />
                    </div>
                  </div>
                </div>
                <p className="text-xs text-indigo-700 bg-indigo-50 p-2.5 rounded-xl border border-indigo-100 font-medium">
                  💡 Tip: Positive (+30) triggers after the event. Negative (-45) triggers before the event.
                </p>
              </div>
            )}

            {type === 'interval' && (
              <div className="space-y-3">
                <div className="grid grid-cols-3 gap-2">
                  <div>
                    <label className="block text-xs font-bold text-slate-700 mb-1">Start Time</label>
                    <input
                      type="time"
                      value={intervalStartTime}
                      onChange={(e) => setIntervalStartTime(e.target.value)}
                      className="w-full px-2.5 py-1.5 rounded-xl bg-white border border-slate-200 text-slate-900 text-xs font-mono"
                    />
                  </div>
                  <div>
                    <label className="block text-xs font-bold text-slate-700 mb-1">End Time</label>
                    <input
                      type="time"
                      value={intervalEndTime}
                      onChange={(e) => setIntervalEndTime(e.target.value)}
                      className="w-full px-2.5 py-1.5 rounded-xl bg-white border border-slate-200 text-slate-900 text-xs font-mono"
                    />
                  </div>
                  <div>
                    <label className="block text-xs font-bold text-slate-700 mb-1">Interval</label>
                    <select
                      value={intervalMinutes}
                      onChange={(e) => setIntervalMinutes(parseInt(e.target.value, 10))}
                      className="w-full px-2.5 py-1.5 rounded-xl bg-white border border-slate-200 text-slate-900 text-xs font-medium"
                    >
                      <option value={30}>Every 30 min</option>
                      <option value={45}>Every 45 min</option>
                      <option value={60}>Every 1 hour</option>
                      <option value={90}>Every 1.5 hours</option>
                      <option value={120}>Every 2 hours</option>
                    </select>
                  </div>
                </div>
                <p className="text-xs text-indigo-700 bg-indigo-50 p-2.5 rounded-xl border border-indigo-100 font-medium">
                  Repeats throughout your active window with individual timeline checklist points.
                </p>
              </div>
            )}

            {type === 'range' && (
              <div className="grid grid-cols-2 gap-3">
                <div>
                  <label className="block text-xs font-bold text-slate-700 mb-1">Window Starts</label>
                  <input
                    type="time"
                    value={rangeStartTime}
                    onChange={(e) => setRangeStartTime(e.target.value)}
                    className="w-full px-3 py-2 rounded-xl bg-white border border-slate-200 text-slate-900 text-xs font-mono"
                  />
                </div>
                <div>
                  <label className="block text-xs font-bold text-slate-700 mb-1">Window Ends</label>
                  <input
                    type="time"
                    value={rangeEndTime}
                    onChange={(e) => setRangeEndTime(e.target.value)}
                    className="w-full px-3 py-2 rounded-xl bg-white border border-slate-200 text-slate-900 text-xs font-mono"
                  />
                </div>
              </div>
            )}
          </div>

          {/* Category Selector */}
          <div>
            <label className="block text-xs font-bold uppercase tracking-wider text-slate-500 mb-2">
              Category
            </label>
            <div className="flex flex-wrap gap-1.5">
              {CATEGORIES.map((cat) => (
                <button
                  key={cat.id}
                  type="button"
                  onClick={() => setCategory(cat.id)}
                  className={`px-3 py-1.5 rounded-full text-xs font-bold border transition-all ${
                    category === cat.id
                      ? 'bg-indigo-600 text-white border-indigo-600 shadow-xs'
                      : 'bg-slate-50 text-slate-600 border-slate-200 hover:border-slate-300'
                  }`}
                >
                  {cat.label}
                </button>
              ))}
            </div>
          </div>

          {/* Priority Level */}
          <div>
            <label className="block text-xs font-bold uppercase tracking-wider text-slate-500 mb-1.5">
              Notification Priority
            </label>
            <div className="grid grid-cols-3 gap-2">
              {[
                { id: 'urgent', label: '🚨 Urgent / Exact', desc: 'Bypasses quiet hours' },
                { id: 'normal', label: '🔔 Normal Reminder', desc: 'Standard chime' },
                { id: 'gentle', label: '🍃 Gentle Nudge', desc: 'Silent / soft' },
              ].map((p) => (
                <button
                  key={p.id}
                  type="button"
                  onClick={() => setPriority(p.id as PriorityLevel)}
                  className={`p-2.5 rounded-2xl border text-left transition-all ${
                    priority === p.id
                      ? 'bg-indigo-50 border-indigo-300 text-indigo-900 ring-2 ring-indigo-500/20 shadow-xs'
                      : 'bg-slate-50 border-slate-200 text-slate-600 hover:border-slate-300'
                  }`}
                >
                  <div className="text-xs font-bold">{p.label}</div>
                  <div className="text-[10px] text-slate-500">{p.desc}</div>
                </button>
              ))}
            </div>
          </div>

          {/* Days of Week Repeat */}
          <div>
            <div className="flex items-center justify-between mb-1.5">
              <label className="text-xs font-bold uppercase tracking-wider text-slate-500">
                Repeat Days
              </label>
              <div className="flex items-center gap-1">
                <button
                  type="button"
                  onClick={() => handleSelectPresetDays('everyday')}
                  className="text-[10px] font-bold px-2 py-0.5 rounded-lg bg-slate-100 text-slate-700 hover:bg-slate-200"
                >
                  Everyday
                </button>
                <button
                  type="button"
                  onClick={() => handleSelectPresetDays('weekdays')}
                  className="text-[10px] font-bold px-2 py-0.5 rounded-lg bg-slate-100 text-slate-700 hover:bg-slate-200"
                >
                  Weekdays
                </button>
                <button
                  type="button"
                  onClick={() => handleSelectPresetDays('weekends')}
                  className="text-[10px] font-bold px-2 py-0.5 rounded-lg bg-slate-100 text-slate-700 hover:bg-slate-200"
                >
                  Weekends
                </button>
              </div>
            </div>

            <div className="grid grid-cols-7 gap-1.5">
              {DAYS.map((d) => {
                const isSelected = repeatDays.includes(d.day);
                return (
                  <button
                    key={d.day}
                    type="button"
                    onClick={() => toggleDay(d.day)}
                    className={`py-2 rounded-2xl text-xs font-bold border transition-all ${
                      isSelected
                        ? 'bg-indigo-600 border-indigo-600 text-white shadow-xs'
                        : 'bg-slate-50 border-slate-200 text-slate-600 hover:border-slate-300'
                    }`}
                  >
                    {d.label}
                  </button>
                );
              })}
            </div>
          </div>

          {/* Sound / Vibration toggles */}
          <div className="flex items-center justify-between pt-3 border-t border-slate-100">
            <label className="flex items-center gap-2 text-xs text-slate-700 font-semibold cursor-pointer">
              <input
                type="checkbox"
                checked={soundEnabled}
                onChange={(e) => setSoundEnabled(e.target.checked)}
                className="rounded bg-white border-slate-300 text-indigo-600 focus:ring-indigo-500"
              />
              <Volume2 className="w-3.5 h-3.5 text-indigo-600" />
              Play Audio Chime
            </label>

            <label className="flex items-center gap-2 text-xs text-slate-700 font-semibold cursor-pointer">
              <input
                type="checkbox"
                checked={vibrateEnabled}
                onChange={(e) => setVibrateEnabled(e.target.checked)}
                className="rounded bg-white border-slate-300 text-indigo-600 focus:ring-indigo-500"
              />
              <Vibrate className="w-3.5 h-3.5 text-indigo-600" />
              Haptic Vibration
            </label>
          </div>

          {/* Submit */}
          <div className="pt-3 border-t border-slate-100 flex items-center justify-end gap-3">
            <button
              type="button"
              onClick={onClose}
              className="px-4 py-2 rounded-2xl text-xs font-semibold text-slate-500 hover:text-slate-800 hover:bg-slate-100 transition-colors"
            >
              Cancel
            </button>
            <button
              type="submit"
              id="save-routine-btn"
              className="px-5 py-2.5 rounded-2xl bg-indigo-600 hover:bg-indigo-700 text-white font-bold text-xs shadow-xs transition-transform active:scale-95"
            >
              {initialRoutine ? 'Update Routine' : 'Add to Schedule'}
            </button>
          </div>
        </form>
      </div>
    </div>
  );
};
