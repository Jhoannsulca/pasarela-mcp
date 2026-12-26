import { HttpErrorResponse, HttpInterceptorFn } from '@angular/common/http';
import { inject } from '@angular/core';
import { catchError, throwError } from 'rxjs';
import { PASARELA_API, PASARELA_IDENTITY } from './identity';

/** Agrega el token solo a las llamadas de la pasarela, para no enviarlo a otros destinos. */
export const pasarelaInterceptor: HttpInterceptorFn = (request, next) => {
  if (!request.url.startsWith(inject(PASARELA_API) + '/')) return next(request);
  const identity = inject(PASARELA_IDENTITY);
  const token = identity.token();
  return next(token ? request.clone({ setHeaders: { Authorization: `Bearer ${token}` } }) : request).pipe(
    catchError((error: HttpErrorResponse) => {
      if (error.status === 401) identity.expired();
      return throwError(() => error);
    }),
  );
};
