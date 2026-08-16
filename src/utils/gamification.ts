import confetti from 'canvas-confetti';
import { Badge, CompletionRecord, GamificationState, RoutineItem, RoutineCategory } from '../types';
import { formatDateKey } from './timeline';

export const INITIAL_BADGES: Badge[] = [
  {
    id: 'streak_3',
    name: '3-Day Kickstart',
    description: 'Maintain a daily routine completion streak for 3 consecutive days.',
    category: 'streak',
    icon: '⚡',
    unlocked: false,
    progress: 0,
    maxProgress: 3,
  },
  {
    id: 'streak_7',
    name: '7-Day Streak',
    description: 'Achieve a full week of continuous routine consistency.',
    category: 'streak',
    icon: '🔥',
    unlocked: false,
    progress: 0,
    maxProgress: 7,
  },
  {
    id: 'streak_14',
    name: 'Fortnight Flow',
    description: 'Crush your habits for 14 continuous days without breaking cadence.',
    category: 'streak',
    icon: '🚀',
    unlocked: false,
    progress: 0,
    maxProgress: 14,
  },
  {
    id: 'streak_30',
    name: '30-Day Legend',
    description: 'Complete 30 consecutive days of mindful execution.',
    category: 'streak',
    icon: '👑',
    unlocked: false,
    progress: 0,
    maxProgress: 30,
  },
  {
    id: 'morning_person',
    name: 'Morning Person',
    description: 'Complete 5 morning routines before 9:00 AM.',
    category: 'habits',
    icon: '🌅',
    unlocked: false,
    progress: 0,
    maxProgress: 5,
  },
  {
    id: 'productivity_pro',
    name: 'Productivity Pro',
    description: 'Complete 50 total routines across your daily timeline.',
    category: 'volume',
    icon: '🎯',
    unlocked: false,
    progress: 0,
    maxProgress: 50,
  },
  {
    id: 'century_club',
    name: 'Century Club',
    description: 'Reach 100 total completed routine milestones.',
    category: 'volume',
    icon: '🏆',
    unlocked: false,
    progress: 0,
    maxProgress: 100,
  },
  {
    id: 'mindfulness_master',
    name: 'Mindfulness Master',
    description: 'Complete 10 mindfulness, breathing, or meditation routines.',
    category: 'mastery',
    icon: '🧘',
    unlocked: false,
    progress: 0,
    maxProgress: 10,
  },
  {
    id: 'health_hero',
    name: 'Health & Movement',
    description: 'Complete 20 health, workout, or active movement routines.',
    category: 'mastery',
    icon: '🏃',
    unlocked: false,
    progress: 0,
    maxProgress: 20,
  },
  {
    id: 'interval_ace',
    name: 'Hydration & Nudge Ace',
    description: 'Check off 15 interval nudges (water, posture, stretch breaks).',
    category: 'habits',
    icon: '💧',
    unlocked: false,
    progress: 0,
    maxProgress: 15,
  },
  {
    id: 'night_owl',
    name: 'Evening Wind-Down',
    description: 'Complete 5 evening routines or sleep preparation anchors.',
    category: 'habits',
    icon: '🌙',
    unlocked: false,
    progress: 0,
    maxProgress: 5,
  },
  {
    id: 'perfect_day',
    name: 'Flawless Execution',
    description: 'Achieve 100% completion on all scheduled routines in a single day.',
    category: 'mastery',
    icon: '⭐',
    unlocked: false,
    progress: 0,
    maxProgress: 1,
  },
];

export const INITIAL_GAMIFICATION_STATE: GamificationState = {
  totalCompleted: 0,
  currentStreak: 0,
  bestStreak: 0,
  perfectDays: 0,
  xp: 0,
  level: 1,
  badges: INITIAL_BADGES,
  lastActiveDate: '',
  categoryStats: {
    health: 0,
    focus: 0,
    mindfulness: 0,
    movement: 0,
    nutrition: 0,
    sleep: 0,
    general: 0,
  },
};

/**
 * Calculates current level and next level progress from XP
 */
export function calculateLevelFromXP(xp: number): { level: number; currentLevelXp: number; nextLevelXp: number; levelProgressPct: number } {
  // Level threshold curve: Level 1: 0, Level 2: 100, Level 3: 250, Level 4: 450, Level 5: 700...
  // XP formula: requiredXP = (level - 1) * 100 + ((level - 1) * (level - 2) * 25)
  let level = 1;
  let prevThreshold = 0;
  let nextThreshold = 100;

  while (xp >= nextThreshold) {
    level++;
    prevThreshold = nextThreshold;
    nextThreshold = Math.round(prevThreshold + 100 + (level * 35));
  }

  const xpInLevel = xp - prevThreshold;
  const levelSpan = nextThreshold - prevThreshold;
  const levelProgressPct = Math.min(100, Math.max(0, Math.round((xpInLevel / levelSpan) * 100)));

  return {
    level,
    currentLevelXp: xpInLevel,
    nextLevelXp: levelSpan,
    levelProgressPct,
  };
}

/**
 * Level title names for gamification rank
 */
export function getLevelTitle(level: number): string {
  if (level <= 1) return 'Novice Rhythm';
  if (level === 2) return 'Steady Pacer';
  if (level === 3) return 'Habit Architect';
  if (level === 4) return 'Flow State Adept';
  if (level === 5) return 'Master of Cadence';
  if (level === 6) return 'Circadian Champion';
  if (level === 7) return 'Titan of Discipline';
  return 'Transcendent Achiever';
}

/**
 * Evaluates streaks from completion records across the calendar
 */
export function calculateStreaks(completions: CompletionRecord): { currentStreak: number; bestStreak: number; perfectDays: number } {
  const activeDateKeys = Object.keys(completions)
    .filter((k) => Object.values(completions[k] || {}).some((v) => v === true))
    .sort();

  if (activeDateKeys.length === 0) {
    return { currentStreak: 0, bestStreak: 0, perfectDays: 0 };
  }

  let bestStreak = 0;
  let currentStreak = 0;
  let tempStreak = 0;
  let lastDate: Date | null = null;

  const todayStr = formatDateKey(new Date());
  const yesterday = new Date();
  yesterday.setDate(yesterday.getDate() - 1);
  const yesterdayStr = formatDateKey(yesterday);

  for (const dateKey of activeDateKeys) {
    const [y, m, d] = dateKey.split('-').map(Number);
    const currentDate = new Date(y, m - 1, d);

    if (!lastDate) {
      tempStreak = 1;
    } else {
      const diffTime = currentDate.getTime() - lastDate.getTime();
      const diffDays = Math.round(diffTime / (1000 * 60 * 60 * 24));

      if (diffDays === 1) {
        tempStreak++;
      } else if (diffDays > 1) {
        tempStreak = 1;
      }
    }

    if (tempStreak > bestStreak) {
      bestStreak = tempStreak;
    }
    lastDate = currentDate;
  }

  // Check if current streak includes today or yesterday
  const hasActivityToday = activeDateKeys.includes(todayStr);
  const hasActivityYesterday = activeDateKeys.includes(yesterdayStr);

  if (hasActivityToday || hasActivityYesterday) {
    currentStreak = tempStreak;
  } else {
    currentStreak = 0;
  }

  return {
    currentStreak,
    bestStreak,
    perfectDays: activeDateKeys.length,
  };
}

/**
 * Evaluates gamification state, badges, XP, and triggers confetti if new badge unlocked
 */
export function evaluateGamification(
  currentState: GamificationState,
  completions: CompletionRecord,
  routines: RoutineItem[]
): { updatedState: GamificationState; newlyUnlockedBadges: Badge[] } {
  const { currentStreak, bestStreak } = calculateStreaks(completions);

  // Count metrics
  let totalCompleted = 0;
  let morningCompleted = 0;
  let nightCompleted = 0;
  let intervalCompleted = 0;
  let perfectDaysCount = 0;

  const categoryCounts: Record<RoutineCategory, number> = {
    health: 0,
    focus: 0,
    mindfulness: 0,
    movement: 0,
    nutrition: 0,
    sleep: 0,
    general: 0,
  };

  // Map routineId to RoutineItem for quick lookup
  const routineMap = new Map(routines.map((r) => [r.id, r]));

  Object.entries(completions).forEach(([dateKey, dayRecords]) => {
    let dayTotalCompleted = 0;
    Object.entries(dayRecords).forEach(([occId, isDone]) => {
      if (!isDone) return;
      totalCompleted++;
      dayTotalCompleted++;

      // Extract routine ID from occurrence id
      const parts = occId.split('_');
      const routineId = parts[0];
      const routine = routineMap.get(routineId);

      if (routine) {
        categoryCounts[routine.category] = (categoryCounts[routine.category] || 0) + 1;
        if (routine.type === 'interval') intervalCompleted++;
        if (routine.category === 'sleep' || routine.anchor === 'sleep') nightCompleted++;
        if (routine.anchor === 'wake' || (routine.fixedTime && parseInt(routine.fixedTime.split(':')[0], 10) < 9)) {
          morningCompleted++;
        }
      }
    });

    if (dayTotalCompleted >= 4) {
      perfectDaysCount++;
    }
  });

  // Calculate XP
  const xp = (totalCompleted * 25) + (currentStreak * 50) + (perfectDaysCount * 60);
  const { level } = calculateLevelFromXP(xp);

  // Update badges
  const newlyUnlockedBadges: Badge[] = [];
  const existingBadges = currentState.badges || INITIAL_BADGES;

  const updatedBadges = existingBadges.map((badge) => {
    let progress = 0;

    switch (badge.id) {
      case 'streak_3':
        progress = currentStreak;
        break;
      case 'streak_7':
        progress = currentStreak;
        break;
      case 'streak_14':
        progress = currentStreak;
        break;
      case 'streak_30':
        progress = currentStreak;
        break;
      case 'morning_person':
        progress = morningCompleted;
        break;
      case 'productivity_pro':
        progress = totalCompleted;
        break;
      case 'century_club':
        progress = totalCompleted;
        break;
      case 'mindfulness_master':
        progress = categoryCounts.mindfulness;
        break;
      case 'health_hero':
        progress = (categoryCounts.health || 0) + (categoryCounts.movement || 0);
        break;
      case 'interval_ace':
        progress = intervalCompleted;
        break;
      case 'night_owl':
        progress = nightCompleted;
        break;
      case 'perfect_day':
        progress = perfectDaysCount > 0 ? 1 : 0;
        break;
      default:
        progress = badge.progress;
    }

    const isNowUnlocked = progress >= badge.maxProgress;
    const wasUnlocked = badge.unlocked;

    if (isNowUnlocked && !wasUnlocked) {
      newlyUnlockedBadges.push({
        ...badge,
        unlocked: true,
        unlockedAt: Date.now(),
        progress: Math.min(badge.maxProgress, progress),
      });
    }

    return {
      ...badge,
      progress: Math.min(badge.maxProgress, progress),
      unlocked: wasUnlocked || isNowUnlocked,
      unlockedAt: badge.unlockedAt || (isNowUnlocked ? Date.now() : undefined),
    };
  });

  const updatedState: GamificationState = {
    totalCompleted,
    currentStreak,
    bestStreak,
    perfectDays: perfectDaysCount,
    xp,
    level,
    badges: updatedBadges,
    lastActiveDate: formatDateKey(new Date()),
    categoryStats: categoryCounts,
  };

  return {
    updatedState,
    newlyUnlockedBadges,
  };
}

/**
 * Fires celebration confetti on screen
 */
export function fireCelebrationConfetti() {
  try {
    confetti({
      particleCount: 80,
      spread: 70,
      origin: { y: 0.6 },
      colors: ['#6366f1', '#10b981', '#f59e0b', '#06b6d4', '#ec4899'],
    });
  } catch (e) {
    // safe fallback
  }
}
