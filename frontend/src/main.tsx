import React from 'react';
import ReactDOM from 'react-dom/client';
import { BrowserRouter } from 'react-router-dom';
import { QueryClientProvider } from '@tanstack/react-query';
import { queryClient } from './app/queryClient';
import { App } from './App';
import { TerminalShellApp } from './shell/TerminalShellApp';
import './index.css';

const isLegacyRoute = window.location.pathname.startsWith('/legacy');

ReactDOM.createRoot(document.getElementById('root')!).render(
  <React.StrictMode>
    <QueryClientProvider client={queryClient}>
      <BrowserRouter>
        {isLegacyRoute ? <App /> : <TerminalShellApp />}
      </BrowserRouter>
    </QueryClientProvider>
  </React.StrictMode>
);
