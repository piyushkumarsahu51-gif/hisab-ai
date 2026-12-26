import { Component, inject, output, signal } from '@angular/core';
import { Api, User } from './api';

@Component({
  selector: 'app-login',
  template: `
    <form (submit)="submit($event)" novalidate>
      <h1>Hisab AI <span lang="hi">हिसाब</span></h1>
      <h2>{{ creating() ? 'Create account' : 'Sign in' }}</h2>

      <label>Mobile number
        <input name="phone" inputmode="numeric" autocomplete="username" maxlength="10">
      </label>
      <label>Password
        <input name="password" type="password" maxlength="72"
               [autocomplete]="creating() ? 'new-password' : 'current-password'">
      </label>
      @if (creating()) {
        <label>Your name <input name="name" autocomplete="name" maxlength="80"></label>
        <label>Shop name <input name="businessName" maxlength="120"></label>
        <label>Invite code <input name="inviteCode" maxlength="100"></label>
      }

      @if (error()) { <p class="error" role="alert">{{ error() }}</p> }

      <button type="submit" class="primary" [disabled]="busy()">{{ creating() ? 'Create account' : 'Sign in' }}</button>
      <button type="button" class="link" (click)="creating.set(!creating()); error.set('')">
        {{ creating() ? 'I already have an account' : 'I have an invite code' }}
      </button>
    </form>
  `,
  styles: `
    form { display: grid; gap: 14px; max-width: 360px; margin: 0 auto; padding: 32px 20px; }
    h1 { margin: 0; color: var(--give); }
    h2 { margin: 0; font-size: 1.1rem; }
    .error { margin: 0; color: var(--give); font-weight: 600; }
    label { display: grid; gap: 4px; font-size: .9rem; }
    input, button { font: inherit; font-size: 16px; padding: 11px 12px; border-radius: 8px; border: 1px solid #c9ced8; background: #fff; }
    button { cursor: pointer; }
    button:disabled { opacity: .5; }
    .primary { background: var(--cover); border-color: var(--cover); color: #fff; font-weight: 600; }
    .link { border: 0; background: none; text-decoration: underline; }
  `,
})
export class Login {
  private api = inject(Api);
  done = output<User>();
  creating = signal(false);
  busy = signal(false);
  error = signal('');

  submit(event: Event) {
    event.preventDefault();
    const data = new FormData(event.target as HTMLFormElement);
    const value = (name: string) => String(data.get(name) ?? '').trim();
    const phone = value('phone');
    // Spaces can be part of a password, so it is not trimmed
    const password = String(data.get('password') ?? '');
    const details = { name: value('name'), businessName: value('businessName'), inviteCode: value('inviteCode') };

    if (!/^\d{10}$/.test(phone)) return this.error.set('Enter a 10 digit mobile number.');
    if (!password) return this.error.set('Enter your password.');
    if (this.creating()) {
      if (password.length < 8) return this.error.set('Password needs at least 8 characters.');
      if (!details.name || !details.businessName || !details.inviteCode) return this.error.set('Fill in every field.');
    }

    this.error.set('');
    this.busy.set(true);
    const request = this.creating()
      ? this.api.register({ phone, password, ...details })
      : this.api.login(phone, password);
    request.subscribe({
      next: user => this.done.emit(user),
      error: e => {
        this.busy.set(false);
        this.error.set(
          e.status === 401 ? 'Wrong mobile number or password.'
          : e.status === 403 ? (this.creating() ? 'Wrong invite code.' : 'Reload the page and try again.')
          : e.status === 409 ? 'This mobile number already has an account.'
          : e.status === 429 ? 'Too many attempts. Try again later.'
          : e.status === 400 ? 'Check the details and try again.'
          : 'Server is not responding. Try again.');
      },
    });
  }
}
