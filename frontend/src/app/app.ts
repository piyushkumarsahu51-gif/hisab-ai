import { Component, computed, inject, signal } from '@angular/core';
import { Api, Balance, Entry, Party, User } from './api';
import { ENTRY_TYPES } from './entry-types';
import { Login } from './login';
import { Password } from './password';

type Errors = Partial<Record<'amount' | 'mode' | 'partyId' | 'newParty' | 'date', string>>;

@Component({ selector: 'app-root', imports: [Login, Password], templateUrl: './app.html', styleUrl: './app.css' })
export class App {
  private api = inject(Api);
  readonly types = ENTRY_TYPES;
  readonly examples = [
    'Sahu Traders se 10000 ka maal udhaar aaya',
    'Sahu Traders ka kitna baaki hai?',
    'Is mahine kitni sale hui?',
  ];

  /** undefined while we are still asking the server */
  user = signal<User | null | undefined>(undefined);
  changingPassword = signal(false);
  // Speech recognition is built into the browser; not every browser has it
  private readonly Speech = (window as any).SpeechRecognition ?? (window as any).webkitSpeechRecognition;
  readonly canListen = !!this.Speech;
  listening = signal(false);
  voiceLang = signal<'hi-IN' | 'en-IN'>('hi-IN');
  voiceError = signal('');
  private recognition: any;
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
  errors = signal<Errors>({});
  failed = signal(false);
  offline = signal(false);
  readonly today = new Date().toLocaleDateString('en-CA');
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

  constructor() { this.start(); }

  start() {
    this.offline.set(false);
    this.api.me().subscribe({
      next: user => this.signedIn(user),
      error: e => {
        if (e.status === 401) this.user.set(null);
        else this.offline.set(true);
      },
    });
  }

  signedIn(user: User) {
    this.user.set(user);
    this.load();
  }

  logout() {
    // Reloading clears everything that belonged to this user from the screen
    this.api.logout().subscribe({ next: () => location.reload(), error: () => location.reload() });
  }

  load() {
    // 401 means the session ended: go back to the sign-in screen
    const failed = (e: { status: number }) => e.status === 401 ? location.reload() : this.offline.set(true);
    this.offline.set(false);
    this.api.parties().subscribe({ next: v => this.parties.set(v), error: failed });
    this.api.entries().subscribe({ next: v => this.entries.set(v), error: failed });
    this.api.balances().subscribe({ next: v => this.balances.set(v), error: failed });
  }

  /** Any change to the form makes it a new entry. */
  edit(field: 'mode' | 'partyId' | 'amount' | 'note' | 'date', value: string) {
    this[field].set(value);
    if (field !== 'note') this.errors.update(e => ({ ...e, [field]: undefined }));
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

  /** Puts the spoken words in the box. The user checks them and presses Send. */
  listen() {
    if (this.listening()) {
      this.listening.set(false);
      this.recognition.stop();
      return;
    }
    this.voiceError.set('');
    this.sentence.set('');
    this.listening.set(true);
    this.hear();
  }

  /**
   * The browser ends recognition after a short pause, so we start it again
   * until the user presses stop. Words heard earlier are kept.
   */
  private hear() {
    const before = this.sentence();
    const recognition = this.recognition = new this.Speech();
    recognition.lang = this.voiceLang();
    recognition.interimResults = true;
    recognition.onresult = (e: any) => {
      if (recognition !== this.recognition) return;
      const heard = Array.from(e.results, (r: any) => r[0].transcript).join('');
      const text = `${before} ${heard}`.trim();
      // The server accepts 300 characters
      this.sentence.set(text.slice(0, 300));
      if (text.length >= 300 && this.listening()) this.listen();
    };
    recognition.onerror = (e: any) => {
      // Silence is not a problem: onend starts listening again
      if (e.error === 'no-speech' || e.error === 'aborted') return;
      this.listening.set(false);
      this.voiceError.set(
        e.error === 'not-allowed' ? 'Allow the microphone for this site, then try again.'
        : e.error === 'network' ? 'Voice needs an internet connection.'
        : 'Voice did not work here. Please type instead.');
    };
    recognition.onend = () => {
      // Never leave the microphone on behind a hidden screen
      if (document.hidden) this.listening.set(false);
      if (recognition === this.recognition && this.listening()) this.hear();
    };
    recognition.start();
  }

  private stopListening() {
    if (!this.listening()) return;
    this.listening.set(false);
    this.recognition.abort();
  }

  /** Fills the form from a sentence. The user still has to press Save. */
  ask() {
    const text = this.sentence().trim();
    if (!text || this.thinking()) return;
    this.stopListening();
    this.voiceError.set('');
    this.thinking.set(true);
    this.say(text, true);
    this.sentence.set('');
    this.message.set('');
    this.warnings.set([]);
    this.errors.set({});
    this.message.set('');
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
        this.ok('Check the details, then press Save entry.');
      },
      error: e => {
        if (e.status === 401) return location.reload();
        this.thinking.set(false);
        this.say('AI abhi available nahi hai. Aap form khud bhar sakte hain.');
      },
    });
  }

  private ok(text: string) {
    this.failed.set(false);
    this.message.set(text);
  }

  private fail(text: string) {
    this.failed.set(true);
    this.message.set(text);
  }

  /** Says what went wrong in words the user can act on. */
  private reason(status: number) {
    return status === 0 || status >= 500 ? 'Server is not responding. Check that it is running, then try again.'
      : 'The server rejected these details. Check them and try again.';
  }

  addParty() {
    const name = this.newParty().trim();
    if (!name) {
      this.errors.update(e => ({ ...e, newParty: 'Type a party name first.' }));
      return;
    }
    this.api.addParty(name).subscribe({
      next: party => {
        this.newParty.set('');
        this.edit('partyId', party.id);
        this.errors.update(e => ({ ...e, newParty: undefined }));
        this.ok(`${party.name} added.`);
        this.load();
      },
      error: e => this.errors.update(x => ({
        ...x, newParty: e.status === 409 ? 'This party already exists. Choose it from the list.' : this.reason(e.status),
      })),
    });
  }

  /** Checks every field, so the user sees all problems at once. */
  private validate(): boolean {
    const type = this.type();
    const amount = this.amount().trim();
    const errors: Errors = {};
    if (!amount) errors.amount = 'Enter the amount.';
    else if (!/^\d{1,12}(\.\d{1,2})?$/.test(amount) || Number(amount) <= 0) {
      errors.amount = 'Use numbers only, above 0, with up to 2 decimals.';
    }
    if (type.modes.length && !this.mode()) errors.mode = 'Choose how it was paid.';
    if ((type.needsParty || this.mode() === 'CREDIT') && !this.partyId()) {
      errors.partyId = this.mode() === 'CREDIT' ? 'Udhaar needs a party.' : 'Choose a party.';
    }
    if (this.newParty().trim() && !this.partyId()) errors.newParty = 'Press Add party, or clear this name.';
    if (this.date() > this.today) errors.date = 'Date cannot be in the future.';
    this.errors.set(errors);
    return Object.keys(errors).length === 0;
  }

  save() {
    if (!this.validate()) {
      this.fail('Entry not saved. Fix the fields marked in red.');
      return;
    }
    const type = this.type();
    this.saving.set(true);
    this.api.addEntry({
      entryType: type.code,
      paymentMode: this.mode() || null,
      partyId: this.partyId() || null,
      amount: this.amount().trim(),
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
        this.ok('Entry saved.');
        this.load();
      },
      error: e => {
        if (e.status === 401) return location.reload();
        this.saving.set(false);
        this.fail('Entry not saved. ' + this.reason(e.status));
      },
    });
  }

  cancel(entry: Entry) {
    if (!confirm(`Cancel this entry of ${this.rupees(entry.amount)}?`)) return;
    this.api.cancel(entry.id).subscribe({
      next: () => this.load(),
      error: () => this.offline.set(true),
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
