import { fireEvent, render, screen } from '@testing-library/react';
import { describe, expect, it, vi } from 'vitest';
import { ApiError } from '../api';
import { ErrorBanner } from './Common';

describe('ErrorBanner', () => {
  it('renders nothing without an error', () => {
    const { container } = render(<ErrorBanner error={null} />);
    expect(container).toBeEmptyDOMElement();
  });

  it('explains a stale-version conflict and offers to load the latest data', () => {
    const reload = vi.fn();
    render(<ErrorBanner error={new ApiError('Changed by someone else', 409, 'STALE_VERSION')} onReload={reload} />);
    expect(screen.getByText('Out of date')).toBeInTheDocument();
    fireEvent.click(screen.getByRole('button', { name: 'Load latest' }));
    expect(reload).toHaveBeenCalled();
  });

  it('lists field-level validation errors', () => {
    render(<ErrorBanner error={new ApiError('Request validation failed.', 400, 'VALIDATION_FAILED', { text: 'must not be blank' })} />);
    expect(screen.getByText('text: must not be blank')).toBeInTheDocument();
  });
});
