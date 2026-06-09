export interface GraphNode {
  id: string;
  title: string;
  authors: string[];
  year: number;
  score: number;
  cluster: number;
  color: string;
  x?: number;
  y?: number;
  z?: number;
}

export interface GraphLink {
  source: string | GraphNode;
  target: string | GraphNode;
  weight: number;
}

export interface GraphData {
  nodes: GraphNode[];
  links: GraphLink[];
}
