import { ActivityOccurrence, AppSettings } from '../types';
import { sound } from './audio';
import { isWithinQuietHours } from './timeline';

export interface ActiveNotification {
  id: string;
  title: string;
  body: string;
  category: string;
  time: string;
  isTest?: boolean;
}

export async function requestNotificationPermission(): Promise<boolean> {
  if (typeof window === 'undefined' || !('Notification' in window)) {
    return false;
  }
  try {
    const permission = await Notification.requestPermission();
    return permission === 'granted';
  } catch {
    return false;
  }
}

export function checkNotificationPermission(): boolean {
  if (typeof window === 'undefined' || !('Notification' in window)) {
    return false;
  }
  return Notification.permission === 'granted';
}

export function triggerNotificationAlert(
  title: string,
  body: string,
  category: string,
  settings: AppSettings,
  onInAppBanner: (notif: ActiveNotification) => void,
  isTest = false,
  isUrgent = false
) {
  const now = new Date();
  const timeStr = now.toLocaleTimeString([], { hour: 'numeric', minute: '2-digit' });

  // Quiet hours check
  const inQuietHours = isWithinQuietHours(now, settings);
  const allowSound = isTest || !inQuietHours || isUrgent;

  // Sound & Haptic
  if (settings.soundEnabled && allowSound) {
    sound.playChime(settings.soundType);
  }
  if (settings.vibrationEnabled && allowSound) {
    sound.triggerHaptic(isUrgent ? 'alert' : 'tick');
  }

  // Native Browser Notification
  if (checkNotificationPermission()) {
    try {
      new Notification(title, {
        body,
        icon: '/favicon.ico',
        tag: `rhythm-${Date.now()}`,
        requireInteraction: isUrgent,
      });
    } catch {
      // Notification failed in iframe or restricted context
    }
  }

  // Always trigger high-visibility in-app heads-up banner
  onInAppBanner({
    id: `notif-${Date.now()}`,
    title,
    body,
    category,
    time: timeStr,
    isTest,
  });
}
