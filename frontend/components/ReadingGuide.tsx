import { BookOpen, ArrowRight, Zap } from 'lucide-react';
import { ReadingPath } from '@/types/search';

interface Props {
  path: ReadingPath;
}

export default function ReadingGuide({ path }: Props) {
  if (!path) return null;

  return (
    <div className="rounded-xl border border-slate-700 bg-slate-800/50 p-5 space-y-4">
      <div className="flex items-center gap-2 text-blue-400 font-semibold">
        <BookOpen className="w-4 h-4" />
        <span>Reading Path</span>
      </div>

      {path.start_here && (
        <div className="space-y-1">
          <p className="text-xs text-slate-500 uppercase tracking-wider">Start here</p>
          <p className="text-sm font-medium text-white">{path.start_here.title}</p>
          {path.why && <p className="text-xs text-slate-400 leading-relaxed">{path.why}</p>}
        </div>
      )}

      {path.then_read && path.then_read.length > 0 && (
        <div className="space-y-2">
          <p className="text-xs text-slate-500 uppercase tracking-wider flex items-center gap-1">
            <ArrowRight className="w-3 h-3" /> Then read
          </p>
          <ul className="space-y-2">
            {path.then_read.map((entry, i) => (
              <li key={i} className="text-sm">
                <span className="text-white">{entry.title}</span>
                {entry.reason && (
                  <span className="text-slate-400"> &mdash; {entry.reason}</span>
                )}
              </li>
            ))}
          </ul>
        </div>
      )}

      {path.advanced && path.advanced.length > 0 && (
        <div className="space-y-2">
          <p className="text-xs text-slate-500 uppercase tracking-wider flex items-center gap-1">
            <Zap className="w-3 h-3" /> Advanced
          </p>
          <ul className="space-y-1">
            {path.advanced.map((entry, i) => (
              <li key={i} className="text-sm text-white">{entry.title}</li>
            ))}
          </ul>
        </div>
      )}
    </div>
  );
}
