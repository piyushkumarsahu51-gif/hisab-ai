import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';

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
