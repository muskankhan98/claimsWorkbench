import { describe, expect, it } from 'vitest';
import { buildClaimsQuery } from './api';
import type { ClaimFilters } from './types';

const base: ClaimFilters = { status: [], q: '', overdue: false, sortBy: 'reportedAt', dir: 'asc', page: 0 };

describe('buildClaimsQuery', () => {
  it('always scopes to the adjuster and sends paging/sort', () => {
    const qs = new URLSearchParams(buildClaimsQuery(7, base));
    expect(qs.get('adjusterId')).toBe('7');
    expect(qs.get('sortBy')).toBe('reportedAt');
    expect(qs.get('page')).toBe('0');
    expect(qs.has('overdue')).toBe(false);
  });

  it('repeats status for multi-select and trims the search term', () => {
    const qs = new URLSearchParams(buildClaimsQuery(1, { ...base, status: ['NEW', 'APPROVED'], q: '  smith ', overdue: true }));
    expect(qs.getAll('status')).toEqual(['NEW', 'APPROVED']);
    expect(qs.get('q')).toBe('smith');
    expect(qs.get('overdue')).toBe('true');
  });
});
