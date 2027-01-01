import React, { useState } from 'react';
import { NavLink } from 'react-router-dom';
import { TOI_NAV_GROUPS, type NavItem } from './navigationConfig';

export interface ToiSidebarProps {
  activeItemId?: string;
  onSelectItem?: (item: NavItem) => void;
  collapsed?: boolean;
  onToggleCollapse?: () => void;
}

export const ToiSidebar: React.FC<ToiSidebarProps> = ({
  activeItemId,
  onSelectItem,
  collapsed = false,
  onToggleCollapse,
}) => {
  const [openGroups, setOpenGroups] = useState<Record<string, boolean>>({
    dashboard: true,
    trading: true,
    portfolio: false,
    risk: true,
    operations: true,
    compliance: false,
    research: false,
  });

  const toggleGroup = (id: string) => {
    setOpenGroups((prev) => ({ ...prev, [id]: !prev[id] }));
  };

  return (
    <aside
      data-testid="toi-sidebar"
      style={{
        width: collapsed ? 48 : 210,
        minWidth: collapsed ? 48 : 210,
        background: 'var(--surface-panel)',
        borderRight: '1px solid var(--border-subtle)',
        display: 'flex',
        flexDirection: 'column',
        overflowY: 'auto',
        fontSize: 12,
      }}
    >
      <div
        style={{
          display: 'flex',
          alignItems: 'center',
          justifyContent: collapsed ? 'center' : 'space-between',
          padding: '8px 10px',
          borderBottom: '1px solid var(--border-subtle)',
          fontWeight: 700,
          letterSpacing: '0.04em',
        }}
      >
        {!collapsed && <span>TOI</span>}
        {onToggleCollapse && (
          <button type="button" className="fin-btn" onClick={onToggleCollapse} aria-label="Toggle sidebar">
            {collapsed ? '»' : '«'}
          </button>
        )}
      </div>
      {!collapsed &&
        TOI_NAV_GROUPS.map((group) => {
          const isOpen = Boolean(openGroups[group.id]);
          return (
            <div key={group.id} style={{ borderBottom: '1px solid var(--fin-border-subtle)' }}>
              <button
                type="button"
                onClick={() => toggleGroup(group.id)}
                style={{
                  width: '100%',
                  display: 'flex',
                  justifyContent: 'space-between',
                  alignItems: 'center',
                  padding: '7px 10px',
                  background: 'transparent',
                  border: 'none',
                  color: 'var(--text-secondary)',
                  fontWeight: 600,
                  fontSize: 11,
                  textTransform: 'uppercase',
                  cursor: 'pointer',
                }}
              >
                <span>{group.label}</span>
                <span>{isOpen ? '▾' : '▸'}</span>
              </button>
              {isOpen && (
                <div style={{ display: 'flex', flexDirection: 'column', paddingBottom: 4 }}>
                  {group.items.map((item) => (
                    <NavLink
                      key={item.id}
                      to={item.path}
                      onClick={() => onSelectItem?.(item)}
                      style={({ isActive }) => {
                        const active = isActive || item.id === activeItemId;
                        return {
                          textAlign: 'left',
                          padding: '5px 14px',
                          background: active ? 'var(--surface-elevated)' : 'transparent',
                          color: active ? 'var(--text-primary)' : 'var(--text-secondary)',
                          border: 'none',
                          borderLeft: active ? '2px solid var(--accent-primary)' : '2px solid transparent',
                          cursor: 'pointer',
                          fontSize: 12,
                          textDecoration: 'none',
                          display: 'block',
                        };
                      }}
                    >
                      {item.label}
                    </NavLink>
                  ))}
                </div>
              )}
            </div>
          );
        })}
    </aside>
  );
};
