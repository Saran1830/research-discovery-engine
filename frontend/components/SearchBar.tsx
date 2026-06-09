'use client';

import { useState, FormEvent } from 'react';
import { Search } from 'lucide-react';

interface Props {
  onSearch: (query: string) => void;
  loading: boolean;
}

export default function SearchBar({ onSearch, loading }: Props) {
  const [value, setValue] = useState('');

  function handleSubmit(e: FormEvent) {
    e.preventDefault();
    if (value.trim()) onSearch(value.trim());
  }

  return (
    <form onSubmit={handleSubmit} className="flex gap-3 w-full max-w-2xl mx-auto">
      <div className="relative flex-1">
        <Search className="absolute left-3 top-1/2 -translate-y-1/2 text-slate-400 w-5 h-5" />
        <input
          type="text"
          value={value}
          onChange={e => setValue(e.target.value)}
          placeholder="e.g. attention mechanism transformer, diffusion models..."
          disabled={loading}
          className="w-full pl-10 pr-4 py-3 rounded-xl bg-slate-800 border border-slate-700
                     text-white placeholder-slate-400 focus:outline-none focus:border-blue-500
                     disabled:opacity-50 transition"
        />
      </div>
      <button
        type="submit"
        disabled={loading || !value.trim()}
        className="px-6 py-3 rounded-xl bg-blue-600 hover:bg-blue-500 disabled:opacity-50
                   text-white font-semibold transition"
      >
        {loading ? 'Searching…' : 'Search'}
      </button>
    </form>
  );
}
