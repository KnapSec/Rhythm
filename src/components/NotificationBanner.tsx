import React, { useEffect, useState } from 'react';
import { ActiveNotification } from '../utils/notifications';
import { Bell, Check, Clock, X } from 'lucide-react';
import { sound } from '../utils/audio';

interface NotificationBannerProps {
  notification: ActiveNotification | null;
  onDismiss: () => void;
  onComplete?: () => void;
  onSnooze?: (mins: number) => void;
}

export const NotificationBanner: React.FC<NotificationBannerProps> = ({
  notification,
  onDismiss,
  onComplete,
  onSnooze,
}) => {
  const [progress, setProgress] = useState(100);

  useEffect(() => {
    if (!notification) return;
    setProgress(100);

    const duration = 12000; // 12 seconds auto-dismiss
    const intervalTime = 100;
    const step = (intervalTime / duration) * 100;

    const timer = setInterval(() => {
      setProgress((prev) => {
        if (prev <= step) {
          clearInterval(timer);
          onDismiss();
          return 0;
        }
        return prev - step;
      });
    }, intervalTime);

    return () => clearInterval(timer);
  }, [notification, onDismiss]);

  if (!notification) return null;

  return (
    <div className="fixed top-4 left-1/2 -translate-x-1/2 z-50 w-full max-w-md px-3 animate-in slide-in-from-top-4 duration-300">
      <div className="bg-slate-900 border-2 border-indigo-500 rounded-3xl p-5 shadow-2xl backdrop-blur-md text-slate-100 relative overflow-hidden">
        {/* Top Progress bar */}
        <div className="absolute top-0 left-0 right-0 h-1 bg-slate-800">
          <div
            className="bg-indigo-500 h-full transition-all linear duration-100"
            style={{ width: `${progress}%` }}
          />
        </div>

        <div className="flex items-start justify-between gap-3 pt-1">
          <div className="flex items-start gap-3">
            <div className="w-10 h-10 rounded-2xl bg-indigo-500/20 text-indigo-300 border border-indigo-500/40 flex items-center justify-center shrink-0">
              <Bell className="w-5 h-5 animate-bounce" />
            </div>
            <div>
              <div className="flex items-center gap-2">
                <span className="text-[10px] font-bold uppercase tracking-wider px-2 py-0.5 rounded-full bg-indigo-500/20 text-indigo-300 border border-indigo-500/40">
                  {notification.isTest ? 'Pipeline Diagnostics' : 'Routine Alarm'}
                </span>
                <span className="text-[11px] font-mono text-slate-400">{notification.time}</span>
              </div>
              <h3 className="text-sm font-bold text-white mt-1">{notification.title}</h3>
              <p className="text-xs text-slate-300 mt-0.5">{notification.body}</p>
            </div>
          </div>

          <button
            onClick={onDismiss}
            className="p-1 rounded-xl text-slate-400 hover:text-white hover:bg-slate-800 transition-colors"
          >
            <X className="w-4 h-4" />
          </button>
        </div>

        {/* Action buttons */}
        <div className="mt-4 pt-3 border-t border-slate-800 flex items-center justify-end gap-2">
          {onSnooze && (
            <button
              onClick={() => {
                onSnooze(10);
                onDismiss();
              }}
              className="px-3.5 py-1.5 rounded-xl bg-slate-800 hover:bg-slate-700 text-slate-200 text-xs font-semibold flex items-center gap-1.5 border border-slate-700"
            >
              <Clock className="w-3.5 h-3.5 text-slate-400" />
              Snooze 10m
            </button>
          )}

          {onComplete && (
            <button
              onClick={() => {
                onComplete();
                sound.playChime('completion');
                sound.triggerHaptic('success');
                onDismiss();
              }}
              className="px-4 py-1.5 rounded-xl bg-indigo-600 hover:bg-indigo-700 text-white text-xs font-bold flex items-center gap-1.5 shadow-xs"
            >
              <Check className="w-3.5 h-3.5 stroke-[3]" />
              Mark Done
            </button>
          )}
        </div>
      </div>
    </div>
  );
};
