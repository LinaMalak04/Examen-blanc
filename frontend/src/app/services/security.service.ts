import { effect, inject, Injectable, signal } from '@angular/core';
import Keycloak from 'keycloak-js';
import { KEYCLOAK_EVENT_SIGNAL, KeycloakEventType } from 'keycloak-angular';

@Injectable({ providedIn: 'root' })
export class SecurityService {
  private readonly keycloak = inject(Keycloak);
  private readonly events = inject(KEYCLOAK_EVENT_SIGNAL);
  readonly username = signal<string | null>(null);
  readonly fullName = signal<string>('');
  readonly roles = signal<string[]>([]);

  constructor() {
    this.sync();
    effect(() => {
      const type = this.events().type;
      if ([KeycloakEventType.Ready, KeycloakEventType.AuthSuccess, KeycloakEventType.AuthRefreshSuccess,
           KeycloakEventType.AuthLogout].includes(type)) this.sync();
    });
  }

  private sync(): void {
    const t = this.keycloak.tokenParsed as Record<string, any> | undefined;
    this.username.set(this.keycloak.authenticated && t ? t['preferred_username'] : null);
    this.fullName.set(t?.['name'] ?? '');
    this.roles.set((t?.['realm_access']?.roles ?? []).filter((r: string) => r === 'USER' || r === 'ADMIN'));
  }

  isAdmin(): boolean {
    return this.roles().includes('ADMIN');
  }

  login(): void {
    this.keycloak.login({ redirectUri: window.location.href });
  }

  logout(): void {
    this.keycloak.logout({ redirectUri: window.location.origin });
  }
}
