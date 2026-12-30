import { HttpErrorResponse } from '@angular/common/http';
import { TestBed } from '@angular/core/testing';
import { MAT_DIALOG_DATA, MatDialogRef } from '@angular/material/dialog';
import { of, throwError } from 'rxjs';
import { vi } from 'vitest';
import { Patient, PatientInput } from './patient';
import { PatientApi } from './patient-api';
import { PatientForm } from './patient-form';

const input: PatientInput = {
  firstName: 'Jane',
  lastName: 'Doe',
  dateOfBirth: '1990-04-12',
  gender: 'FEMALE',
  phone: '0491570006',
  address: '1 Example Street',
  suburb: 'Darwin City',
  state: 'NT',
  postcode: '0800',
};
const jane: Patient = { ...input, id: 'uuid-1', pid: 'P00000018', version: 3 };

describe('PatientForm', () => {
  const api = { create: vi.fn(), update: vi.fn() };
  const dialog = { close: vi.fn() };

  beforeEach(() => vi.resetAllMocks());

  async function open(patient: Patient | null) {
    TestBed.configureTestingModule({
      providers: [
        { provide: PatientApi, useValue: api },
        { provide: MatDialogRef, useValue: dialog },
        { provide: MAT_DIALOG_DATA, useValue: patient },
      ],
    });
    const fixture = TestBed.createComponent(PatientForm);
    await fixture.whenStable();
    return fixture;
  }

  it('does not send an empty form', async () => {
    const form = (await open(null)).componentInstance;
    form.save();

    expect(api.create).not.toHaveBeenCalled();
  });

  it('creates a patient and closes', async () => {
    api.create.mockReturnValue(of(jane));
    const form = (await open(null)).componentInstance;
    form.form.setValue(input);
    form.save();

    expect(api.create).toHaveBeenCalledWith(input);
    expect(dialog.close).toHaveBeenCalled();
  });

  it('updates with the version it was opened with', async () => {
    api.update.mockReturnValue(of(jane));
    const form = (await open(jane)).componentInstance;
    form.save();

    expect(api.update).toHaveBeenCalledWith('uuid-1', 3, input);
  });

  it('stays open and explains a conflict', async () => {
    api.update.mockReturnValue(throwError(() => new HttpErrorResponse({ status: 409 })));
    const fixture = await open(jane);
    fixture.componentInstance.save();
    await fixture.whenStable();

    expect(dialog.close).not.toHaveBeenCalled();
    expect(fixture.nativeElement.textContent).toContain('Someone else changed this patient');
  });

  it.each([
    ['firstName', '  '],
    ['dateOfBirth', '2999-01-01'],
    ['phone', '12345'],
    ['postcode', '800'],
  ] as const)('rejects invalid %s', async (field, value) => {
    const { form } = (await open(null)).componentInstance;
    form.setValue({ ...input, [field]: value });

    expect(form.controls[field].invalid).toBe(true);
  });
});
