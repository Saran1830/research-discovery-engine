/** @type {import('tailwindcss').Config} */
module.exports = {
  content: [
    './pages/**/*.{js,ts,jsx,tsx,mdx}',
    './components/**/*.{js,ts,jsx,tsx,mdx}',
    './app/**/*.{js,ts,jsx,tsx,mdx}',
  ],
  theme: {
    extend: {
      colors: {
        brand: {
          blue:   '#2E86AB',
          purple: '#A23B72',
          orange: '#F18F01',
          dark:   '#1A3A5C',
        },
      },
    },
  },
  plugins: [],
};
