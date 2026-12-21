import React from 'react';
import ReactDOM from 'react-dom/client';
import { App } from './App';
import { TerminalShellApp } from './shell/TerminalShellApp';
import './index.css';

const isLegacyRoute = window.location.pathname.startsWith('/legacy');

ReactDOM.createRoot(document.getElementById('root')!).render(
  <React.StrictMode>
    {isLegacyRoute ? <App /> : <TerminalShellApp />}
  </React.StrictMode>
);
