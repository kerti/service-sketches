import { DatePipe } from '@angular/common';
import { Component, inject, signal } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { MatDialog } from '@angular/material/dialog';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { MatPaginatorModule } from '@angular/material/paginator';
import { Subscription } from 'rxjs';
import { GENDERS, Patient, PatientPage } from './patient';
import { PatientApi } from './patient-api';
import { PatientForm } from './patient-form';

const PAGE_SIZE = 10;

@Component({
  selector: 'app-patient-list',
  imports: [DatePipe, MatButtonModule, MatFormFieldModule, MatInputModule, MatPaginatorModule],
  templateUrl: './patient-list.html',
  styleUrl: './patient-list.css',
})
export class PatientList {
  private readonly api = inject(PatientApi);
  private readonly dialog = inject(MatDialog);

  protected readonly genders = GENDERS;
  protected readonly result = signal<PatientPage | null>(null);
  protected readonly error = signal('');

  private searchText = '';
  private pageNumber = 0;
  private listRequest?: Subscription;
  private editRequest?: Subscription;

  constructor() {
    this.load();
  }

  protected search(text: string) {
    this.searchText = text;
    this.goToPage(0);
  }

  protected goToPage(pageNumber: number) {
    this.pageNumber = pageNumber;
    this.load();
  }

  protected create() {
    this.openForm(null);
  }

  // the row may be old, so get the latest version first
  protected edit(id: string) {
    // a double click must not open two forms
    this.editRequest?.unsubscribe();

    this.editRequest = this.api.get(id).subscribe({
      next: (patient) => this.openForm(patient),
      error: () => this.error.set('Could not open the patient.'),
    });
  }

  protected delete(patient: Patient) {
    const name = `${patient.firstName} ${patient.lastName} (${patient.pid})`;
    if (!confirm(`Permanently delete ${name}?`)) {
      return;
    }

    this.api.delete(patient.id).subscribe({
      next: () => this.load(),
      error: () => this.error.set('Could not delete the patient.'),
    });
  }

  protected load() {
    // a slow, older reply must not replace a newer one
    this.listRequest?.unsubscribe();

    this.listRequest = this.api.search(this.searchText, this.pageNumber, PAGE_SIZE).subscribe({
      next: (result) => this.show(result),
      error: () => this.error.set('Could not load patients.'),
    });
  }

  private openForm(patient: Patient | null) {
    this.dialog
      .open(PatientForm, { data: patient, width: '640px' })
      .afterClosed()
      .subscribe(() => this.load());
  }

  private show(result: PatientPage) {
    // the last patient on the last page was deleted
    const isPastLastPage = result.content.length === 0 && result.totalElements > 0;
    if (isPastLastPage) {
      const lastPage = Math.ceil(result.totalElements / PAGE_SIZE) - 1;
      this.goToPage(lastPage);
      return;
    }

    this.error.set('');
    this.result.set(result);
  }
}
