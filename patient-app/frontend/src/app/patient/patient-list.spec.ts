import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { MatDialog } from '@angular/material/dialog';
import { EMPTY } from 'rxjs';
import { vi } from 'vitest';
import { Patient } from './patient';
import { PatientForm } from './patient-form';
import { PatientList } from './patient-list';

const jane: Patient = {
  id: 'uuid-1',
  pid: 'P00000018',
  version: 0,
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

describe('PatientList', () => {
  let http: HttpTestingController;
  let fixture: ComponentFixture<PatientList>;
  let element: HTMLElement;
  const dialog = { open: vi.fn(() => ({ afterClosed: () => EMPTY })) };

  beforeEach(async () => {
    TestBed.configureTestingModule({
      providers: [
        provideHttpClient(),
        provideHttpClientTesting(),
        { provide: MatDialog, useValue: dialog },
      ],
    });
    http = TestBed.inject(HttpTestingController);
    fixture = TestBed.createComponent(PatientList);
    element = fixture.nativeElement;
    await replyToSearch('', 0, [jane], 11);
  });

  afterEach(() => {
    http.verify();
    vi.restoreAllMocks();
  });

  // expects one search request and answers it
  async function replyToSearch(
    search: string,
    page: number,
    content: Patient[],
    totalElements: number,
  ) {
    const url = `/api/patients?search=${search}&page=${page}&size=10`;
    http.expectOne(url).flush({ content, page, size: 10, totalElements });
    await fixture.whenStable();
  }

  function click(selector: string) {
    element.querySelector<HTMLElement>(selector)!.click();
  }

  it('shows patients', () => {
    const row = element.querySelector('tbody tr')!.textContent;

    expect(row).toContain('P00000018');
    expect(row).toContain('Doe, Jane');
    expect(row).toContain('12/04/1990');
    expect(row).toContain('Female');
  });

  it('searches on the server', async () => {
    element.querySelector('input')!.value = 'zzz';
    click('.search button');
    await replyToSearch('zzz', 0, [], 0);

    expect(element.textContent).toContain('No patients found.');
  });

  it('loads the next page, and steps back if it is empty', async () => {
    click('.mat-mdc-paginator-navigation-next');
    await replyToSearch('', 1, [], 10);
    await replyToSearch('', 0, [jane], 10);

    expect(element.textContent).toContain('Doe, Jane');
  });

  it('opens the form with the latest version', () => {
    const latest = { ...jane, suburb: 'Palmerston', version: 1 };
    click('[aria-label="Edit P00000018"]');
    http.expectOne('/api/patients/uuid-1').flush(latest);

    expect(dialog.open).toHaveBeenCalledWith(
      PatientForm,
      expect.objectContaining({ data: latest }),
    );
  });

  it('shows an error when the patient cannot be opened', async () => {
    click('[aria-label="Edit P00000018"]');
    http.expectOne('/api/patients/uuid-1').flush('', { status: 404, statusText: 'Not Found' });
    await fixture.whenStable();

    expect(element.querySelector('[role=alert]')!.textContent).toContain(
      'Could not open the patient',
    );
  });

  it('deletes after confirmation', async () => {
    vi.spyOn(window, 'confirm').mockReturnValue(true);
    click('[aria-label="Delete P00000018"]');
    http.expectOne({ method: 'DELETE', url: '/api/patients/uuid-1' }).flush(null);
    await replyToSearch('', 0, [], 0);

    expect(element.textContent).toContain('No patients found.');
  });

  it('does not delete without confirmation', () => {
    vi.spyOn(window, 'confirm').mockReturnValue(false);
    click('[aria-label="Delete P00000018"]');

    http.expectNone('/api/patients/uuid-1');
  });

  it('shows an error when loading fails', async () => {
    click('.search button');
    http
      .expectOne((request) => request.url === '/api/patients')
      .flush('', { status: 500, statusText: 'Server Error' });
    await fixture.whenStable();

    expect(element.querySelector('[role=alert]')!.textContent).toContain('Could not load patients');
  });
});
