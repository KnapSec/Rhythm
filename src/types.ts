export type RoutineType = 'fixed' | 'anchor' | 'interval' | 'range';

export type AnchorType = 'wake' | 'sleep';

export type RoutineCategory = 
  | 'health' 
  | 'focus' 
  | 'mindfulness' 
  | 'movement' 
  | 'nutrition' 
  | 'sleep' 
  | 'general';

export type PriorityLevel = 'urgent' | 'normal' | 'gentle';

export interface RoutineItem {
  id: string;
  title: string;
  description?: string;
  type: RoutineType;
  category: RoutineCategory;
  priority: PriorityLevel;
  enabled: boolean;
  repeatDays: number[]; // 0=Sun, 1=Mon, ..., 6=Sat

  // Type-specific configs
  fixedTime?: string; // "07:30" (HH:mm)
  
  // Anchor config
  anchor?: AnchorType;
  anchorOffsetMinutes?: number; // e.g. +30 (after), -15 (before)

  // Interval config
  intervalMinutes?: number; // e.g. 90 (every 1.5h)
  intervalStartTime?: string; // "09:00"
  intervalEndTime?: string; // "19:00"

  // Range config
  rangeStartTime?: string; // "14:00"
  rangeEndTime?: string; // "16:30"

  soundEnabled?: boolean;
  vibrateEnabled?: boolean;
  createdAt: number;
}

export interface ActivityOccurrence {
  id: string; // Unique occurrence id (e.g. `${itemId}_${time}`)
  routineId: string;
  title: string;
  description?: string;
  type: RoutineType;
  category: RoutineCategory;
  priority: PriorityLevel;
  scheduledTime: Date; // Concrete local DateTime
  endTime?: Date; // For ranges
  isCompleted: boolean;
  completedAt?: string;
  isSnoozed?: boolean;
  snoozedUntil?: Date;
  isIntervalParent?: boolean;
  intervalIndex?: number;
  intervalTotal?: number;
  intervalChildren?: ActivityOccurrence[];
}

export interface AppSettings {
  wakeTime: string; // "07:00"
  sleepTime: string; // "23:00"
  quietHoursEnabled: boolean;
  quietHoursStart: string; // "22:00"
  quietHoursEnd: string; // "06:30"
  soundEnabled: boolean;
  soundType: 'crystal' | 'zen' | 'energetic' | 'classic';
  vibrationEnabled: boolean;
  autoSnoozeMinutes: number;
  notificationsAllowed: boolean;
}

export interface CompletionRecord {
  [dateStr: string]: {
    [occurrenceId: string]: boolean;
  };
}

export interface StreakData {
  currentStreak: number;
  bestStreak: number;
  lastActiveDate: string;
}

export type BadgeCategory = 'streak' | 'habits' | 'volume' | 'mastery';

export interface Badge {
  id: string;
  name: string;
  description: string;
  category: BadgeCategory;
  icon: string;
  unlocked: boolean;
  unlockedAt?: number;
  progress: number;
  maxProgress: number;
}

export interface GamificationState {
  totalCompleted: number;
  currentStreak: number;
  bestStreak: number;
  perfectDays: number;
  xp: number;
  level: number;
  badges: Badge[];
  lastActiveDate: string;
  categoryStats: {
    health: number;
    focus: number;
    mindfulness: number;
    movement: number;
    nutrition: number;
    sleep: number;
    general: number;
  };
}
