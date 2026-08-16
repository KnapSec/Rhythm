import React from 'react';
import { PRESET_TEMPLATES } from '../data/defaultTemplates';
import { RoutineItem } from '../types';
import { X, Sparkles, Check, ArrowRight } from 'lucide-react';

interface TemplatesModalProps {
  onApplyTemplate: (routines: Omit<RoutineItem, 'id' | 'createdAt'>[]) => void;
  onClose: () => void;
}

export const TemplatesModal: React.FC<TemplatesModalProps> = ({ onApplyTemplate, onClose }) => {
  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center p-3 sm:p-4 bg-slate-900/60 backdrop-blur-md overflow-y-auto">
      <div className="bg-white border border-slate-200 rounded-3xl w-full max-w-lg shadow-2xl text-slate-900 my-8 overflow-hidden">
        {/* Header */}
        <div className="px-6 py-5 border-b border-slate-100 flex items-center justify-between">
          <div className="flex items-center gap-3">
            <div className="w-10 h-10 rounded-2xl bg-indigo-50 text-indigo-600 border border-indigo-100 flex items-center justify-center font-bold text-sm">
              <Sparkles className="w-5 h-5" />
            </div>
            <div>
              <span className="text-[10px] font-bold uppercase tracking-widest text-indigo-600 block">Preset Blueprints</span>
              <h2 className="text-base sm:text-lg font-bold text-slate-900">Starter Routine Templates</h2>
              <p className="text-xs text-slate-500">Load expert-crafted daily rhythm blueprints</p>
            </div>
          </div>
          <button
            onClick={onClose}
            className="p-2 rounded-xl text-slate-400 hover:text-slate-700 hover:bg-slate-100 transition-colors"
          >
            <X className="w-5 h-5" />
          </button>
        </div>

        {/* Templates list */}
        <div className="p-6 space-y-3.5 max-h-[70vh] overflow-y-auto">
          {PRESET_TEMPLATES.map((tmpl) => (
            <div
              key={tmpl.id}
              className="p-4 rounded-2xl bg-slate-50 border border-slate-200 hover:border-indigo-300 hover:bg-indigo-50/30 transition-all space-y-3"
            >
              <div className="flex items-center justify-between">
                <div className="flex items-center gap-2">
                  <h3 className="text-sm font-bold text-slate-900">{tmpl.name}</h3>
                  <span className="px-2.5 py-0.5 rounded-full text-[10px] font-bold bg-indigo-100 text-indigo-700 border border-indigo-200">
                    {tmpl.badge}
                  </span>
                </div>
                <span className="text-xs text-slate-500 font-medium">{tmpl.routines.length} routines</span>
              </div>

              <p className="text-xs text-slate-600 leading-relaxed font-normal">
                {tmpl.description}
              </p>

              <div className="pt-3 flex items-center justify-between border-t border-slate-200/80">
                <div className="flex flex-wrap gap-1.5">
                  {tmpl.routines.slice(0, 3).map((r, i) => (
                    <span key={i} className="text-[10px] font-medium px-2 py-0.5 rounded-lg bg-white text-slate-700 border border-slate-200 shadow-xs">
                      {r.title}
                    </span>
                  ))}
                  {tmpl.routines.length > 3 && (
                    <span className="text-[10px] font-medium text-slate-400 px-1 py-0.5">
                      +{tmpl.routines.length - 3} more
                    </span>
                  )}
                </div>

                <button
                  id={`apply-tmpl-${tmpl.id}`}
                  onClick={() => {
                    onApplyTemplate(tmpl.routines);
                    onClose();
                  }}
                  className="px-3.5 py-1.5 rounded-xl bg-indigo-600 hover:bg-indigo-700 text-white text-xs font-bold flex items-center gap-1 shadow-xs transition-colors shrink-0"
                >
                  Apply
                  <ArrowRight className="w-3.5 h-3.5" />
                </button>
              </div>
            </div>
          ))}
        </div>
      </div>
    </div>
  );
};
