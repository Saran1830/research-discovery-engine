'use client';

import { RotateCcw, Eye, EyeOff } from 'lucide-react';

interface Props {
  showEdges: boolean;
  onToggleEdges: () => void;
  onResetCamera: () => void;
}

export default function GraphControls({ showEdges, onToggleEdges, onResetCamera }: Props) {
  return (
    <div className="absolute top-3 left-3 flex gap-2 z-10">
      <button
        onClick={onResetCamera}
        className="flex items-center gap-1.5 px-3 py-1.5 rounded-lg bg-slate-800/80
                   backdrop-blur border border-slate-700 text-xs text-slate-300
                   hover:text-white hover:border-slate-600 transition"
      >
        <RotateCcw className="w-3 h-3" />
        Reset
      </button>
      <button
        onClick={onToggleEdges}
        className="flex items-center gap-1.5 px-3 py-1.5 rounded-lg bg-slate-800/80
                   backdrop-blur border border-slate-700 text-xs text-slate-300
                   hover:text-white hover:border-slate-600 transition"
      >
        {showEdges ? <EyeOff className="w-3 h-3" /> : <Eye className="w-3 h-3" />}
        {showEdges ? 'Hide edges' : 'Show edges'}
      </button>
    </div>
  );
}
