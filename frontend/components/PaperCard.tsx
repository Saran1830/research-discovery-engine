import { ExternalLink } from 'lucide-react';
import { RankedPaper } from '@/types/search';
import ScoreBadge from './ScoreBadge';

interface Props {
  paper: RankedPaper;
  highlighted?: boolean;
  onClick?: () => void;
}

export default function PaperCard({ paper, highlighted, onClick }: Props) {
  return (
    <div
      onClick={onClick}
      className={`rounded-xl border p-4 cursor-pointer transition-all
        ${highlighted
          ? 'border-blue-500 bg-blue-500/10'
          : 'border-slate-700 bg-slate-800/50 hover:border-slate-600 hover:bg-slate-800'}`}
    >
      <div className="flex items-start justify-between gap-3">
        <div className="flex-1 min-w-0">
          <div className="flex items-center gap-2 mb-1 flex-wrap">
            <ScoreBadge score={paper.score} rank={paper.rank} />
            <span className="text-xs text-slate-500">{paper.year}</span>
          </div>
          <h3 className="text-sm font-semibold text-white leading-snug line-clamp-2">
            {paper.title}
          </h3>
          {paper.authors && paper.authors.length > 0 && (
            <p className="text-xs text-slate-400 mt-1 truncate">
              {paper.authors.slice(0, 3).join(', ')}
              {paper.authors.length > 3 ? ` +${paper.authors.length - 3}` : ''}
            </p>
          )}
          {paper.abstractText && (
            <p className="text-xs text-slate-400 mt-2 line-clamp-3 leading-relaxed">
              {paper.abstractText}
            </p>
          )}
        </div>
        {paper.url && (
          <a
            href={paper.url}
            target="_blank"
            rel="noopener noreferrer"
            onClick={e => e.stopPropagation()}
            className="flex-shrink-0 text-slate-400 hover:text-blue-400 transition"
          >
            <ExternalLink className="w-4 h-4" />
          </a>
        )}
      </div>
    </div>
  );
}
