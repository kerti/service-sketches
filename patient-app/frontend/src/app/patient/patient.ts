export interface PatientInput {
  firstName: string;
  lastName: string;
  dateOfBirth: string; // yyyy-MM-dd
  gender: string;
  phone: string;
  address: string;
  suburb: string;
  state: string;
  postcode: string;
}

export interface Patient extends PatientInput {
  id: string; // UUID, for the API
  pid: string; // for people
  version: number;
}

export interface PatientPage {
  content: Patient[];
  page: number;
  size: number;
  totalElements: number;
}

export const GENDERS: Record<string, string> = {
  FEMALE: 'Female',
  MALE: 'Male',
  NON_BINARY: 'Non-binary',
  OTHER: 'Other',
  NOT_STATED: 'Not stated',
};

export const STATES = ['ACT', 'NSW', 'NT', 'QLD', 'SA', 'TAS', 'VIC', 'WA'];
