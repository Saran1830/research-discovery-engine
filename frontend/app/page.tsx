'use client';

import { useState } from 'react';
import dynamic from 'next/dynamic';
import SearchBar from '@/components/SearchBar';
import PaperCard from '@/components/PaperCard';
import ReadingGuide from '@/components/ReadingGuide';
import SkeletonLoader from '@/components/SkeletonLoader';
import { searchPapers } from '@/app/actions/search';
import type { SearchResult, RankedPaper } from '@/types/search';
import type { GraphNode } from '@/types/graph';

const KnowledgeGraph = dynamic(() => import('@/components/KnowledgeGraph'), { ssr: false });

export default function HomePage() {
  const [loading, setLoading]         = useState(false);
  const [error, setError]             = useState<string | null>(null);
  const [result, setResult]           = useState<SearchResult | null>(null);
  const [highlightId, setHighlightId] = useState<string | null>(null);

  async function handleSearch(query: string) {
    setLoading(true);
    setError(null);
    setResult(null);
    setHighlightId(null);
    try {
      const data = await searchPapers(query);
      setResult(data);
    } catch (e: any) {
      setError(e.message ?? 'Search failed');
    } finally {
      setLoading(false);
    }
  }

  function handlePaperClick(paper: RankedPaper) {
    setHighlightId(paper.id === highlightId ? null : paper.id);
  }

  function handleNodeClick(node: GraphNode) {
    setHighlightId(node.id === highlightId ? null : node.id);
  }

  return (
    <main className="min-h-screen px-4 py-10">
      <div className="max-w-6xl mx-auto space-y-10">
        {/* Header */}
        <div className="text-center space-y-3">
          <h1 className="text-4xl font-bold text-white tracking-tight">
            Research Discovery Engine
          </h1>
          <p className="text-slate-400 max-w-xl mx-auto">
            Semantic search over arXiv &middot; cross-encoder reranking &middot; LLM reading paths &middot; 3D knowledge graph
          </p>
        </div>

        {/* Search */}
        <SearchBar onSearch={handleSearch} loading={loading} />

        {/* Error */}
        {error && (
          <div className="max-w-2xl mx-auto rounded-xl border border-red-700 bg-red-900/20 p-4 text-sm text-red-300">
            {error}
          </div>
        )}

        {/* Loading skeleton */}
        {loading && (
          <div className="max-w-2xl mx-auto">
            <SkeletonLoader />
          </div>
        )}

        {/* Results */}
        {result && (
          <div className="grid grid-cols-1 lg:grid-cols-3 gap-6">
            {/* Left column: papers + reading guide */}
            <div className="lg:col-span-1 space-y-4">
              <h2 className="text-sm font-semibold text-slate-400 uppercase tracking-wider">
                Top Papers
              </h2>
              <div className="space-y-3">
                {result.papers.map(paper => (
                  <PaperCard
                    key={paper.id}
                    paper={paper}
                    highlighted={paper.id === highlightId}
                    onClick={() => handlePaperClick(paper)}
                  />
                ))}
              </div>
              {result.readingPath && <ReadingGuide path={result.readingPath} />}
            </div>

            {/* Right column: 3D graph */}
            <div className="lg:col-span-2 space-y-4">
              <h2 className="text-sm font-semibold text-slate-400 uppercase tracking-wider">
                Knowledge Graph
              </h2>
              {result.graph && (
                <KnowledgeGraph
                  data={result.graph}
                  highlightId={highlightId}
                  onNodeClick={handleNodeClick}
                />
              )}
              <p className="text-xs text-slate-500 text-center">
                Orbit &middot; Scroll to zoom &middot; Click node for details &middot; Drag to pin
              </p>
            </div>
          </div>
        )}

        {/* Empty state */}
        {!loading && !result && !error && (
          <div className="text-center text-slate-600 text-sm py-10">
            Search for a research topic to explore the knowledge graph
          </div>
        )}
      </div>
    </main>
  );
}
