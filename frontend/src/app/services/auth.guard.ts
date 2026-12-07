import { ActivatedRouteSnapshot, CanActivateFn, Router, RouterStateSnapshot, UrlTree } from '@angular/router';
import { inject } from '@angular/core';
import { AuthGuardData, createAuthGuard } from 'keycloak-angular';

/** Non connecte : login Keycloak. Connecte sans le role de data.role : page "acces refuse". */
const isAccessAllowed = async (route: ActivatedRouteSnapshot, state: RouterStateSnapshot,
                               { authenticated, grantedRoles, keycloak }: AuthGuardData): Promise<boolean | UrlTree> => {
  if (!authenticated) {
    await keycloak.login({ redirectUri: window.location.origin + state.url });
    return false;
  }
  const role = route.data['role'] as string | undefined;
  return !role || grantedRoles.realmRoles.includes(role) ? true : inject(Router).parseUrl('/forbidden');
};

export const authGuard = createAuthGuard<CanActivateFn>(isAccessAllowed);
