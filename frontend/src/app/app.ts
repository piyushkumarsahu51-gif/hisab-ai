import { Component, computed, inject, signal } from '@angular/core';
import { Api, Balance, Entry, Party } from './api';
import { ENTRY_TYPES } from './entry-types';

@Component({ selector: 'app-root', templateUrl: './app.html', styleUrl: './app.css' })
export class App {
  private api = inject(Api);
  readonly types = ENTRY_TYPES;
  readonly examples = [
    'Sahu Traders se 10000 ka maal udhaar aaya',
    'Sahu Traders ka kitna baaki hai?',
    'Is mahine kitni sale hui?',
  ];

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
  tab = signal<'chat' | 'add' | 'balances' | 'entries'>('chat');
  toGet = computed(() => this.balances().reduce((sum, b) => sum + Math.max(b.balance, 0), 0));
  toGive = computed(() => this.balances().reduce((sum, b) => sum + Math.max(-b.balance, 0), 0));
  date = signal('');
  sentence = signal('');
  thinking = signal(false);
  chat = signal<{ mine: boolean; text: string }[]>([]);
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

  private say(text: string, mine = false) {
    this.chat.update(list => [...list, { mine, text }]);
    // Keep the newest message in view
    setTimeout(() => document.querySelector('.chat')?.scrollTo({ top: 1e6 }));
  }

  private lastPartyId: string | null = null;

  /** Fills the form from a sentence. The user still has to press Save. */
  ask() {
    const text = this.sentence().trim();
    if (!text || this.thinking()) return;
    this.thinking.set(true);
    this.say(text, true);
    this.sentence.set('');
    this.message.set('');
    this.warnings.set([]);
    this.api.parse(text, this.lastPartyId).subscribe({
      next: p => {
        this.thinking.set(false);
        this.lastPartyId = p.partyId ?? this.lastPartyId;
        if (p.answer) {
          this.say(p.answer);
          return;
        }
        if (p.intent !== 'ENTRY' || !this.types.some(t => t.code === p.entryType)) {
          this.say('Samajh nahi aaya. Dusre tareeke se likhiye.');
          return;
        }
        this.changeType(p.entryType!);
        this.tab.set('add');
        const modes: string[] = this.type().modes;
        this.edit('mode', p.paymentMode && modes.includes(p.paymentMode) ? p.paymentMode : '');
        this.edit('partyId', p.partyId ?? '');
        this.newParty.set(p.newPartyName ?? '');
        this.edit('amount', p.amount == null ? '' : String(p.amount));
        this.edit('date', p.entryDate);
        this.edit('note', text);
        this.warnings.set(p.warnings);
        this.say('Entry form mein details check karke Save entry dabaiye.');
        this.message.set('Check the details, then press Save entry.');
      },
      error: () => {
        this.thinking.set(false);
        this.say('AI abhi available nahi hai. Aap form khud bhar sakte hain.');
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

  day(iso: string) {
    return new Date(iso + 'T00:00:00').toLocaleDateString('en-IN', { day: 'numeric', month: 'short', year: 'numeric' });
  }
  typeLabel(code: string) { return this.types.find(t => t.code === code)?.label ?? code; }
  partyName(id: string | null) { return this.parties().find(p => p.id === id)?.name ?? ''; }
  modeLabel(mode: string) { return mode === 'CREDIT' ? 'Udhaar' : mode; }
  rupees(n: number) {
    return new Intl.NumberFormat('en-IN', { style: 'currency', currency: 'INR' }).format(Math.abs(n));
  }
}
