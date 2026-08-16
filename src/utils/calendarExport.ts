import { ActivityOccurrence, AppSettings, RoutineItem } from '../types';
import { formatTimeDisplay, parseTimeStringToDate } from './timeline';

/**
 * Formats a Date object into iCalendar UTC/Local format: YYYYMMDDTHHMMSS
 */
function formatIcsDateTime(date: Date): string {
  const y = date.getFullYear();
  const m = String(date.getMonth() + 1).padStart(2, '0');
  const d = String(date.getDate()).padStart(2, '0');
  const hh = String(date.getHours()).padStart(2, '0');
  const mm = String(date.getMinutes()).padStart(2, '0');
  const ss = String(date.getSeconds()).padStart(2, '0');
  return `${y}${m}${d}T${hh}${mm}${ss}`;
}

const DAY_MAP_ICAL = ['SU', 'MO', 'TU', 'WE', 'TH', 'FR', 'SA'];

/**
 * Generates a direct Google Calendar Web Create URL
 */
export function generateGoogleCalendarUrl(
  title: string,
  description: string | undefined,
  startDate: Date,
  endDate?: Date,
  repeatDays?: number[]
): string {
  const startStr = formatIcsDateTime(startDate);
  const end = endDate || new Date(startDate.getTime() + 30 * 60 * 1000); // 30 min default duration
  const endStr = formatIcsDateTime(end);

  const params = new URLSearchParams({
    action: 'TEMPLATE',
    text: `[Rhythm] ${title}`,
    dates: `${startStr}/${endStr}`,
    details: description 
      ? `${description}\n\nScheduled via Rhythm Routine Reminder.` 
      : 'Scheduled via Rhythm Routine Reminder.',
  });

  if (repeatDays && repeatDays.length > 0 && repeatDays.length < 7) {
    const daysStr = repeatDays.map((d) => DAY_MAP_ICAL[d]).join(',');
    params.set('recur', `RRULE:FREQ=WEEKLY;BYDAY=${daysStr}`);
  } else if (repeatDays && repeatDays.length === 7) {
    params.set('recur', 'RRULE:FREQ=DAILY');
  }

  return `https://calendar.google.com/calendar/render?${params.toString()}`;
}

/**
 * Opens Google Calendar event creation in a new tab or window
 */
export function openGoogleCalendarEvent(
  title: string,
  description: string | undefined,
  startDate: Date,
  endDate?: Date,
  repeatDays?: number[]
): void {
  const url = generateGoogleCalendarUrl(title, description, startDate, endDate, repeatDays);
  window.open(url, '_blank', 'noopener,noreferrer');
}

/**
 * Generates single VEVENT block for .ics calendar export
 */
function createIcsVEvent(
  uid: string,
  title: string,
  description: string | undefined,
  startDate: Date,
  endDate: Date,
  repeatDays?: number[]
): string {
  const startStr = formatIcsDateTime(startDate);
  const endStr = formatIcsDateTime(endDate);
  const nowStr = formatIcsDateTime(new Date());

  let rrule = '';
  if (repeatDays && repeatDays.length > 0 && repeatDays.length < 7) {
    const daysStr = repeatDays.map((d) => DAY_MAP_ICAL[d]).join(',');
    rrule = `RRULE:FREQ=WEEKLY;BYDAY=${daysStr}\r\n`;
  } else if (repeatDays && repeatDays.length === 7) {
    rrule = 'RRULE:FREQ=DAILY\r\n';
  }

  return [
    'BEGIN:VEVENT',
    `UID:${uid}@rhythm-app.local`,
    `DTSTAMP:${nowStr}`,
    `DTSTART:${startStr}`,
    `DTEND:${endStr}`,
    rrule.trim(),
    `SUMMARY:[Rhythm] ${title.replace(/\n/g, ' ')}`,
    `DESCRIPTION:${(description || 'Scheduled via Rhythm Routine Reminder').replace(/\n/g, '\\n')}`,
    'STATUS:CONFIRMED',
    'BEGIN:VALARM',
    'TRIGGER:-PT0M',
    'ACTION:DISPLAY',
    `DESCRIPTION:Reminder: ${title.replace(/\n/g, ' ')}`,
    'END:VALARM',
    'END:VEVENT',
  ].filter(Boolean).join('\r\n');
}

/**
 * Triggers a browser download for a .ics string payload
 */
export function triggerIcsDownload(filename: string, icsContent: string): void {
  const blob = new Blob([icsContent], { type: 'text/calendar;charset=utf-8' });
  const url = URL.createObjectURL(blob);
  const link = document.createElement('a');
  link.href = url;
  link.setAttribute('download', filename.endsWith('.ics') ? filename : `${filename}.ics`);
  document.body.appendChild(link);
  link.click();
  document.body.removeChild(link);
  URL.revokeObjectURL(url);
}

/**
 * Exports a single occurrence to an .ics file download
 */
export function exportOccurrenceToIcs(occurrence: ActivityOccurrence): void {
  const startDate = occurrence.scheduledTime;
  const endDate = occurrence.endTime || new Date(startDate.getTime() + 30 * 60 * 1000);
  
  const vEvent = createIcsVEvent(
    occurrence.id,
    occurrence.title,
    occurrence.description,
    startDate,
    endDate
  );

  const ics = [
    'BEGIN:VCALENDAR',
    'VERSION:2.0',
    'PRODID:-//Rhythm Routine Reminder//EN',
    'CALSCALE:GREGORIAN',
    'METHOD:PUBLISH',
    vEvent,
    'END:VCALENDAR',
  ].join('\r\n');

  const cleanTitle = occurrence.title.toLowerCase().replace(/[^a-z0-9]/g, '_').slice(0, 25);
  triggerIcsDownload(`rhythm_${cleanTitle}.ics`, ics);
}

/**
 * Exports an entire day's occurrences timeline to an .ics calendar file
 */
export function exportDayTimelineToIcs(occurrences: ActivityOccurrence[], date: Date): void {
  if (occurrences.length === 0) return;

  const vEvents = occurrences.map((occ) => {
    const start = occ.scheduledTime;
    const end = occ.endTime || new Date(start.getTime() + 30 * 60 * 1000);
    return createIcsVEvent(occ.id, occ.title, occ.description, start, end);
  });

  const ics = [
    'BEGIN:VCALENDAR',
    'VERSION:2.0',
    'PRODID:-//Rhythm Routine Reminder//EN',
    'CALSCALE:GREGORIAN',
    'METHOD:PUBLISH',
    ...vEvents,
    'END:VCALENDAR',
  ].join('\r\n');

  const y = date.getFullYear();
  const m = String(date.getMonth() + 1).padStart(2, '0');
  const d = String(date.getDate()).padStart(2, '0');
  triggerIcsDownload(`rhythm_schedule_${y}-${m}-${d}.ics`, ics);
}

/**
 * Exports all defined routines as recurring calendar schedule
 */
export function exportAllRoutinesToIcs(routines: RoutineItem[], settings: AppSettings): void {
  const baseDate = new Date();
  const vEvents: string[] = [];

  routines.filter((r) => r.enabled).forEach((item) => {
    if (item.type === 'fixed' && item.fixedTime) {
      const start = parseTimeStringToDate(item.fixedTime, baseDate);
      const end = new Date(start.getTime() + 30 * 60 * 1000);
      vEvents.push(createIcsVEvent(item.id, item.title, item.description, start, end, item.repeatDays));
    } else if (item.type === 'anchor' && item.anchor) {
      const anchorBaseTimeStr = item.anchor === 'wake' ? settings.wakeTime : settings.sleepTime;
      const baseTime = parseTimeStringToDate(anchorBaseTimeStr, baseDate);
      const offsetMs = (item.anchorOffsetMinutes || 0) * 60 * 1000;
      const start = new Date(baseTime.getTime() + offsetMs);
      const end = new Date(start.getTime() + 30 * 60 * 1000);
      vEvents.push(createIcsVEvent(item.id, item.title, item.description, start, end, item.repeatDays));
    } else if (item.type === 'range' && item.rangeStartTime && item.rangeEndTime) {
      const start = parseTimeStringToDate(item.rangeStartTime, baseDate);
      const end = parseTimeStringToDate(item.rangeEndTime, baseDate);
      vEvents.push(createIcsVEvent(item.id, item.title, item.description, start, end, item.repeatDays));
    } else if (item.type === 'interval' && item.intervalStartTime && item.intervalEndTime && item.intervalMinutes) {
      const start = parseTimeStringToDate(item.intervalStartTime, baseDate);
      const end = parseTimeStringToDate(item.intervalEndTime, baseDate);
      vEvents.push(createIcsVEvent(item.id, `${item.title} (Interval Routine)`, item.description || `Repeats every ${item.intervalMinutes}m`, start, end, item.repeatDays));
    }
  });

  if (vEvents.length === 0) return;

  const ics = [
    'BEGIN:VCALENDAR',
    'VERSION:2.0',
    'PRODID:-//Rhythm Routine Reminder//EN',
    'CALSCALE:GREGORIAN',
    'METHOD:PUBLISH',
    ...vEvents,
    'END:VCALENDAR',
  ].join('\r\n');

  triggerIcsDownload('rhythm_recurring_routines.ics', ics);
}
