import { HttpClient } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';
import { Patient, PatientInput, PatientPage } from './patient';

const PATIENTS_URL = '/api/patients';

@Injectable({ providedIn: 'root' })
export class PatientApi {
  private readonly http = inject(HttpClient);

  search(search: string, page: number, size: number) {
    return this.http.get<PatientPage>(PATIENTS_URL, { params: { search, page, size } });
  }

  get(id: string) {
    return this.http.get<Patient>(`${PATIENTS_URL}/${id}`);
  }

  create(input: PatientInput) {
    return this.http.post<Patient>(PATIENTS_URL, input);
  }

  update(id: string, version: number, input: PatientInput) {
    return this.http.put<Patient>(`${PATIENTS_URL}/${id}`, { ...input, version });
  }

  delete(id: string) {
    return this.http.delete<void>(`${PATIENTS_URL}/${id}`);
  }
}
