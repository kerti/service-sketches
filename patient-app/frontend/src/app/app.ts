import { Component } from '@angular/core';
import { PatientList } from './patient/patient-list';

@Component({
  selector: 'app-root',
  imports: [PatientList],
  template: '<app-patient-list />',
})
export class App {}
