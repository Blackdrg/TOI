import React, { useState } from 'react';

export const DemoAutoFillButton: React.FC<{ orderId: string; onFilled?: () => void }> = ({
  orderId,
  onFilled,
}) => {
  const [loading, setLoading] = useState(false);
  const [status, setStatus] = useState<string | null>(null);

  const handleTrigger = async () => {
    setLoading(true);
    setStatus(null);
    try {
      const res = await fetch(`/api/v1/execution/orders/${encodeURIComponent(orderId)}/simulate-autofill`, {
        method: 'POST',
        credentials: 'include',
      });
      if (!res.ok) throw new Error(`HTTP ${res.status}`);
      const data = (await res.json()) as { fillCount: number };
      setStatus(`${data.fillCount} fills`);
      onFilled?.();
    } catch (err) {
      setStatus(err instanceof Error ? err.message : 'Failed');
    } finally {
      setLoading(false);
    }
  };

  return (
    <span style={{ display: 'inline-flex', alignItems: 'center', gap: 6 }}>
      <button type="button" className="fin-btn" disabled={loading} onClick={handleTrigger}>
        {loading ? 'Simulating...' : 'Simulate Auto-Fill'}
      </button>
      {status && <span style={{ fontSize: 11, color: 'var(--text-secondary)' }}>{status}</span>}
    </span>
  );
};
