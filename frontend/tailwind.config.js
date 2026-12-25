/** @type {import('tailwindcss').Config} */
import tokens from './src/design/tokens.json';
const tokenColor = (name) => tokens.color[name].$value;
const neutralAccent = {
  50: tokenColor('fog-white'),
  100: tokenColor('mist-gray'),
  200: tokenColor('active-green'),
  300: '#e9c2aa',
  400: '#8d7568',
  500: '#626671',
  600: '#36383d',
  700: '#292b30',
  800: '#212327',
  900: tokenColor('ink-black'),
  950: '#101114',
};
export default {
  content: ['./index.html', './src/**/*.{js,ts,jsx,tsx}'],
  darkMode: 'class',
  theme: {
    extend: {
      colors: {
        primary: tokenColor('slate-gray'),
        secondary: tokenColor('ink-black'),
        success: tokenColor('slate-gray'),
        warning: '#875d1a',
        danger: '#a72c32',
        dark: tokenColor('ink-black'),
        card: tokenColor('paper-white'),
        light: tokenColor('fog-white'),
        ink: tokenColor('ink-black'),
        paper: tokenColor('paper-white'),
        mist: tokenColor('mist-gray'),
        fog: tokenColor('fog-white'),
        peach: tokenColor('active-green'),
        active: tokenColor('active-green'),
        action: tokenColor('action-green'),
        sienna: tokenColor('sienna-brown'),
        blue: neutralAccent,
        indigo: neutralAccent,
        purple: neutralAccent,
        violet: neutralAccent,
      },
      fontFamily: {
        sans: ['Sohne', 'Inter', 'system-ui', 'sans-serif'],
        serif: ['Signifier', 'Georgia', 'ui-serif', 'serif'],
      },
      borderRadius: { card: '24px', input: '16px', button: '9999px' },
      animation: { marquee: 'marquee 25s linear infinite' },
      keyframes: {
        marquee: {
          '0%': { transform: 'translateX(0%)' },
          '100%': { transform: 'translateX(-100%)' },
        },
      },
    },
  },
  plugins: [],
};
