'use server';

import { SearchResult } from '@/types/search';

export async function searchPapers(query: string): Promise<SearchResult> {
  const apiUrl = process.env.API_URL || 'http://localhost:8080';
  const res = await fetch(`${apiUrl}/api/search`, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ query }),
    cache: 'no-store',
  });
  if (!res.ok) {
    const text = await res.text();
    throw new Error(`API error ${res.status}: ${text}`);
  }
  return res.json();
}
