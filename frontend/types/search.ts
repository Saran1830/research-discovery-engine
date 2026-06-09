export interface RankedPaper {
  id: string;
  title: string;
  authors: string[];
  abstractText: string;
  year: number;
  url: string;
  score: number;
  rank: number;
}

export interface ReadingPathEntry {
  paper_id: string;
  title: string;
  reason?: string;
}

export interface ReadingPath {
  start_here: ReadingPathEntry;
  why: string;
  then_read: ReadingPathEntry[];
  advanced: ReadingPathEntry[];
}

export interface GraphData {
  nodes: import('./graph').GraphNode[];
  links: import('./graph').GraphLink[];
}

export interface SearchResult {
  papers: RankedPaper[];
  readingPath: ReadingPath;
  graph: GraphData;
  runId: string;
}
