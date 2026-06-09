export default function SkeletonLoader() {
  return (
    <div className="space-y-4 animate-pulse">
      {[1, 2, 3].map(i => (
        <div key={i} className="rounded-xl border border-slate-700 bg-slate-800/50 p-4 space-y-3">
          <div className="flex gap-2">
            <div className="h-5 w-16 rounded-full bg-slate-700" />
            <div className="h-5 w-10 rounded-full bg-slate-700" />
          </div>
          <div className="h-4 w-3/4 rounded bg-slate-700" />
          <div className="h-3 w-1/2 rounded bg-slate-700" />
          <div className="space-y-1.5">
            <div className="h-3 w-full rounded bg-slate-700" />
            <div className="h-3 w-5/6 rounded bg-slate-700" />
            <div className="h-3 w-4/6 rounded bg-slate-700" />
          </div>
        </div>
      ))}
    </div>
  );
}
