import React, { useState } from 'react';
import { 
  X, 
  Smartphone, 
  Battery, 
  BellRing, 
  Clock, 
  Moon, 
  RotateCw, 
  CheckCircle2, 
  AlertTriangle,
  Info,
  ShieldCheck
} from 'lucide-react';

interface AndroidChecklistModalProps {
  onClose: () => void;
}

export const AndroidChecklistModal: React.FC<AndroidChecklistModalProps> = ({ onClose }) => {
  const [checkedItems, setCheckedItems] = useState<{ [key: string]: boolean }>({
    notifs: true,
    exactAlarm: false,
    battery: false,
    samsung: false,
    dnd: false,
    reboot: false,
  });

  const toggleCheck = (id: string) => {
    setCheckedItems((prev) => ({ ...prev, [id]: !prev[id] }));
  };

  const completedCount = Object.values(checkedItems).filter(Boolean).length;
  const totalCount = Object.keys(checkedItems).length;

  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center p-3 sm:p-4 bg-slate-900/60 backdrop-blur-md overflow-y-auto">
      <div className="bg-white border border-slate-200 rounded-3xl w-full max-w-lg shadow-2xl text-slate-900 my-8 overflow-hidden">
        {/* Header */}
        <div className="px-6 py-5 border-b border-slate-100 flex items-center justify-between">
          <div className="flex items-center gap-3">
            <div className="w-10 h-10 rounded-2xl bg-indigo-50 text-indigo-600 border border-indigo-100 flex items-center justify-center font-bold text-sm">
              <Smartphone className="w-5 h-5" />
            </div>
            <div>
              <span className="text-[10px] font-bold uppercase tracking-widest text-indigo-600 block">System Verification</span>
              <h2 className="text-base sm:text-lg font-bold text-slate-900">Physical Phone Checklist</h2>
              <p className="text-xs text-slate-500">Ensure background reminders fire reliably 24/7</p>
            </div>
          </div>
          <button
            id="close-checklist-btn"
            onClick={onClose}
            className="p-2 rounded-xl text-slate-400 hover:text-slate-700 hover:bg-slate-100 transition-colors"
          >
            <X className="w-5 h-5" />
          </button>
        </div>

        {/* Progress pill */}
        <div className="px-6 py-3 bg-slate-50 border-b border-slate-100 flex items-center justify-between text-xs">
          <span className="text-slate-600 font-semibold">Reliability Verification:</span>
          <span className="font-bold text-indigo-600">
            {completedCount} of {totalCount} steps checked
          </span>
        </div>

        {/* Content */}
        <div className="p-6 space-y-4 max-h-[70vh] overflow-y-auto">
          <div className="p-3.5 rounded-2xl bg-amber-50 border border-amber-200 flex items-start gap-3 text-xs text-amber-900">
            <AlertTriangle className="w-4 h-4 text-amber-600 shrink-0 mt-0.5" />
            <p className="leading-relaxed">
              On modern Android (API 34–36) and OEM skins (Samsung OneUI, Xiaomi MIUI, OnePlus OxygenOS), aggressive background task killers terminate reminder alarms unless these specific permissions are granted.
            </p>
          </div>

          {/* Checklist Steps */}
          <div className="space-y-3">
            {/* Step 1: Notifications */}
            <div 
              onClick={() => toggleCheck('notifs')}
              className={`p-3.5 rounded-2xl border cursor-pointer transition-all ${
                checkedItems.notifs ? 'bg-indigo-50/60 border-indigo-200' : 'bg-slate-50 border-slate-200 hover:border-slate-300'
              }`}
            >
              <div className="flex items-start gap-3">
                <div className={`mt-0.5 w-5 h-5 rounded-lg flex items-center justify-center border transition-colors ${
                  checkedItems.notifs ? 'bg-indigo-600 border-indigo-600 text-white' : 'border-slate-300 bg-white'
                }`}>
                  {checkedItems.notifs && <CheckCircle2 className="w-3.5 h-3.5" />}
                </div>
                <div className="flex-1 text-xs">
                  <div className="font-bold text-slate-900 flex items-center gap-1.5 mb-1">
                    <BellRing className="w-3.5 h-3.5 text-indigo-600" />
                    1. Notifications & Urgent Heads-Up
                  </div>
                  <p className="text-slate-600">
                    <code className="text-indigo-600 bg-indigo-50 px-1 py-0.5 rounded font-mono">Settings → Apps → Rhythm → Notifications</code> → Allow, and configure the reminder channel to <span className="text-slate-900 font-bold">Urgent / Pop on screen</span> with High Priority sound.
                  </p>
                </div>
              </div>
            </div>

            {/* Step 2: Exact Alarms */}
            <div 
              onClick={() => toggleCheck('exactAlarm')}
              className={`p-3.5 rounded-2xl border cursor-pointer transition-all ${
                checkedItems.exactAlarm ? 'bg-indigo-50/60 border-indigo-200' : 'bg-slate-50 border-slate-200 hover:border-slate-300'
              }`}
            >
              <div className="flex items-start gap-3">
                <div className={`mt-0.5 w-5 h-5 rounded-lg flex items-center justify-center border transition-colors ${
                  checkedItems.exactAlarm ? 'bg-indigo-600 border-indigo-600 text-white' : 'border-slate-300 bg-white'
                }`}>
                  {checkedItems.exactAlarm && <CheckCircle2 className="w-3.5 h-3.5" />}
                </div>
                <div className="flex-1 text-xs">
                  <div className="font-bold text-slate-900 flex items-center gap-1.5 mb-1">
                    <Clock className="w-3.5 h-3.5 text-indigo-600" />
                    2. Alarms & Reminders (SCHEDULE_EXACT_ALARM)
                  </div>
                  <p className="text-slate-600">
                    <code className="text-indigo-600 bg-indigo-50 px-1 py-0.5 rounded font-mono">Settings → Apps → Rhythm → Special app access → Alarms & reminders</code> → Allow. Enables <code className="text-indigo-600">setExactAndAllowWhileIdle</code> to trigger alarms even in Doze mode.
                  </p>
                </div>
              </div>
            </div>

            {/* Step 3: Battery Optimization */}
            <div 
              onClick={() => toggleCheck('battery')}
              className={`p-3.5 rounded-2xl border cursor-pointer transition-all ${
                checkedItems.battery ? 'bg-indigo-50/60 border-indigo-200' : 'bg-slate-50 border-slate-200 hover:border-slate-300'
              }`}
            >
              <div className="flex items-start gap-3">
                <div className={`mt-0.5 w-5 h-5 rounded-lg flex items-center justify-center border transition-colors ${
                  checkedItems.battery ? 'bg-indigo-600 border-indigo-600 text-white' : 'border-slate-300 bg-white'
                }`}>
                  {checkedItems.battery && <CheckCircle2 className="w-3.5 h-3.5" />}
                </div>
                <div className="flex-1 text-xs">
                  <div className="font-bold text-slate-900 flex items-center gap-1.5 mb-1">
                    <Battery className="w-3.5 h-3.5 text-indigo-600" />
                    3. Battery Usage: Set to "Unrestricted"
                  </div>
                  <p className="text-slate-600">
                    <code className="text-indigo-600 bg-indigo-50 px-1 py-0.5 rounded font-mono">Settings → Apps → Rhythm → Battery → Unrestricted</code>. This is the single most common reason reminder apps stop notifying after a few days.
                  </p>
                </div>
              </div>
            </div>

            {/* Step 4: OEM Specifics (Samsung / Xiaomi / OnePlus) */}
            <div 
              onClick={() => toggleCheck('samsung')}
              className={`p-3.5 rounded-2xl border cursor-pointer transition-all ${
                checkedItems.samsung ? 'bg-indigo-50/60 border-indigo-200' : 'bg-slate-50 border-slate-200 hover:border-slate-300'
              }`}
            >
              <div className="flex items-start gap-3">
                <div className={`mt-0.5 w-5 h-5 rounded-lg flex items-center justify-center border transition-colors ${
                  checkedItems.samsung ? 'bg-indigo-600 border-indigo-600 text-white' : 'border-slate-300 bg-white'
                }`}>
                  {checkedItems.samsung && <CheckCircle2 className="w-3.5 h-3.5" />}
                </div>
                <div className="flex-1 text-xs">
                  <div className="font-bold text-slate-900 flex items-center gap-1.5 mb-1">
                    <ShieldCheck className="w-3.5 h-3.5 text-indigo-600" />
                    4. OEM Battery Killers (Samsung / OnePlus / Xiaomi)
                  </div>
                  <p className="text-slate-600">
                    • <strong>Samsung</strong>: Device care → Battery → Background usage limits → Remove Rhythm from "Sleeping apps" and "Deep sleeping apps".<br />
                    • <strong>OnePlus / Oppo / Realme / Xiaomi</strong>: Disable aggressive battery optimization and lock Rhythm in recent apps.
                  </p>
                </div>
              </div>
            </div>

            {/* Step 5: Do Not Disturb */}
            <div 
              onClick={() => toggleCheck('dnd')}
              className={`p-3.5 rounded-2xl border cursor-pointer transition-all ${
                checkedItems.dnd ? 'bg-indigo-50/60 border-indigo-200' : 'bg-slate-50 border-slate-200 hover:border-slate-300'
              }`}
            >
              <div className="flex items-start gap-3">
                <div className={`mt-0.5 w-5 h-5 rounded-lg flex items-center justify-center border transition-colors ${
                  checkedItems.dnd ? 'bg-indigo-600 border-indigo-600 text-white' : 'border-slate-300 bg-white'
                }`}>
                  {checkedItems.dnd && <CheckCircle2 className="w-3.5 h-3.5" />}
                </div>
                <div className="flex-1 text-xs">
                  <div className="font-bold text-slate-900 flex items-center gap-1.5 mb-1">
                    <Moon className="w-3.5 h-3.5 text-indigo-600" />
                    5. Do Not Disturb & Exceptions
                  </div>
                  <p className="text-slate-600">
                    If using Android DND mode overnight, add Rhythm as an allowed exception under <code className="text-indigo-600 bg-indigo-50 px-1 py-0.5 rounded font-mono">Settings → Sound & vibration → Do Not Disturb → Apps</code>, or rely on Rhythm's in-app Quiet Hours.
                  </p>
                </div>
              </div>
            </div>

            {/* Step 6: Reboot Test */}
            <div 
              onClick={() => toggleCheck('reboot')}
              className={`p-3.5 rounded-2xl border cursor-pointer transition-all ${
                checkedItems.reboot ? 'bg-indigo-50/60 border-indigo-200' : 'bg-slate-50 border-slate-200 hover:border-slate-300'
              }`}
            >
              <div className="flex items-start gap-3">
                <div className={`mt-0.5 w-5 h-5 rounded-lg flex items-center justify-center border transition-colors ${
                  checkedItems.reboot ? 'bg-indigo-600 border-indigo-600 text-white' : 'border-slate-300 bg-white'
                }`}>
                  {checkedItems.reboot && <CheckCircle2 className="w-3.5 h-3.5" />}
                </div>
                <div className="flex-1 text-xs">
                  <div className="font-bold text-slate-900 flex items-center gap-1.5 mb-1">
                    <RotateCw className="w-3.5 h-3.5 text-indigo-600" />
                    6. Physical Reboot Test
                  </div>
                  <p className="text-slate-600">
                    Restart phone, set a test reminder for 3 minutes later, and confirm it triggers. This confirms the system <code className="text-indigo-600 bg-indigo-50 px-1 py-0.5 rounded font-mono">BOOT_COMPLETED</code> receiver correctly restored scheduled alarms after reboot.
                  </p>
                </div>
              </div>
            </div>
          </div>
        </div>

        {/* Footer */}
        <div className="px-6 py-4 bg-slate-50 border-t border-slate-100 flex items-center justify-between">
          <span className="text-[11px] text-slate-400 font-medium">
            Targeting Android API 36 / Kotlin Compose
          </span>
          <button
            onClick={onClose}
            className="px-5 py-2 rounded-2xl bg-indigo-600 hover:bg-indigo-700 text-white font-bold text-xs shadow-xs transition-colors"
          >
            Done
          </button>
        </div>
      </div>
    </div>
  );
};
