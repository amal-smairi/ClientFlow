import tokens from './tokens.json';

export function applyDesignTokens(root = document.documentElement) {
  for (const [name, token] of Object.entries(tokens.color || {})) {
    if (/^#[0-9a-f]{6}$/i.test(token.$value))
      root.style.setProperty('--color-' + name, token.$value);
  }
  for (const [name, token] of Object.entries(tokens.spacing || {})) {
    if (/^\d+(\.\d+)?(px|rem|em)$/.test(String(token.$value)))
      root.style.setProperty('--spacing-' + name, token.$value);
  }
  for (const [name, token] of Object.entries(tokens.radius || {})) {
    if (/^\d+(\.\d+)?(px|rem|em)$/.test(String(token.$value)))
      root.style.setProperty('--radius-' + name, token.$value);
  }
  if (tokens.font?.signifier?.$value)
    root.style.setProperty(
      '--font-signifier',
      JSON.stringify(tokens.font.signifier.$value) + ', Georgia, ui-serif, serif',
    );
  if (tokens.font?.sohne?.$value)
    root.style.setProperty(
      '--font-sohne',
      JSON.stringify(tokens.font.sohne.$value) + ', Inter, ui-sans-serif, system-ui, sans-serif',
    );
}
