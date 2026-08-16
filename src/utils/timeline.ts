import { ActivityOccurrence, AppSettings, RoutineItem, CompletionRecord } from '../types';

export function formatDateKey(date: Date): string {
  const y = date.getFullYear();
  const m = String(date.getMonth() + 1).padStart(2, '0');
  const d = String(date.getDate()).padStart(2, '0');
  return `${y}-${m}-${d}`;
}

export function parseTimeStringToDate(timeStr: string, baseDate: Date): Date {
  const [hoursStr, minutesStr] = timeStr.split(':');
  const d = new Date(baseDate);
  d.setHours(parseInt(hoursStr, 10), parseInt(minutesStr, 10), 0, 0);
  return d;
}

export function formatTimeDisplay(date: Date): string {
  return date.toLocaleTimeString([], { hour: 'numeric', minute: '2-digit', hour12: true });
}

export function formatDuration(mins: number): string {
  if (mins < 60) return `${mins}m`;
  const h = Math.floor(mins / 60);
  const m = mins % 60;
  return m === 0 ? `${h}h` : `${h}h ${m}m`;
}

/**
 * Checks if a given time falls within the user's defined Quiet Hours
 */
export function isWithinQuietHours(time: Date, settings: AppSettings): boolean {
  if (!settings.quietHoursEnabled) return false;
  
  const [startH, startM] = settings.quietHoursStart.split(':').map(Number);
  const [endH, endM] = settings.quietHoursEnd.split(':').map(Number);
  
  const currentMinutes = time.getHours() * 60 + time.getMinutes();
  const startMinutes = startH * 60 + startM;
  const endMinutes = endH * 60 + endM;

  if (startMinutes <= endMinutes) {
    // Standard day range (e.g. 13:00 to 15:00)
    return currentMinutes >= startMinutes && currentMinutes <= endMinutes;
  } else {
    // Overnight range (e.g. 22:00 to 07:00)
    return currentMinutes >= startMinutes || currentMinutes <= endMinutes;
  }
}

/**
 * Computes all concrete LocalDateTime instances for a given selected date
 * and sorts them ascending.
 */
export function generateDayTimeline(
  routines: RoutineItem[],
  selectedDate: Date,
  settings: AppSettings,
  completions: CompletionRecord
): ActivityOccurrence[] {
  const dateKey = formatDateKey(selectedDate);
  const dayOfWeek = selectedDate.getDay(); // 0 = Sun, 6 = Sat
  const dayCompletions = completions[dateKey] || {};

  const occurrences: ActivityOccurrence[] = [];

  for (const item of routines) {
    if (!item.enabled) continue;
    // Check repeat days
    if (item.repeatDays && !item.repeatDays.includes(dayOfWeek)) {
      continue;
    }

    if (item.type === 'fixed' && item.fixedTime) {
      const scheduledTime = parseTimeStringToDate(item.fixedTime, selectedDate);
      const occurrenceId = `${item.id}_${item.fixedTime}`;
      occurrences.push({
        id: occurrenceId,
        routineId: item.id,
        title: item.title,
        description: item.description,
        type: 'fixed',
        category: item.category,
        priority: item.priority,
        scheduledTime,
        isCompleted: !!dayCompletions[occurrenceId],
      });
    } else if (item.type === 'anchor' && item.anchor) {
      // Calculate offset relative to Wake or Sleep time
      const anchorBaseTimeStr = item.anchor === 'wake' ? settings.wakeTime : settings.sleepTime;
      const baseTime = parseTimeStringToDate(anchorBaseTimeStr, selectedDate);
      const offsetMs = (item.anchorOffsetMinutes || 0) * 60 * 1000;
      const scheduledTime = new Date(baseTime.getTime() + offsetMs);
      const occurrenceId = `${item.id}_anchor_${scheduledTime.getHours()}_${scheduledTime.getMinutes()}`;

      occurrences.push({
        id: occurrenceId,
        routineId: item.id,
        title: item.title,
        description: item.description || `${item.anchorOffsetMinutes && item.anchorOffsetMinutes > 0 ? `+${item.anchorOffsetMinutes}m after` : `${item.anchorOffsetMinutes}m before`} ${item.anchor === 'wake' ? 'wake up' : 'bedtime'}`,
        type: 'anchor',
        category: item.category,
        priority: item.priority,
        scheduledTime,
        isCompleted: !!dayCompletions[occurrenceId],
      });
    } else if (item.type === 'range' && item.rangeStartTime && item.rangeEndTime) {
      const scheduledTime = parseTimeStringToDate(item.rangeStartTime, selectedDate);
      const endTime = parseTimeStringToDate(item.rangeEndTime, selectedDate);
      const occurrenceId = `${item.id}_range_${item.rangeStartTime}`;

      occurrences.push({
        id: occurrenceId,
        routineId: item.id,
        title: item.title,
        description: item.description,
        type: 'range',
        category: item.category,
        priority: item.priority,
        scheduledTime,
        endTime,
        isCompleted: !!dayCompletions[occurrenceId],
      });
    } else if (item.type === 'interval' && item.intervalStartTime && item.intervalEndTime && item.intervalMinutes) {
      const start = parseTimeStringToDate(item.intervalStartTime, selectedDate);
      const end = parseTimeStringToDate(item.intervalEndTime, selectedDate);
      const intervalMs = item.intervalMinutes * 60 * 1000;

      const instances: Date[] = [];
      let cur = new Date(start.getTime());
      while (cur.getTime() <= end.getTime()) {
        instances.push(new Date(cur.getTime()));
        cur = new Date(cur.getTime() + intervalMs);
      }

      instances.forEach((instanceTime, index) => {
        const timeStr = `${instanceTime.getHours().toString().padStart(2, '0')}:${instanceTime.getMinutes().toString().padStart(2, '0')}`;
        const occurrenceId = `${item.id}_int_${timeStr}`;
        occurrences.push({
          id: occurrenceId,
          routineId: item.id,
          title: item.title,
          description: item.description || `Every ${formatDuration(item.intervalMinutes!)}`,
          type: 'interval',
          category: item.category,
          priority: item.priority,
          scheduledTime: instanceTime,
          isCompleted: !!dayCompletions[occurrenceId],
          intervalIndex: index + 1,
          intervalTotal: instances.length,
        });
      });
    }
  }

  // Sort ascending by scheduledTime
  occurrences.sort((a, b) => a.scheduledTime.getTime() - b.scheduledTime.getTime());

  return occurrences;
}
