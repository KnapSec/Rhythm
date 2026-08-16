import React, { useState } from 'react';
import { 
  BadgeCategory, 
  GamificationState 
} from '../types';
import { 
  calculateLevelFromXP, 
  getLevelTitle, 
  fireCelebrationConfetti 
} from '../utils/gamification';
import { 
  X, 
  Flame, 
  Trophy, 
  Target, 
  Star, 
  Sparkles, 
  Calendar,
  Lock,
  CheckCircle2,
  Share2,
  ShieldCheck
} from 'lucide-react';

interface ProfileStatsModalProps {
  isOpen: boolean;
  onClose: () => void;
  gamification: GamificationState;
  onOpenCalendarExport: () => void;
}

export const ProfileStatsModal: React.FC<ProfileStatsModalProps> = ({
  isOpen,
  onClose,
  gamification,
  onOpenCalendarExport,
}) => {
  const [selectedCategory, setSelectedCategory] = useState<BadgeCategory | 'all'>('all');

  if (!isOpen) return null;

  const { level, currentLevelXp, nextLevelXp, levelProgressPct } = calculateLevelFromXP(gamification.xp);
  const levelTitle = getLevelTitle(level);

  const filteredBadges = selectedCategory === 'all'
    ? gamification.badges
    : gamification.badges.filter((b) => b.category === selectedCategory);

  const unlockedCount = gamification.badges.filter((b) => b.unlocked).length;
  const totalBadges = gamification.badges.length;

  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center p-3 sm:p-4 bg-slate-900/60 backdrop-blur-md overflow-y-auto">
      <div className="bg-white border border-slate-200 rounded-3xl w-full max-w-2xl shadow-2xl text-slate-900 my-8 overflow-hidden">
        {/* Header */}
        <div className="px-6 py-5 border-b border-slate-100 flex items-center justify-between">
          <div className="flex items-center gap-3">
            <div className="w-10 h-10 rounded-2xl bg-amber-50 text-amber-600 border border-amber-100 flex items-center justify-center font-bold text-sm">
              <Trophy className="w-5 h-5" />
            </div>
            <div>
              <span className="text-[10px] font-bold uppercase tracking-widest text-indigo-600 block">
                Gamification & Progress
              </span>
              <h2 className="text-base sm:text-lg font-bold text-slate-900">
                Achievements & Milestones
              </h2>
            </div>
          </div>
          <button
            id="close-profile-modal-btn"
            onClick={onClose}
            className="p-2 rounded-xl text-slate-400 hover:text-slate-700 hover:bg-slate-100 transition-colors"
          >
            <X className="w-5 h-5" />
          </button>
        </div>

        {/* Content Body */}
        <div className="p-6 space-y-6 max-h-[75vh] overflow-y-auto">
          {/* Pure Local Privacy Badge */}
          <div className="p-3.5 rounded-2xl bg-slate-50 border border-slate-200 flex items-center justify-between gap-3 text-xs">
            <div className="flex items-center gap-2.5">
              <div className="w-8 h-8 rounded-xl bg-emerald-50 text-emerald-700 border border-emerald-200 flex items-center justify-center shrink-0">
                <ShieldCheck className="w-4 h-4" />
              </div>
              <div>
                <span className="font-bold text-slate-900">100% Offline & Local Storage</span>
                <p className="text-[11px] text-slate-500">All routines, completion streaks, and badges reside privately on your device.</p>
              </div>
            </div>
            <span className="text-[10px] font-bold px-2 py-0.5 rounded-full bg-emerald-100 text-emerald-800 shrink-0">
              Private Mode
            </span>
          </div>

          {/* Level & XP Hero Bento Card */}
          <div className="bg-linear-to-br from-indigo-900 to-slate-900 rounded-3xl p-6 text-white shadow-md relative overflow-hidden">
            <div className="absolute right-0 top-0 w-48 h-48 bg-indigo-500/10 rounded-full blur-3xl pointer-events-none" />
            
            <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-4 relative z-10">
              <div>
                <span className="text-[11px] font-bold uppercase tracking-widest text-indigo-300">
                  Level {level}
                </span>
                <h3 className="text-xl sm:text-2xl font-black text-white tracking-tight mt-0.5">
                  {levelTitle}
                </h3>
                <p className="text-xs text-indigo-200/80 mt-1">
                  {gamification.xp} Total XP Earned • {currentLevelXp} / {nextLevelXp} XP to Level {level + 1}
                </p>
              </div>

              <button
                id="confetti-boost-btn"
                onClick={fireCelebrationConfetti}
                className="self-start sm:self-auto px-4 py-2 rounded-2xl bg-white/10 hover:bg-white/20 text-white text-xs font-bold backdrop-blur-md border border-white/20 flex items-center gap-2 shadow-xs transition-colors"
              >
                <Sparkles className="w-4 h-4 text-amber-300" />
                Celebrate
              </button>
            </div>

            {/* XP Progress Bar */}
            <div className="mt-5 space-y-1.5 relative z-10">
              <div className="w-full bg-slate-800/80 h-3 rounded-full overflow-hidden p-0.5 border border-indigo-500/30">
                <div 
                  className="bg-linear-to-r from-indigo-500 via-indigo-400 to-emerald-400 h-full rounded-full transition-all duration-500" 
                  style={{ width: `${levelProgressPct}%` }}
                />
              </div>
              <div className="flex justify-between text-[10px] text-indigo-200 font-mono">
                <span>{levelProgressPct}% completed</span>
                <span>+{nextLevelXp - currentLevelXp} XP to next rank</span>
              </div>
            </div>
          </div>

          {/* 4-Up Bento Metric Tiles */}
          <div className="grid grid-cols-2 sm:grid-cols-4 gap-3">
            {/* Current Streak */}
            <div className="bg-slate-50 border border-slate-200 rounded-2xl p-4 shadow-2xs flex flex-col justify-between">
              <div className="flex items-center justify-between">
                <span className="text-[10px] font-bold uppercase text-slate-500 tracking-wider">Current Streak</span>
                <Flame className="w-4 h-4 text-amber-500 fill-amber-400" />
              </div>
              <div className="mt-3">
                <span className="text-2xl sm:text-3xl font-black text-slate-900">{gamification.currentStreak}</span>
                <span className="text-xs font-bold text-slate-500 ml-1">days</span>
              </div>
            </div>

            {/* Longest Streak */}
            <div className="bg-slate-50 border border-slate-200 rounded-2xl p-4 shadow-2xs flex flex-col justify-between">
              <div className="flex items-center justify-between">
                <span className="text-[10px] font-bold uppercase text-slate-500 tracking-wider">Best Record</span>
                <Trophy className="w-4 h-4 text-indigo-600" />
              </div>
              <div className="mt-3">
                <span className="text-2xl sm:text-3xl font-black text-slate-900">{gamification.bestStreak}</span>
                <span className="text-xs font-bold text-slate-500 ml-1">days</span>
              </div>
            </div>

            {/* Total Tasks Done */}
            <div className="bg-slate-50 border border-slate-200 rounded-2xl p-4 shadow-2xs flex flex-col justify-between">
              <div className="flex items-center justify-between">
                <span className="text-[10px] font-bold uppercase text-slate-500 tracking-wider">Completed</span>
                <Target className="w-4 h-4 text-emerald-600" />
              </div>
              <div className="mt-3">
                <span className="text-2xl sm:text-3xl font-black text-slate-900">{gamification.totalCompleted}</span>
                <span className="text-xs font-bold text-slate-500 ml-1">tasks</span>
              </div>
            </div>

            {/* Perfect Days */}
            <div className="bg-slate-50 border border-slate-200 rounded-2xl p-4 shadow-2xs flex flex-col justify-between">
              <div className="flex items-center justify-between">
                <span className="text-[10px] font-bold uppercase text-slate-500 tracking-wider">Perfect Days</span>
                <Star className="w-4 h-4 text-amber-500 fill-amber-400" />
              </div>
              <div className="mt-3">
                <span className="text-2xl sm:text-3xl font-black text-slate-900">{gamification.perfectDays}</span>
                <span className="text-xs font-bold text-slate-500 ml-1">days</span>
              </div>
            </div>
          </div>

          {/* Badges & Milestones Section */}
          <div className="space-y-4">
            <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-2">
              <div>
                <h3 className="text-base font-bold text-slate-900 flex items-center gap-2">
                  <span>Milestone Badges</span>
                  <span className="text-xs font-bold px-2 py-0.5 rounded-full bg-indigo-50 text-indigo-700 border border-indigo-200">
                    {unlockedCount} / {totalBadges} Unlocked
                  </span>
                </h3>
                <p className="text-xs text-slate-500">Earn badges by hitting streak, habit, and volume milestones</p>
              </div>

              {/* Category Filter Pills */}
              <div className="flex flex-wrap items-center gap-1">
                {(['all', 'streak', 'habits', 'volume', 'mastery'] as const).map((cat) => (
                  <button
                    key={cat}
                    onClick={() => setSelectedCategory(cat)}
                    className={`px-2.5 py-1 rounded-xl text-xs font-bold transition-colors ${
                      selectedCategory === cat
                        ? 'bg-indigo-600 text-white shadow-2xs'
                        : 'bg-slate-100 text-slate-600 hover:bg-slate-200'
                    }`}
                  >
                    {cat.charAt(0).toUpperCase() + cat.slice(1)}
                  </button>
                ))}
              </div>
            </div>

            {/* Badges Grid */}
            <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
              {filteredBadges.map((badge) => {
                const pct = Math.round((badge.progress / badge.maxProgress) * 100);
                return (
                  <div
                    key={badge.id}
                    className={`p-4 rounded-2xl border transition-all flex items-start gap-3.5 ${
                      badge.unlocked
                        ? 'bg-white border-indigo-200 shadow-xs ring-1 ring-indigo-500/10'
                        : 'bg-slate-50 border-slate-200 opacity-60'
                    }`}
                  >
                    <div className={`w-12 h-12 rounded-2xl flex items-center justify-center text-2xl shrink-0 ${
                      badge.unlocked
                        ? 'bg-indigo-50 border border-indigo-200 shadow-2xs'
                        : 'bg-slate-200/80 border border-slate-300 grayscale'
                    }`}>
                      {badge.unlocked ? badge.icon : <Lock className="w-5 h-5 text-slate-400" />}
                    </div>

                    <div className="flex-1 min-w-0">
                      <div className="flex items-center justify-between gap-1">
                        <h4 className="text-sm font-bold text-slate-900 truncate">
                          {badge.name}
                        </h4>
                        {badge.unlocked ? (
                          <span className="text-[10px] font-bold text-emerald-700 bg-emerald-50 px-1.5 py-0.2 rounded-full border border-emerald-200 flex items-center gap-0.5">
                            <CheckCircle2 className="w-2.5 h-2.5" />
                            Unlocked
                          </span>
                        ) : (
                          <span className="text-[10px] font-mono font-bold text-slate-500">
                            {badge.progress}/{badge.maxProgress}
                          </span>
                        )}
                      </div>

                      <p className="text-xs text-slate-500 mt-0.5 leading-snug">
                        {badge.description}
                      </p>

                      {!badge.unlocked && (
                        <div className="mt-2 w-full bg-slate-200 h-1.5 rounded-full overflow-hidden">
                          <div 
                            className="bg-indigo-600 h-full rounded-full transition-all" 
                            style={{ width: `${Math.min(100, pct)}%` }}
                          />
                        </div>
                      )}
                    </div>
                  </div>
                );
              })}
            </div>
          </div>

          {/* Calendar Export Banner */}
          <div className="p-4 rounded-2xl bg-indigo-50/70 border border-indigo-100 flex flex-col sm:flex-row sm:items-center justify-between gap-3">
            <div className="flex items-center gap-3">
              <div className="w-9 h-9 rounded-xl bg-indigo-600 text-white flex items-center justify-center shadow-2xs">
                <Calendar className="w-4 h-4" />
              </div>
              <div>
                <h4 className="text-xs font-bold text-slate-900">Device Calendar Sync</h4>
                <p className="text-[11px] text-slate-600">Export routines and reminders directly to Google Calendar or Apple Calendar</p>
              </div>
            </div>
            <button
              id="profile-open-calendar-export-btn"
              onClick={onOpenCalendarExport}
              className="px-3.5 py-2 rounded-xl bg-white hover:bg-slate-50 text-indigo-700 border border-indigo-200 font-bold text-xs shadow-2xs flex items-center gap-1.5 transition-colors shrink-0"
            >
              <Share2 className="w-3.5 h-3.5" />
              Export Schedule
            </button>
          </div>
        </div>
      </div>
    </div>
  );
};
