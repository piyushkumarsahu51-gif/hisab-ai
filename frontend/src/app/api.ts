import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';

export interface User { name: string; businessName: string; }
export interface Registration {
  phone: string; password: string; name: string; businessName: string; inviteCode: string;
}
export interface Party { id: string; name: string; }
export interface Balance { partyId: string; name: string; balance: number; }
export interface Entry {
  id: string; entryType: string; paymentMode: string | null; partyId: string | null;
  amount: number; entryDate: string; description: string | null;
}
export interface NewEntry {
  entryType: string; paymentMode: string | null; partyId: string | null;
  amount: string; description: string | null; entryDate: string | null;
}

export interface Proposal {
  intent: string; entryType: string | null; partyId: string | null; newPartyName: string | null;
  amount: number | null; paymentMode: string | null; entryDate: string; warnings: string[]; answer: string | null;
}

@Injectable({ providedIn: 'root' })
export class Api {
  private http = inject(HttpClient);

  me() { return this.http.get<User>('/api/auth/me'); }
  login(phone: string, password: string) { return this.http.post<User>('/api/auth/login', { phone, password }); }
  register(details: Registration) { return this.http.post<User>('/api/auth/register', details); }
  logout() { return this.http.post<void>('/api/auth/logout', null); }

  changePassword(currentPassword: string, newPassword: string) {
    return this.http.post<void>('/api/auth/password', { currentPassword, newPassword });
  }

  parse(text: string, lastPartyId: string | null) {
    return this.http.post<Proposal>('/api/assistant/parse', { text, lastPartyId });
  }
  parties() { return this.http.get<Party[]>('/api/parties'); }
  addParty(name: string) { return this.http.post<Party>('/api/parties', { name }); }
  entries() { return this.http.get<Entry[]>('/api/entries'); }
  balances() { return this.http.get<Balance[]>('/api/balances'); }
  cancel(id: string) { return this.http.delete<void>(`/api/entries/${id}`); }

  addEntry(entry: NewEntry, key: string) {
    return this.http.post<Entry>('/api/entries', entry, { headers: { 'Idempotency-Key': key } });
  }
}
