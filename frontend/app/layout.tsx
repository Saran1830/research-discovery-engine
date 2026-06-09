import type { Metadata } from 'next';
import './globals.css';

export const metadata: Metadata = {
  title: 'Research Discovery Engine',
  description: 'Semantic research discovery over arXiv with 3D knowledge graph',
};

export default function RootLayout({ children }: { children: React.ReactNode }) {
  return (
    <html lang="en">
      <body className="antialiased">{children}</body>
    </html>
  );
}
