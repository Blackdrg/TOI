import React, { useEffect, useState } from 'react';

interface ChatChannel {
  channelId: string;
  name: string;
  channelType: string;
}

interface ChatMessage {
  messageId: string;
  senderId: string;
  body: string;
  tickerTag?: string | null;
  createdAt: string;
}

export const IbChatPanel: React.FC = () => {
  const [channels, setChannels] = useState<ChatChannel[]>([]);
  const [activeChannelId, setActiveChannelId] = useState<string>('');
  const [messages, setMessages] = useState<ChatMessage[]>([]);
  const [draft, setDraft] = useState('');
  const [tickerTag, setTickerTag] = useState('');
  const [search, setSearch] = useState('');
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    fetch('/api/v1/chat/channels', { credentials: 'include' })
      .then((r) => (r.ok ? r.json() : Promise.reject(new Error(`HTTP ${r.status}`))))
      .then((list: ChatChannel[]) => {
        setChannels(list);
        if (list.length > 0 && !activeChannelId) {
          setActiveChannelId(list[0].channelId);
        }
      })
      .catch((err) => setError(err instanceof Error ? err.message : 'Failed to load channels'));
  }, []);

  useEffect(() => {
    if (!activeChannelId) return;
    fetch(`/api/v1/chat/channels/${encodeURIComponent(activeChannelId)}/messages?page=0&size=50`, {
      credentials: 'include',
    })
      .then((r) => (r.ok ? r.json() : Promise.reject(new Error(`HTTP ${r.status}`))))
      .then((page: { content: ChatMessage[] }) => setMessages(page.content ?? []))
      .catch((err) => setError(err instanceof Error ? err.message : 'Failed to load messages'));
  }, [activeChannelId]);

  const handleSend = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!activeChannelId || !draft.trim()) return;
    setError(null);
    try {
      const res = await fetch(`/api/v1/chat/channels/${encodeURIComponent(activeChannelId)}/messages`, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        credentials: 'include',
        body: JSON.stringify({ body: draft.trim(), tickerTag: tickerTag.trim() || null }),
      });
      if (!res.ok) throw new Error(`Send failed (${res.status})`);
      const created = (await res.json()) as ChatMessage;
      setMessages((prev) => [created, ...prev]);
      setDraft('');
      setTickerTag('');
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Failed to send');
    }
  };

  const filtered = messages.filter(
    (m) =>
      !search.trim() ||
      m.body.toLowerCase().includes(search.toLowerCase()) ||
      (m.tickerTag ?? '').toLowerCase().includes(search.toLowerCase()),
  );

  return (
    <div data-testid="ib-chat-panel" style={{ display: 'grid', gap: 8, padding: 12, background: 'var(--surface-panel)', border: '1px solid var(--border-subtle)', borderRadius: 6 }}>
      <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', gap: 8 }}>
        <strong>Institutional IB Chat (SEC-02)</strong>
        <select
          aria-label="Chat Channel"
          className="fin-input"
          value={activeChannelId}
          onChange={(e) => setActiveChannelId(e.target.value)}
        >
          {channels.map((ch) => (
            <option key={ch.channelId} value={ch.channelId}>
              #{ch.name}
            </option>
          ))}
        </select>
        <input
          type="search"
          aria-label="Search Chat"
          placeholder="Search history..."
          className="fin-input"
          value={search}
          onChange={(e) => setSearch(e.target.value)}
        />
      </div>

      {error && <div style={{ color: '#ef4444', fontSize: 12 }}>{error}</div>}

      <div style={{ maxHeight: 220, overflowY: 'auto', display: 'grid', gap: 6 }}>
        {filtered.map((m) => (
          <div key={m.messageId} style={{ fontSize: 12, padding: 6, borderBottom: '1px solid var(--border-subtle)' }}>
            <span style={{ fontWeight: 600 }}>{m.senderId}</span>{' '}
            {m.tickerTag && <span style={{ color: '#38bdf8', fontFamily: 'var(--font-mono)' }}>${m.tickerTag}</span>}
            <div>{m.body}</div>
          </div>
        ))}
      </div>

      <form onSubmit={handleSend} style={{ display: 'flex', gap: 6 }}>
        <input
          aria-label="Ticker Tag"
          placeholder="Ticker"
          className="fin-input"
          value={tickerTag}
          onChange={(e) => setTickerTag(e.target.value)}
          style={{ width: 80 }}
        />
        <input
          aria-label="Chat Message"
          placeholder="Type compliant desk message..."
          className="fin-input"
          value={draft}
          onChange={(e) => setDraft(e.target.value)}
          style={{ flex: 1 }}
        />
        <button type="submit" className="fin-btn fin-btn-primary">Send</button>
      </form>
    </div>
  );
};
