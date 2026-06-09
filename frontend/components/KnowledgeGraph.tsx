'use client';

import { useRef, useEffect, useCallback, useState } from 'react';
import dynamic from 'next/dynamic';
import type { GraphData, GraphNode } from '@/types/graph';
import GraphControls from './GraphControls';
import NodeDetailPanel from './NodeDetailPanel';

const ForceGraph3D = dynamic(() => import('react-force-graph-3d'), { ssr: false });

interface Props {
  data: GraphData;
  highlightId?: string | null;
  onNodeClick?: (node: GraphNode) => void;
}

export default function KnowledgeGraph({ data, highlightId, onNodeClick }: Props) {
  const graphRef = useRef<any>(null);
  const [hovered, setHovered] = useState<string | null>(null);
  const [selectedNode, setSelectedNode] = useState<GraphNode | null>(null);
  const [showEdges, setShowEdges] = useState(true);

  const handleResetCamera = useCallback(() => {
    graphRef.current?.cameraPosition({ x: 0, y: 0, z: 400 }, { x: 0, y: 0, z: 0 }, 1000);
  }, []);

  const nodeThreeObject = useCallback(
    (node: any) => {
      // Dynamically import THREE only on client
      const THREE = require('three');
      const radius = 4 + (node.score ?? 0.5) * 6;
      const isHighlight = node.id === highlightId;
      const isHovered = node.id === hovered;
      const geo = new THREE.SphereGeometry(radius, 16, 16);
      const mat = new THREE.MeshLambertMaterial({
        color: node.color ?? '#2E86AB',
        transparent: true,
        opacity: isHighlight ? 1 : isHovered ? 0.9 : 0.75,
        emissive: isHighlight ? node.color : '#000000',
        emissiveIntensity: isHighlight ? 0.4 : 0,
      });
      return new THREE.Mesh(geo, mat);
    },
    [highlightId, hovered]
  );

  const linkColor = useCallback(
    (link: any) => {
      if (!showEdges) return 'rgba(0,0,0,0)';
      const alpha = Math.round((link.weight ?? 0.5) * 200 + 55)
        .toString(16)
        .padStart(2, '0');
      return `#2E86AB${alpha}`;
    },
    [showEdges]
  );

  const linkWidth = useCallback(
    (link: any) => (showEdges ? (link.weight ?? 0.5) * 2 : 0),
    [showEdges]
  );

  const handleNodeClick = useCallback(
    (node: any) => {
      setSelectedNode(node as GraphNode);
      onNodeClick?.(node as GraphNode);
    },
    [onNodeClick]
  );

  return (
    <div className="relative w-full h-[600px] rounded-xl overflow-hidden bg-slate-950">
      <GraphControls
        showEdges={showEdges}
        onToggleEdges={() => setShowEdges(s => !s)}
        onResetCamera={handleResetCamera}
      />
      <ForceGraph3D
        ref={graphRef}
        graphData={data}
        backgroundColor="#020817"
        nodeThreeObject={nodeThreeObject}
        nodeThreeObjectExtend={false}
        nodeLabel={(n: any) => `${n.title} (${n.year})`}
        linkColor={linkColor}
        linkWidth={linkWidth}
        linkOpacity={0.6}
        onNodeClick={handleNodeClick}
        onNodeHover={(node: any) => setHovered(node ? node.id : null)}
        enableNodeDrag
        enableNavigationControls
        showNavInfo={false}
      />
      <NodeDetailPanel node={selectedNode} onClose={() => setSelectedNode(null)} />
    </div>
  );
}
