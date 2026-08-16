import React, { useState, useEffect } from 'react';
import { AppSettings, RoutineItem } from '../types';
import { 
  X, 
  Bell, 
  Moon, 
  Volume2, 
  Vibrate, 
  Smartphone, 
  Download, 
  Upload, 
  RotateCcw, 
  Play, 
  CheckCircle2, 
  ShieldAlert,
  Clock
} from 'lucide-react';
import { sound } from '../utils/audio';
import { requestNotificationPermission, checkNotificationPermission, triggerNotificationAlert, ActiveNotification } from '../utils/notifications';

interface SettingsModalProps {
  settings: AppSettings;
  onUpdateSettings: (newSettings: AppSettings) => void;
  onClose: () => void;
  onOpenPhoneGuide: () => void;
  routines: RoutineItem[];
  onImportRoutines: (imported: RoutineItem[]) => void;
  onResetDefaults: () => void;
  onTriggerBanner: (notif: ActiveNotification) => void;
}

export const SettingsModal: React.FC<SettingsModalProps> = ({
  settings,
  onUpdateSettings,
  onClose,
  onOpenPhoneGuide,
  routines,
  onImportRoutines,
  onResetDefaults,
  onTriggerBanner,
}) => {
  const [localSettings, setLocalSettings] = useState<AppSettings>({ ...settings });
  const [browserPermGranted, setBrowserPermGranted] = useState(checkNotificationPermission());
  const [testCountdown, setTestCountdown] = useState<number | null>(null);
  const [testActive, setTestActive] = useState(false);

  // 15-second test alarm countdown logic
  useEffect(() => {
    let interval: NodeJS.Timeout;
    if (testCountdown !== null && testCountdown > 0) {
      interval = setInterval(() => {
        setTestCountdown((prev) => (prev !== null && prev > 0 ? prev - 1 : 0));
      }, 1000);
    } else if (testCountdown === 0) {
      // Fire alarm pipeline test!
      triggerNotificationAlert(
        '🚨 Alarm Pipeline Test Triggered!',
        'Exact scheduler successfully verified end-to-end. Sound, vibration & banner verified.',
        'health',
        localSettings,
        onTriggerBanner,
        true, // isTest
        true  // isUrgent
      );
      setTestCountdown(null);
      setTestActive(false);
    }
    return () => clearInterval(interval);
  }, [testCountdown, localSettings, onTriggerBanner]);

  const handleStart15sTest = () => {
    setTestActive(true);
    setTestCountdown(15);
  };

  const handleCancelTest = () => {
    setTestActive(false);
    setTestCountdown(null);
  };

  const handleRequestPermission = async () => {
    const granted = await requestNotificationPermission();
    setBrowserPermGranted(granted);
    const updated = { ...localSettings, notificationsAllowed: granted };
    setLocalSettings(updated);
    onUpdateSettings(updated);
  };

  const handleChange = <K extends keyof AppSettings>(key: K, value: AppSettings[K]) => {
    const updated = { ...localSettings, [key]: value };
    setLocalSettings(updated);
    onUpdateSettings(updated);
  };

  const handleExportBackup = () => {
    const dataStr = 'data:text/json;charset=utf-8,' + encodeURIComponent(JSON.stringify({
      version: '1.0',
      exportedAt: new Date().toISOString(),
      settings: localSettings,
      routines,
    }, null, 2));
    const downloadAnchor = document.createElement('a');
    downloadAnchor.setAttribute('href', dataStr);
    downloadAnchor.setAttribute('download', `rhythm-routines-backup-${new Date().toISOString().slice(0, 10)}.json`);
    document.body.appendChild(downloadAnchor);
    downloadAnchor.click();
    downloadAnchor.remove();
  };

  const handleImportBackup = (e: React.ChangeEvent<HTMLInputElement>) => {
    const file = e.target.files?.[0];
    if (!file) return;
    const reader = new FileReader();
    reader.onload = (event) => {
      try {
        const parsed = JSON.parse(event.target?.result as string);
        if (parsed.routines && Array.isArray(parsed.routines)) {
          onImportRoutines(parsed.routines);
          if (parsed.settings) {
            onUpdateSettings(parsed.settings);
            setLocalSettings(parsed.settings);
          }
          alert('Routines and settings imported successfully!');
        }
      } catch {
        alert('Invalid JSON backup file.');
      }
    };
    reader.readAsText(file);
  };

  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center p-3 sm:p-4 bg-slate-900/60 backdrop-blur-md overflow-y-auto">
      <div className="bg-white border border-slate-200 rounded-3xl w-full max-w-lg shadow-2xl text-slate-900 my-8 overflow-hidden">
        {/* Header */}
        <div className="px-6 py-5 border-b border-slate-100 flex items-center justify-between">
          <div className="flex items-center gap-3">
            <div className="w-10 h-10 rounded-2xl bg-indigo-50 text-indigo-600 border border-indigo-100 flex items-center justify-center font-bold text-sm">
              ⚙
            </div>
            <div>
              <span className="text-[10px] font-bold uppercase tracking-widest text-indigo-600 block">Configuration</span>
              <h2 className="text-base sm:text-lg font-bold text-slate-900">App Settings & Diagnostics</h2>
              <p className="text-xs text-slate-500">Manage anchors, quiet hours, and alarm reliability</p>
            </div>
          </div>
          <button
            id="close-settings-btn"
            onClick={onClose}
            className="p-2 rounded-xl text-slate-400 hover:text-slate-700 hover:bg-slate-100 transition-colors"
          >
            <X className="w-5 h-5" />
          </button>
        </div>

        {/* Settings Body */}
        <div className="p-6 space-y-6 max-h-[75vh] overflow-y-auto">
          {/* Diagnostic Test Section */}
          <div className="p-5 rounded-3xl bg-indigo-50/70 border border-indigo-100 relative overflow-hidden shadow-xs">
            <div className="flex items-start justify-between gap-3 mb-2">
              <div className="flex items-center gap-2.5">
                <div className="w-8 h-8 rounded-xl bg-indigo-600 text-white flex items-center justify-center shadow-xs">
                  <Bell className="w-4 h-4" />
                </div>
                <div>
                  <h3 className="text-sm font-bold text-slate-900">Alarm Pipeline Diagnostic</h3>
                  <p className="text-xs text-slate-500">Test exact background notification & sound</p>
                </div>
              </div>

              {!testActive ? (
                <button
                  id="test-15s-btn"
                  onClick={handleStart15sTest}
                  className="px-3.5 py-1.5 rounded-xl bg-indigo-600 hover:bg-indigo-700 text-white font-bold text-xs flex items-center gap-1.5 shadow-xs transition-transform active:scale-95"
                >
                  <Play className="w-3 h-3 fill-white" />
                  Test in 15s
                </button>
              ) : (
                <button
                  id="cancel-test-btn"
                  onClick={handleCancelTest}
                  className="px-3.5 py-1.5 rounded-xl bg-rose-100 text-rose-700 border border-rose-200 text-xs font-bold hover:bg-rose-200"
                >
                  Cancel
                </button>
              )}
            </div>

            {testActive && testCountdown !== null && (
              <div className="mt-3 p-3.5 rounded-2xl bg-white border border-indigo-200 text-center space-y-2">
                <div className="text-2xl font-mono font-black text-indigo-600 animate-pulse">
                  00:{testCountdown.toString().padStart(2, '0')}
                </div>
                <p className="text-xs text-slate-600 font-medium">
                  Waiting 15 seconds to simulate scheduled exact reminder execution...
                </p>
                <div className="w-full bg-slate-100 h-2 rounded-full overflow-hidden">
                  <div
                    className="bg-indigo-600 h-full transition-all duration-1000"
                    style={{ width: `${((15 - testCountdown) / 15) * 100}%` }}
                  />
                </div>
              </div>
            )}

            {/* Web Notification status */}
            <div className="mt-3 pt-3 border-t border-indigo-100/80 flex items-center justify-between text-xs">
              <span className="text-slate-600 font-medium">Browser Heads-Up Permission:</span>
              {browserPermGranted ? (
                <span className="text-emerald-600 font-bold flex items-center gap-1">
                  <CheckCircle2 className="w-3.5 h-3.5" /> Granted
                </span>
              ) : (
                <button
                  onClick={handleRequestPermission}
                  className="text-indigo-600 underline font-bold hover:text-indigo-700"
                >
                  Enable Permissions
                </button>
              )}
            </div>
          </div>

          {/* Anchor Times (Wake / Sleep) */}
          <div className="space-y-3">
            <div>
              <h3 className="text-xs font-bold uppercase tracking-wider text-slate-400 flex items-center gap-1.5">
                <Clock className="w-3.5 h-3.5 text-indigo-600" />
                Circadian Anchors
              </h3>
              <p className="text-xs text-slate-500">
                Anchor routines calculate their times automatically relative to these reference times.
              </p>
            </div>

            <div className="grid grid-cols-2 gap-3">
              <div className="p-3.5 rounded-2xl bg-slate-50 border border-slate-200">
                <label className="block text-xs font-bold text-slate-700 mb-1.5">
                  🌅 Wake Up Time
                </label>
                <input
                  type="time"
                  value={localSettings.wakeTime}
                  onChange={(e) => handleChange('wakeTime', e.target.value)}
                  className="w-full px-3 py-1.5 rounded-xl bg-white border border-slate-200 text-slate-900 font-mono text-sm focus:outline-none focus:ring-2 focus:ring-indigo-500"
                />
              </div>

              <div className="p-3.5 rounded-2xl bg-slate-50 border border-slate-200">
                <label className="block text-xs font-bold text-slate-700 mb-1.5">
                  🌙 Bedtime / Sleep
                </label>
                <input
                  type="time"
                  value={localSettings.sleepTime}
                  onChange={(e) => handleChange('sleepTime', e.target.value)}
                  className="w-full px-3 py-1.5 rounded-xl bg-white border border-slate-200 text-slate-900 font-mono text-sm focus:outline-none focus:ring-2 focus:ring-indigo-500"
                />
              </div>
            </div>
          </div>

          {/* Quiet Hours */}
          <div className="p-4 rounded-2xl bg-slate-50 border border-slate-200 space-y-3">
            <div className="flex items-center justify-between">
              <div className="flex items-center gap-2">
                <Moon className="w-4 h-4 text-indigo-600" />
                <div>
                  <h4 className="text-xs font-bold text-slate-900">Quiet Hours (DND)</h4>
                  <p className="text-xs text-slate-500">Silences gentle & normal reminders</p>
                </div>
              </div>
              <input
                type="checkbox"
                checked={localSettings.quietHoursEnabled}
                onChange={(e) => handleChange('quietHoursEnabled', e.target.checked)}
                className="rounded-lg bg-white border-slate-300 text-indigo-600 focus:ring-indigo-500 w-4 h-4"
              />
            </div>

            {localSettings.quietHoursEnabled && (
              <div className="grid grid-cols-2 gap-3 pt-3 border-t border-slate-200">
                <div>
                  <label className="block text-xs text-slate-600 mb-1 font-medium">Quiet Starts</label>
                  <input
                    type="time"
                    value={localSettings.quietHoursStart}
                    onChange={(e) => handleChange('quietHoursStart', e.target.value)}
                    className="w-full px-2.5 py-1.5 rounded-xl bg-white border border-slate-200 text-slate-900 text-xs font-mono"
                  />
                </div>
                <div>
                  <label className="block text-xs text-slate-600 mb-1 font-medium">Quiet Ends</label>
                  <input
                    type="time"
                    value={localSettings.quietHoursEnd}
                    onChange={(e) => handleChange('quietHoursEnd', e.target.value)}
                    className="w-full px-2.5 py-1.5 rounded-xl bg-white border border-slate-200 text-slate-900 text-xs font-mono"
                  />
                </div>
              </div>
            )}
          </div>

          {/* Audio Chime Selection */}
          <div className="space-y-3">
            <h3 className="text-xs font-bold uppercase tracking-wider text-slate-400 flex items-center gap-1.5">
              <Volume2 className="w-3.5 h-3.5 text-indigo-600" />
              Chime Synthesizer & Tone
            </h3>

            <div className="grid grid-cols-2 gap-2">
              {[
                { id: 'crystal', label: '💎 Crystal Bell' },
                { id: 'zen', label: '🧘 Zen Bowl' },
                { id: 'energetic', label: '⚡ Energetic Double' },
                { id: 'classic', label: '📻 Classic Beep' },
              ].map((tone) => (
                <div
                  key={tone.id}
                  className={`p-2.5 rounded-2xl border flex items-center justify-between ${
                    localSettings.soundType === tone.id
                      ? 'bg-indigo-50 border-indigo-300 text-indigo-900 font-bold shadow-xs'
                      : 'bg-slate-50 border-slate-200 text-slate-700'
                  }`}
                >
                  <button
                    type="button"
                    onClick={() => handleChange('soundType', tone.id as AppSettings['soundType'])}
                    className="text-xs font-semibold text-left flex-1"
                  >
                    {tone.label}
                  </button>
                  <button
                    type="button"
                    onClick={() => sound.playChime(tone.id as AppSettings['soundType'])}
                    className="p-1 rounded-lg text-slate-400 hover:text-indigo-600"
                    title="Preview Sound"
                  >
                    <Play className="w-3 h-3" />
                  </button>
                </div>
              ))}
            </div>

            <div className="flex items-center justify-between pt-1">
              <label className="flex items-center gap-2 text-xs text-slate-700 font-medium cursor-pointer">
                <input
                  type="checkbox"
                  checked={localSettings.soundEnabled}
                  onChange={(e) => handleChange('soundEnabled', e.target.checked)}
                  className="rounded bg-white border-slate-300 text-indigo-600"
                />
                Master Sound Alerts
              </label>

              <label className="flex items-center gap-2 text-xs text-slate-700 font-medium cursor-pointer">
                <input
                  type="checkbox"
                  checked={localSettings.vibrationEnabled}
                  onChange={(e) => handleChange('vibrationEnabled', e.target.checked)}
                  className="rounded bg-white border-slate-300 text-indigo-600"
                />
                Haptic Feedback
              </label>
            </div>
          </div>

          {/* Physical Phone Checklist Guide Banner */}
          <div className="p-4 rounded-2xl bg-indigo-50/50 border border-indigo-100 flex items-center justify-between gap-3">
            <div className="flex items-center gap-3">
              <Smartphone className="w-5 h-5 text-indigo-600 shrink-0" />
              <div>
                <h4 className="text-xs font-bold text-slate-900">Android & Phone Reliability Guide</h4>
                <p className="text-xs text-slate-500">Battery optimization & exact alarm settings</p>
              </div>
            </div>
            <button
              id="open-checklist-modal-btn"
              onClick={() => {
                onClose();
                onOpenPhoneGuide();
              }}
              className="px-3 py-1.5 rounded-xl bg-white hover:bg-slate-50 border border-slate-200 text-slate-800 text-xs font-bold shadow-xs shrink-0"
            >
              View Guide
            </button>
          </div>

          {/* Backup / Export / Import */}
          <div className="space-y-2 pt-3 border-t border-slate-100">
            <h3 className="text-xs font-bold uppercase tracking-wider text-slate-400">
              Data Management
            </h3>
            <div className="grid grid-cols-2 gap-2">
              <button
                onClick={handleExportBackup}
                className="p-2.5 rounded-2xl bg-slate-50 border border-slate-200 hover:bg-slate-100 text-xs font-semibold text-slate-700 flex items-center justify-center gap-1.5"
              >
                <Download className="w-3.5 h-3.5 text-indigo-600" />
                Export JSON Backup
              </button>

              <label className="p-2.5 rounded-2xl bg-slate-50 border border-slate-200 hover:bg-slate-100 text-xs font-semibold text-slate-700 flex items-center justify-center gap-1.5 cursor-pointer">
                <Upload className="w-3.5 h-3.5 text-indigo-600" />
                Import JSON Backup
                <input type="file" accept=".json" onChange={handleImportBackup} className="hidden" />
              </label>
            </div>

            <button
              onClick={() => {
                if (confirm('Reset all routines back to initial starter templates?')) {
                  onResetDefaults();
                  onClose();
                }
              }}
              className="w-full p-2.5 rounded-2xl bg-rose-50 border border-rose-200 hover:bg-rose-100 text-rose-700 text-xs font-bold flex items-center justify-center gap-1.5"
            >
              <RotateCcw className="w-3.5 h-3.5" />
              Reset Routines to Default Starter Pack
            </button>
          </div>
        </div>
      </div>
    </div>
  );
};
