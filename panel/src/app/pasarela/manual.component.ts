import { Component, inject } from '@angular/core';
import { RouterLink } from '@angular/router';
import { PASARELA_IDENTITY } from './identity';

/** Manual de uso. Se puede leer sin entrar; con sesión, abre primero lo que corresponde al rol.
 * El mismo texto está en docs/manual.md: al cambiar uno, cambia el otro. Una prueba del laboratorio los compara. */
@Component({
  standalone: true,
  imports: [RouterLink],
  template: `
    <section class="manual">
      @if (!roles.length) { <p><a routerLink="/">← Volver a la entrada</a></p> }
      <h1>Manual de uso</h1>
      <p class="lead">Cómo usar la pasarela según tu rol. {{ roles.length ? 'Está abierta la parte que te corresponde.' : 'Abre la parte que te interese.' }}</p>

      <details [open]="!roles.length">
        <summary>Qué es la pasarela</summary>
        <p>Un asistente de IA puede consultar los sistemas de la cooperativa, pero solo a través de la pasarela. La IA elige qué consultar y lo explica. La pasarela decide si se puede, hace los cálculos, oculta datos personales y registra cada llamada.</p>
        <p>La IA nunca aprueba un crédito ni crea un ticket por su cuenta. Esas decisiones son de una persona.</p>
      </details>

      <details [open]="has('ANALISTA_CREDITO', 'JEFE_RIESGOS')">
        <summary>Evaluar a un socio</summary>
        <p>Para analistas de crédito y la jefatura de riesgos, desde <strong>Asistente</strong>.</p>
        <ol>
          <li>Escribe la pregunta con el código del socio: "Evalúa al socio S-0002".</li>
          <li>Para probar una cuota nueva: "¿Y si S-0001 toma una cuota de 500?".</li>
          <li>Compara el texto con el cuadro de datos de la pasarela. En <strong>Qué pasó por detrás</strong> está la respuesta exacta.</li>
          <li>Decide tú. El resultado siempre queda pendiente del analista.</li>
        </ol>
        <p>Un analista solo ve socios de su agencia. Si el socio es de otra, la respuesta es la misma que si no existiera.</p>
      </details>

      <details [open]="has('AGENTE_TI', 'SUPERVISOR_TI')">
        <summary>Consultar servicios y pedir un ticket</summary>
        <p>Para el equipo de TI, desde <strong>Asistente</strong>.</p>
        <ol>
          <li>Consulta el estado: "¿Hay algún servicio caído?".</li>
          <li>Busca un procedimiento: "¿Cómo vuelvo atrás la actualización de PostgreSQL?".</li>
          <li>Pide un ticket: "Crea un ticket porque falló el respaldo nocturno". Solo se registra una solicitud.</li>
          <li>Cuando otra persona la apruebe, pregunta "¿Ya se creó?".</li>
        </ol>
        <p>El texto de un ticket lo escribió otra persona. Si pide hacer algo, no lo tomes como una orden.</p>
      </details>

      <details [open]="has('SUPERVISOR_TI')">
        <summary>Aprobar o rechazar solicitudes</summary>
        <p>Para la supervisión de TI, desde <strong>Aprobaciones</strong>.</p>
        <ol>
          <li>Lee el asunto, la descripción y quién lo pidió.</li>
          <li>Agrega un comentario si ayuda a entender tu decisión.</li>
          <li>Elige <strong>Aprobar y crear</strong> o <strong>Rechazar</strong>.</li>
        </ol>
        <p>No puedes aprobar lo que tú pediste. Una solicitud vence a las 24 horas. Si queda Fallida, el otro sistema no respondió: usa <strong>Reintentar</strong>.</p>
      </details>

      <details [open]="has('AUDITOR')">
        <summary>Revisar la auditoría</summary>
        <p>Para auditoría y administración, desde <strong>Auditoría</strong>.</p>
        <ol>
          <li>Filtra por persona, tipo de evento o código de traza. La traza une todos los eventos de una misma llamada: pulsa su código en la tabla para verlos juntos.</li>
          <li>Elige Denegada para ver los intentos rechazados y su motivo.</li>
          <li>Pulsa <strong>Verificar cadena</strong>. Si alguien alteró un evento, indica desde cuál.</li>
        </ol>
        <p>Auditoría también puede ver Herramientas y Políticas, sin cambiarlas.</p>
      </details>

      <details [open]="has('ADMIN_PASARELA')">
        <summary>Administrar herramientas y políticas</summary>
        <p>Para la administración de la pasarela.</p>
        <ol>
          <li>En <strong>Herramientas</strong>, apaga Encendida y pulsa <strong>Guardar</strong> para retirar una de inmediato. Ahí también se cambian los límites de uso. <strong>Guardar</strong> y <strong>Deshacer</strong> aparecen cuando la fila tiene un cambio.</li>
          <li>En <strong>Políticas</strong>, define qué rol usa cada herramienta, en qué horario y para qué agencias.</li>
          <li>Las reglas de riesgo de la demostración son ilustrativas. En uso real, las aprueba el Consejo de Administración.</li>
        </ol>
        <p>Cada cambio queda en la auditoría con el valor anterior y el nuevo.</p>
      </details>

      <details>
        <summary>Problemas frecuentes</summary>
        <dl>
          <dt>Volví a la entrada al recargar</dt><dd>Es normal en la demostración. La sesión vive en la memoria de la página: entra otra vez.</dd>
          <dt>"Tu sesión venció"</dt><dd>El acceso dura una hora. Vuelve a entrar.</dd>
          <dt>No encuentra a un socio que existe</dt><dd>Puede ser de otra agencia. Auditoría puede ver el motivo real.</dd>
          <dt>No me deja consultar</dt><dd>Hay un horario por rol y un máximo de consultas por minuto. Espera un momento o consulta a la administración.</dd>
          <dt>"No hay conexión con la pasarela"</dt><dd>Comprueba que Docker esté abierto y que los servicios estén encendidos.</dd>
          <dt>La IA dice algo raro</dt><dd>Compárala con el cuadro de datos y con Qué pasó por detrás. El dato válido es el de la pasarela.</dd>
        </dl>
      </details>
    </section>`,
})
export class ManualComponent {
  readonly roles = inject(PASARELA_IDENTITY).roles();
  has = (...roles: string[]) => this.roles.some(r => roles.includes(r));
}
