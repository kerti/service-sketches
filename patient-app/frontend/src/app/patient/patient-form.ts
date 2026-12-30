import { HttpErrorResponse } from '@angular/common/http';
import { Component, inject, signal } from '@angular/core';
import {
  AbstractControl,
  NonNullableFormBuilder,
  ReactiveFormsModule,
  Validators,
} from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MAT_DIALOG_DATA, MatDialogModule, MatDialogRef } from '@angular/material/dialog';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { GENDERS, Patient, STATES } from './patient';
import { PatientApi } from './patient-api';

// same rules as PatientRequest in the backend
const PHONE = /^(\+61[ -]?|\(?0)[2-478]\)?([ -]?\d){8}$/;
const POSTCODE = /^\d{4}$/;
const NOT_BLANK = /\S/;

function requiredText(maxLength: number) {
  return [Validators.required, Validators.pattern(NOT_BLANK), Validators.maxLength(maxLength)];
}

function notInFuture(control: AbstractControl<string>) {
  return control.value > today() ? { future: true } : null;
}

// local date as yyyy-MM-dd, the format Sweden uses
function today() {
  return new Date().toLocaleDateString('sv');
}

/** Dialog. Data: the patient to edit, or null to create one. */
@Component({
  selector: 'app-patient-form',
  imports: [
    ReactiveFormsModule,
    MatButtonModule,
    MatDialogModule,
    MatFormFieldModule,
    MatInputModule,
  ],
  templateUrl: './patient-form.html',
  styleUrl: './patient-form.css',
})
export class PatientForm {
  private readonly api = inject(PatientApi);
  private readonly dialog = inject(MatDialogRef<PatientForm>);

  protected readonly patient = inject<Patient | null>(MAT_DIALOG_DATA);
  protected readonly genders = GENDERS;
  protected readonly genderCodes = Object.keys(GENDERS);
  protected readonly states = STATES;
  protected readonly today = today();
  protected readonly saving = signal(false);
  protected readonly error = signal('');

  readonly form = inject(NonNullableFormBuilder).group({
    firstName: ['', requiredText(100)],
    lastName: ['', requiredText(100)],
    dateOfBirth: ['', [Validators.required, notInFuture]],
    gender: ['', Validators.required],
    phone: ['', [Validators.required, Validators.pattern(PHONE)]],
    address: ['', requiredText(200)],
    suburb: ['', requiredText(100)],
    state: ['', Validators.required],
    postcode: ['', [Validators.required, Validators.pattern(POSTCODE)]],
  });

  constructor() {
    if (this.patient) {
      this.form.patchValue(this.patient);
    }
  }

  save() {
    this.form.markAllAsTouched(); // shows the field errors
    if (this.form.invalid || this.saving()) {
      return;
    }

    this.saving.set(true);
    this.error.set('');

    this.sendRequest().subscribe({
      next: () => this.dialog.close(),
      error: (response: HttpErrorResponse) => {
        this.saving.set(false);
        this.error.set(errorMessage(response));
      },
    });
  }

  private sendRequest() {
    const input = this.form.getRawValue();
    if (this.patient) {
      return this.api.update(this.patient.id, this.patient.version, input);
    }
    return this.api.create(input);
  }
}

function errorMessage(response: HttpErrorResponse) {
  switch (response.status) {
    case 400:
      return 'The server rejected these details. ' + fieldErrors(response);
    case 404:
      return 'This patient no longer exists.';
    case 409:
      return 'Someone else changed this patient. Cancel and open it again.';
    default:
      return 'Could not save. Please try again.';
  }
}

// { phone: "must be ..." } -> "phone must be ..."
function fieldErrors(response: HttpErrorResponse) {
  const errors: Record<string, string> = response.error?.errors ?? {};
  return Object.entries(errors)
    .map(([field, message]) => `${field} ${message}`)
    .join(', ');
}
