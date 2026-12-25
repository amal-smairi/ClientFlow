import { Sun, Moon } from 'lucide-react';
import { useTheme } from '../context/ThemeContext';
export default function ThemeToggle() {
  const { theme, toggleTheme } = useTheme();
  const next = theme === 'dark' ? 'light' : 'dark';
  return (
    <button
      type="button"
      onClick={() => toggleTheme(next)}
      className="crm-icon-button"
      aria-label={'Use ' + next + ' theme'}
      title={'Use ' + next + ' theme'}
    >
      {theme === 'dark' ? <Sun size={18} /> : <Moon size={18} />}
    </button>
  );
}
