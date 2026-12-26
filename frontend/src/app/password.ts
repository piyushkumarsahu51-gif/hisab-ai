import { Component, inject, output, signal } from '@angular/core';
import { Api } from './api';

@Component({
  selector: 'app-password',
  template: `
    <form (submit)="submit($event)" novalidate>
      <h2>Change password</h2>
      <label>Current password <input name="current" type="password" autocomplete="current-password" maxlength="72"></label>
      <label>New password <input name="next" type="password" autocomplete="new-password" maxlength="72"></label>
      @if (message()) { <p [class.bad]="!saved()" role="alert">{{ message() }}</p> }
      <button type="submit" class="primary" [disabled]="busy()">Change password</button>
      <button type="button" (click)="closed.emit()">Back</button>
    </form>
  `,
  styles: `
    form { display: grid; gap: 14px; max-width: 360px; margin: 0 auto; padding: 24px 20px; }
    h2 { margin: 0; font-size: 1.1rem; }
    label { display: grid; gap: 4px; font-size: .9rem; }
    input, button { font: inherit; font-size: 16px; padding: 11px 12px; border-radius: 8px; border: 1px solid #c9ced8; background: #fff; }
    button { cursor: pointer; }
    button:disabled { opacity: .5; }
    .primary { background: var(--cover); border-color: var(--cover); color: #fff; font-weight: 600; }
    p { margin: 0; font-weight: 600; color: var(--get); }
    p.bad { color: var(--give); }
  `,
})
export class Password {
  private api = inject(Api);
  closed = output<void>();
  busy = signal(false);
  saved = signal(false);
  message = signal('');

  private show(text: string, saved = false) {
    this.saved.set(saved);
    this.message.set(text);
  }

  submit(event: Event) {
    event.preventDefault();
    const form = event.target as HTMLFormElement;
    const data = new FormData(form);
    const current = String(data.get('current') ?? '');
    const next = String(data.get('next') ?? '');
    if (!current) return this.show('Enter your current password.');
    if (next.length < 8) return this.show('New password needs at least 8 characters.');

    this.busy.set(true);
    this.api.changePassword(current, next).subscribe({
      next: () => {
        this.busy.set(false);
        form.reset();
        this.show('Password changed.', true);
      },
      error: e => {
        if (e.status === 401) return location.reload();
        this.busy.set(false);
        this.show(e.status === 400 ? 'Current password is wrong.'
          : e.status === 429 ? 'Too many attempts. Try again later.'
          : 'Server is not responding. Try again.');
      },
    });
  }
}
