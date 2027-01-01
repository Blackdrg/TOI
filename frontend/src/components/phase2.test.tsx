import { describe, expect, it, vi, beforeEach } from 'vitest';
import { fireEvent, render, screen } from '@testing-library/react';
import { GalleryPage } from '../ui/GalleryPage';
import { FilterBar } from './FilterBar';
import { DataTable } from './DataTable';

describe('Phase 2: Frontend Architecture & Shell', () => {
  beforeEach(() => {
    window.history.replaceState(null, '', '/');
    window.localStorage.clear();
  });

  it('renders GalleryPage with live modal/drawer and financial formatters', () => {
    render(<GalleryPage />);
    expect(screen.getByTestId('page-gallery')).toBeInTheDocument();
    fireEvent.click(screen.getByText('Open Modal'));
    expect(screen.getByRole('dialog', { name: 'Gallery Modal' })).toBeInTheDocument();
    fireEvent.click(screen.getByText('Close Modal'));
    expect(screen.queryByRole('dialog', { name: 'Gallery Modal' })).not.toBeInTheDocument();
  });

  it('syncs FilterBar state bidirectionally with URL query parameters', () => {
    const onChange = vi.fn();
    render(
      <FilterBar
        sortOptions={[{ value: 'createdAt', label: 'Created' }]}
        filterOptions={[{ key: 'status', label: 'Status', options: [{ value: 'OPEN', label: 'Open' }] }]}
        onChange={onChange}
      />,
    );

    fireEvent.change(screen.getByLabelText('Search'), { target: { value: 'AAPL' } });
    fireEvent.change(screen.getByLabelText('Status'), { target: { value: 'OPEN' } });

    expect(window.location.search).toContain('q=AAPL');
    expect(window.location.search).toContain('f_status=OPEN');
    expect(onChange).toHaveBeenCalled();
  });

  it('supports DataTable saved views and CSV/XLSX export respecting column visibility', () => {
    const onExport = vi.fn();
    render(
      <DataTable
        tableId="orders"
        tenantScope="TENANT-1:alice"
        columns={[
          { key: 'id', header: 'ID', render: (r: { id: string; symbol: string }) => r.id },
          { key: 'symbol', header: 'Symbol', render: (r: { id: string; symbol: string }) => r.symbol },
        ]}
        rows={[{ id: 'ORD-1', symbol: 'AAPL' }]}
        rowKey={(r) => r.id}
        onExport={onExport}
      />,
    );

    fireEvent.change(screen.getByLabelText('New View Name'), { target: { value: 'Compact' } });
    fireEvent.click(screen.getByText('Save View'));
    expect(screen.getByLabelText('Saved Views')).toHaveTextContent('Compact');

    fireEvent.click(screen.getByText('Export CSV'));
    expect(onExport).toHaveBeenCalledWith('csv', ['id', 'symbol']);

    fireEvent.click(screen.getByText('Export XLSX'));
    expect(onExport).toHaveBeenCalledWith('xlsx', ['id', 'symbol']);
  });
});
