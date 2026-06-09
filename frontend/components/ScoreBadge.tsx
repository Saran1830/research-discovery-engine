interface Props {
  score: number;
  rank: number;
}

export default function ScoreBadge({ score, rank }: Props) {
  const pct = Math.round(score * 100);
  const color =
    pct >= 70 ? 'bg-emerald-500/20 text-emerald-400 border-emerald-500/30' :
    pct >= 40 ? 'bg-yellow-500/20 text-yellow-400 border-yellow-500/30' :
                'bg-slate-500/20 text-slate-400 border-slate-500/30';

  return (
    <span className={`inline-flex items-center gap-1.5 px-2 py-0.5 rounded-full border text-xs font-mono ${color}`}>
      #{rank} &middot; {pct}%
    </span>
  );
}
