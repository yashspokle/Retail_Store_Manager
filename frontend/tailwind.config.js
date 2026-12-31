/** @type {import('tailwindcss').Config} */
export default {
  content: ['./index.html', './src/**/*.{js,ts,jsx,tsx}'],
  theme: {
    extend: {
      colors: {
        maroon: {
          DEFAULT: '#781F3B',
          dark: '#571429',
          light: '#9A2E50',
        },
        gold: {
          DEFAULT: '#D6A642',
          light: '#E8C574',
          dark: '#B58425',
        },
        ivory: {
          DEFAULT: '#F8EBD9',
          light: '#FDF8F1',
          dark: '#EFE0CA',
        },
        teal: {
          DEFAULT: '#147D78',
          light: '#1FA39C',
          dark: '#0E5D59',
        },
        coral: {
          DEFAULT: '#D76B55',
          light: '#E58A77',
          dark: '#B8523E',
        },
      },
      fontFamily: {
        serif: ['"Cormorant Garamond"', 'Georgia', 'serif'],
        sans: ['"Plus Jakarta Sans"', 'system-ui', 'sans-serif'],
      },
      boxShadow: {
        ethnic: '0 8px 30px -10px rgba(120, 31, 59, 0.16)',
      },
    },
  },
  plugins: [],
};
