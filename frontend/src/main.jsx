import React from 'react';
import ReactDOM from 'react-dom/client';
import App from './App.jsx';
import './index.css';
import './design/redesign.css';
import './design/emerald-theme.css';
import { applyDesignTokens } from './design/applyTokens';

applyDesignTokens();

ReactDOM.createRoot(document.getElementById('root')).render(
  <React.StrictMode>
    <App />
  </React.StrictMode>,
);
