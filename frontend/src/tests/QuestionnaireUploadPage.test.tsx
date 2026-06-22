import { fireEvent, render, screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { MemoryRouter } from 'react-router-dom';
import { describe, expect, it, vi } from 'vitest';
import { QuestionnaireUploadPage } from '../features/staff/QuestionnaireUploadPage';

const mutate = vi.fn();

vi.mock('../api/hooks', () => ({
  useUploadQuestionnaire: () => ({
    mutate,
    isPending: false,
    error: null,
    data: null
  })
}));

function renderPage() {
  return render(
    <MemoryRouter>
      <QuestionnaireUploadPage />
    </MemoryRouter>
  );
}

describe('QuestionnaireUploadPage', () => {
  it('rejects non-Questionnaire JSON client-side', async () => {
    mutate.mockClear();
    renderPage();
    const textarea = screen.getByLabelText('Questionnaire JSON');
    await userEvent.clear(textarea);
    fireEvent.change(textarea, { target: { value: '{"resourceType":"Patient"}' } });
    await userEvent.click(screen.getByRole('button', { name: /Questionnaire hochladen/i }));
    expect(await screen.findByText(/resourceType "Questionnaire"/i)).toBeInTheDocument();
    expect(mutate).not.toHaveBeenCalled();
  });

  it('posts valid Questionnaire JSON', async () => {
    mutate.mockClear();
    renderPage();
    await userEvent.click(screen.getByRole('button', { name: /Questionnaire hochladen/i }));
    expect(mutate).toHaveBeenCalledWith(expect.objectContaining({ resourceType: 'Questionnaire' }));
  });
});
