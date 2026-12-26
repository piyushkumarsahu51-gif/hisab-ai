import { Component, computed, inject, signal } from '@angular/core';
import { Api, Balance, Entry, Party } from './api';
import { ENTRY_TYPES } from './entry-types';

@Component({ selector: 'app-root', templateUrl: './app.html', styleUrl: './app.css' })
export class App {
  private api = inject(Api);
  readonly types = ENTRY_TYPES;

  parties = signal<Party[]>([]);
  entries = signal<Entry[]>([]);
  balances = signal<Balance[]>([]);

  typeCode = signal('PURCHASE');
  mode = signal('');
  partyId = signal('');
  amount = signal('');
  note = signal('');
  newParty = signal('');
  message = signal('');
  saving = signal(false);

  type = computed(() => this.types.find(t => t.code === this.typeCode())!);

  // Same key when retrying the same entry, so it is never saved twice
  private key = crypto.randomUUID();

  constructor() { this.load(); }

  load() {
    const failed = () => this.message.set('Cannot reach the server.');
    this.api.parties().subscribe({ next: v => this.parties.set(v), error: failed });
    this.api.entries().subscribe({ next: v => this.entries.set(v), error: failed });
    this.api.balances().subscribe({ next: v => this.balances.set(v), error: failed });
  }

  /** Any change to the form makes it a new entry. */
  edit(field: 'mode' | 'partyId' | 'amount' | 'note', value: string) {
    this[field].set(value);
    this.key = crypto.randomUUID();
  }

  changeType(code: string) {
    this.typeCode.set(code);
    this.edit('mode', '');
  }

  addParty() {
    const name = this.newParty().trim();
    if (!name) return;
    this.api.addParty(name).subscribe({
      next: party => {
        this.newParty.set('');
        this.edit('partyId', party.id);
        this.load();
      },
      error: e => this.message.set(e.status === 409 ? 'This party already exists.' : 'Party not saved.'),
    });
  }

  save() {
    const type = this.type();
    const problem =
      !/^\d{1,12}(\.\d{1,2})?$/.test(this.amount()) || Number(this.amount()) <= 0 ? 'Enter a valid amount.'
      : type.modes.length && !this.mode() ? 'Choose how it was paid.'
      : (type.needsParty || this.mode() === 'CREDIT') && !this.partyId() ? 'Choose a party.'
      : '';
    if (problem) {
      this.message.set(problem);
      return;
    }
    this.saving.set(true);
    this.api.addEntry({
      entryType: type.code,
      paymentMode: this.mode() || null,
      partyId: this.partyId() || null,
      amount: this.amount(),
      description: this.note().trim() || null,
    }, this.key).subscribe({
      next: () => {
        this.saving.set(false);
        this.edit('amount', '');
        this.edit('note', '');
        this.message.set('Saved.');
        this.load();
      },
      error: () => {
        this.saving.set(false);
        this.message.set('Not saved. Try again.');
      },
    });
  }

  cancel(entry: Entry) {
    if (!confirm(`Cancel this entry of ${this.rupees(entry.amount)}?`)) return;
    this.api.cancel(entry.id).subscribe({
      next: () => this.load(),
      error: () => this.message.set('Could not cancel.'),
    });
  }

  typeLabel(code: string) { return this.types.find(t => t.code === code)?.label ?? code; }
  partyName(id: string | null) { return this.parties().find(p => p.id === id)?.name ?? ''; }
  modeLabel(mode: string) { return mode === 'CREDIT' ? 'Udhaar' : mode; }
  rupees(n: number) {
    return new Intl.NumberFormat('en-IN', { style: 'currency', currency: 'INR' }).format(Math.abs(n));
  }
}
