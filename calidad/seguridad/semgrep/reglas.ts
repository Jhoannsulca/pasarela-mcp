// Ejemplos para probar las reglas. No forman parte de la aplicación.
function sesion(token: string, limpiador: any, caja: HTMLElement) {
  // ruleid: token-guardado-en-el-navegador
  localStorage.setItem('token', token);
  // ruleid: html-sin-limpiar
  caja.innerHTML = token;
  // ruleid: html-sin-limpiar
  limpiador.bypassSecurityTrustHtml(token);
  // ok: html-sin-limpiar
  caja.textContent = token;
}
