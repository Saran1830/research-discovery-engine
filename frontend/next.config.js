/** @type {import('next').NextConfig} */
const nextConfig = {
  // Required: three.js and react-force-graph-3d use browser APIs
  // The KnowledgeGraph component is already wrapped in next/dynamic with ssr:false
};

module.exports = nextConfig;
