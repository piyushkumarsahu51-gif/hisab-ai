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
  date = signal('');
  sentence = signal('');
  thinking = signal(false);
  warnings = signal<string[]>([]);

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
  edit(field: 'mode' | 'partyId' | 'amount' | 'note' | 'date', value: string) {
    this[field].set(value);
    this.key = crypto.randomUUID();
  }

  changeType(code: string) {
    this.typeCode.set(code);
    this.edit('mode', '');
  }

  /** Fills the form from a sentence. The user still has to press Save. */
  ask() {
    const text = this.sentence().trim();
    if (!text || this.thinking()) return;
    this.thinking.set(true);
    this.message.set('');
    this.warnings.set([]);
    this.api.parse(text).subscribe({
      next: p => {
        this.thinking.set(false);
        if (p.answer) {
          this.message.set(p.answer);
          return;
        }
        if (p.intent !== 'ENTRY' || !this.types.some(t => t.code === p.entryType)) {
          this.message.set('I did not understand that. Try another way.');
          return;
        }
        this.changeType(p.entryType!);
        const modes: string[] = this.type().modes;
        this.edit('mode', p.paymentMode && modes.includes(p.paymentMode) ? p.paymentMode : '');
        this.edit('partyId', p.partyId ?? '');
        this.newParty.set(p.newPartyName ?? '');
        this.edit('amount', p.amount == null ? '' : String(p.amount));
        this.edit('date', p.entryDate);
        this.edit('note', text);
        this.warnings.set(p.warnings);
        this.message.set('Check the details, then press Save entry.');
      },
      error: () => {
        this.thinking.set(false);
        this.message.set('AI is not available. You can fill the form yourself.');
      },
    });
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
      : this.newParty().trim() && !this.partyId() ? 'Press Add, or clear the new party name.'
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
      entryDate: this.date() || null,
    }, this.key).subscribe({
      next: () => {
        this.saving.set(false);
        this.edit('amount', '');
        this.edit('note', '');
        this.edit('date', '');
        this.sentence.set('');
        this.warnings.set([]);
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
