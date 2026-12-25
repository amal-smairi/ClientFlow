import { useState } from 'react';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import { render, screen, waitFor, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { MemoryRouter } from 'react-router-dom';
import WebformPublication from './WebformPublication';
import WebformDesigner from './WebformDesigner';
import SegmentMembers from './SegmentMembers';
import { CRM_API } from '../services/api';
vi.mock('../services/api', () => ({
  CRM_API: { get: vi.fn(), post: vi.fn() },
  apiError: (error) => error.message,
}));
vi.mock('../context/WorkspaceContext', () => ({
  useWorkspace: () => ({
    organization: { timeZone: 'Asia/Kolkata' },
    modules: [
      {
        key: 'leads',
        label: 'Leads',
        fields: [
          { key: 'firstName', label: 'First name', type: 'text', required: true },
          { key: 'lastName', label: 'Last name', type: 'text', required: true },
          { key: 'status', label: 'Lead status', type: 'select', options: ['NEW'] },
          { key: 'assignedTo', label: 'Owner', type: 'user' },
        ],
      },
    ],
  }),
}));
let publication;
beforeEach(() => {
  vi.clearAllMocks();
  publication = {
    id: 3,
    version: 4,
    name: 'Lead inquiry',
    enabled: false,
    publishedVersion: 0,
    hasUnpublishedChanges: true,
  };
  CRM_API.get.mockImplementation(async (path) => ({
    data: path.endsWith('/submissions')
      ? { content: [], totalElements: 0, totalPages: 1 }
      : publication,
  }));
  CRM_API.post.mockImplementation(async () => {
    publication = {
      ...publication,
      enabled: true,
      publishedVersion: 1,
      publicUrl: '/forms/' + 'a'.repeat(43),
      hasUnpublishedChanges: false,
    };
    return { data: publication };
  });
});
function Designer() {
  const [value, setValue] = useState('');
  return (
    <>
      <WebformDesigner sourceModule="leads" value={value} onChange={setValue} />
      <output aria-label="Saved draft">{value}</output>
    </>
  );
}
describe('Real webform and segment actions', () => {
  it('builds public fields without exposing ownership or status as visitor inputs', async () => {
    const user = userEvent.setup();
    render(<Designer />);
    const builder = screen.getByRole('region', { name: 'Public form designer' });
    expect(within(builder).queryByRole('checkbox', { name: /Owner|Lead status/ })).toBeNull();
    await user.click(within(builder).getByRole('checkbox', { name: 'First name *' }));
    const draft = JSON.parse(screen.getByLabelText('Saved draft').textContent);
    expect(draft.inputs).toEqual([{ key: 'firstName', label: 'First name', required: true }]);
    expect(draft.consentText).toBeTruthy();
  });
  it('publishes the actual draft version and exposes the server-issued public link', async () => {
    const user = userEvent.setup();
    render(
      <MemoryRouter future={{ v7_startTransition: true, v7_relativeSplatPath: true }}>
        <WebformPublication record={{ id: 3, version: 4 }} />
      </MemoryRouter>,
    );
    await screen.findByText('Unpublished draft changes');
    await user.click(screen.getByRole('button', { name: 'Publish current draft' }));
    await waitFor(() =>
      expect(CRM_API.post).toHaveBeenCalledWith('/platform/webforms/3/publish', { version: 4 }),
    );
    expect(await screen.findByRole('link', { name: 'Open public form' })).toHaveProperty(
      'pathname',
      '/forms/' + 'a'.repeat(43),
    );
    expect(screen.getByText('Published version 1')).toBeTruthy();
  });
  it('treats segment source failures as errors and shows real canonical matches on retry', async () => {
    CRM_API.post
      .mockRejectedValueOnce(new Error('The source service is unavailable.'))
      .mockResolvedValueOnce({
        data: {
          content: [{ id: 8, firstName: 'Maya', lastName: 'Shah' }],
          totalElements: 1,
          totalPages: 1,
        },
      });
    const user = userEvent.setup();
    render(
      <MemoryRouter future={{ v7_startTransition: true, v7_relativeSplatPath: true }}>
        <SegmentMembers record={{ id: 4, module: 'leads' }} />
      </MemoryRouter>,
    );
    await user.click(screen.getByRole('button', { name: 'Resolve segment' }));
    expect(await screen.findByRole('alert')).toHaveProperty(
      'textContent',
      'The source service is unavailable.',
    );
    expect(screen.queryByText('No matching accessible records')).toBeNull();
    await user.click(screen.getByRole('button', { name: 'Resolve segment' }));
    expect(await screen.findByRole('link', { name: 'Maya Shah' })).toHaveProperty(
      'pathname',
      '/dashboard/leads/8',
    );
    expect(CRM_API.post).toHaveBeenCalledWith(
      '/platform/segments/4/resolve',
      expect.objectContaining({
        page: 0,
        size: 25,
        fields: ['id', 'firstName', 'lastName', 'status', 'assignedTo'],
      }),
    );
  });
});
