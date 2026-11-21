import { inject } from '@angular/core';
import { CanActivateFn, Router } from '@angular/router';
import { Role } from './auth.models';
import { AuthService } from './auth.service';

export const authGuard: CanActivateFn = (_route, state) => {
  const auth = inject(AuthService);
  if (auth.accessToken()) {
    return true;
  }
  return inject(Router).createUrlTree(['/login'], { queryParams: { returnUrl: state.url } });
};

export const guestGuard: CanActivateFn = () => {
  const auth = inject(AuthService);
  return auth.accessToken() ? inject(Router).createUrlTree(['/home']) : true;
};

export const roleGuard: CanActivateFn = (route, state) => {
  const auth = inject(AuthService);
  const roles = route.data['roles'] as Role[] | undefined;
  if (auth.hasAnyRole(roles)) {
    return true;
  }
  return inject(Router).createUrlTree(['/forbidden'], { queryParams: { from: state.url } });
};
