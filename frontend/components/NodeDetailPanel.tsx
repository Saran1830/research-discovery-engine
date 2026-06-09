import { X, ExternalLink, User } from 'lucide-react';
import { GraphNode } from '@/types/graph';

interface Props {
  node: GraphNode | null;
  onClose: () => void;
}

export default function NodeDetailPanel({ node, onClose }: Props) {
  if (!node) return null;

  return (
    <div className="absolute bottom-4 right-4 w-72 rounded-xl border border-slate-700
                    bg-slate-900/95 backdrop-blur p-4 shadow-xl z-10">
      <div className="flex items-start justify-between gap-2 mb-3">
        <div
          className="w-3 h-3 rounded-full flex-shrink-0 mt-1"
          style={{ backgroundColor: node.color }}
        />
        <p className="text-sm font-semibold text-white flex-1 leading-snug">{node.title}</p>
        <button
          onClick={onClose}
          className="text-slate-400 hover:text-white transition flex-shrink-0"
        >
          <X className="w-4 h-4" />
        </button>
      </div>
      <div className="space-y-2 text-xs text-slate-400">
        <p>{node.year}</p>
        {node.authors && node.authors.length > 0 && (
          <div className="flex items-start gap-1">
            <User className="w-3 h-3 mt-0.5 flex-shrink-0" />
            <span>{node.authors.slice(0, 3).join(', ')}</span>
          </div>
        )}
        <div className="flex items-center gap-2">
          <span className="text-slate-500">Cluster</span>
          <span
            className="px-1.5 py-0.5 rounded text-xs font-mono"
            style={{ backgroundColor: node.color + '33', color: node.color }}
          >
            {node.cluster}
          </span>
          <span className="text-slate-500">Score</span>
          <span className="font-mono">{(node.score * 100).toFixed(0)}%</span>
        </div>
      </div>
      <a
        href={`https://arxiv.org/abs/${node.id}`}
        target="_blank"
        rel="noopener noreferrer"
        className="mt-3 flex items-center gap-1.5 text-xs text-blue-400 hover:text-blue-300 transition"
      >
        <ExternalLink className="w-3 h-3" />
        View on arXiv
      </a>
    </div>
  );
}
