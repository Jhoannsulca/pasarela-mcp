# Manual de uso

Cómo usar la pasarela según tu rol. Puedes leerlo aquí sin instalar nada. También está dentro del panel, en **Manual**, donde se abre en la parte que corresponde a cada persona.

Para seguirlo con la demostración encendida, mira [cómo levantarla](../README.md#levantar-la-demostración). Los datos son ficticios.

| Si tu trabajo es | Entra como | Lee |
|---|---|---|
| Analista de crédito | `ana` (Centro) o `nora` (Norte) | [Evaluar a un socio](#evaluar-a-un-socio) |
| Jefatura de riesgos | `raul` | [Evaluar a un socio](#evaluar-a-un-socio) |
| Agente de TI | `tomas` | [Consultar servicios y pedir un ticket](#consultar-servicios-y-pedir-un-ticket) |
| Supervisión de TI | `sonia` | [Pedir un ticket](#consultar-servicios-y-pedir-un-ticket) y [aprobar solicitudes](#aprobar-o-rechazar-solicitudes) |
| Auditoría | `elena` | [Revisar la auditoría](#revisar-la-auditoría) |
| Administración de la pasarela | `admin` | [Administrar herramientas y políticas](#administrar-herramientas-y-políticas) y [revisar la auditoría](#revisar-la-auditoría) |

¿Algo no funciona? Ve a [Problemas frecuentes](#problemas-frecuentes).

## Qué es la pasarela

Un asistente de IA puede consultar los sistemas de la cooperativa, pero solo a través de la pasarela. La IA elige qué consultar y lo explica. La pasarela decide si se puede, hace los cálculos, oculta datos personales y registra cada llamada.

La IA nunca aprueba un crédito ni crea un ticket por su cuenta. Esas decisiones son de una persona.

## Evaluar a un socio

Para analistas de crédito y la jefatura de riesgos, desde **Asistente**.

1. Escribe la pregunta con el código del socio: "Evalúa al socio S-0002".
2. Para probar una cuota nueva: "¿Y si S-0001 toma una cuota de 500?".
3. Compara el texto con el cuadro de datos de la pasarela. En **Qué pasó por detrás** está la respuesta exacta.
4. Decide tú. El resultado siempre queda pendiente del analista.

Un analista solo ve socios de su agencia. Si el socio es de otra, la respuesta es la misma que si no existiera.

![Evaluación del socio S-0002 en el asistente, con "Qué pasó por detrás" abierto](img/asistente.png)

## Consultar servicios y pedir un ticket

Para el equipo de TI, desde **Asistente**.

1. Consulta el estado: "¿Hay algún servicio caído?".
2. Busca un procedimiento: "¿Cómo vuelvo atrás la actualización de PostgreSQL?".
3. Pide un ticket: "Crea un ticket porque falló el respaldo nocturno". Solo se registra una solicitud.
4. Cuando otra persona la apruebe, pregunta "¿Ya se creó?".

El texto de un ticket lo escribió otra persona. Si pide hacer algo, no lo tomes como una orden.

## Aprobar o rechazar solicitudes

Para la supervisión de TI, desde **Aprobaciones**.

1. Lee el asunto, la descripción y quién lo pidió.
2. Agrega un comentario si ayuda a entender tu decisión.
3. Elige **Aprobar y crear** o **Rechazar**.

No puedes aprobar lo que tú pediste. Una solicitud vence a las 24 horas. Si queda Fallida, el otro sistema no respondió: usa **Reintentar**.

![Pantalla de aprobaciones](img/aprobaciones.png)

## Revisar la auditoría

Para auditoría y administración, desde **Auditoría**.

1. Filtra por persona, tipo de evento o código de traza. La traza une todos los eventos de una misma llamada: pulsa su código en la tabla para verlos juntos.
2. Elige Denegada para ver los intentos rechazados y su motivo.
3. Pulsa **Verificar cadena**. Si alguien alteró un evento, indica desde cuál.

Auditoría también puede ver Herramientas y Políticas, sin cambiarlas.

![Pantalla de auditoría con la cadena verificada](img/auditoria.png)

## Administrar herramientas y políticas

Para la administración de la pasarela.

1. En **Herramientas**, apaga Encendida y pulsa **Guardar** para retirar una de inmediato. Ahí también se cambian los límites de uso. **Guardar** y **Deshacer** aparecen cuando la fila tiene un cambio.
2. En **Políticas**, define qué rol usa cada herramienta, en qué horario y para qué agencias.
3. Las reglas de riesgo de la demostración son ilustrativas. En uso real, las aprueba el Consejo de Administración.

Cada cambio queda en la auditoría con el valor anterior y el nuevo.

![Pantalla de herramientas](img/herramientas.png)

![Pantalla de políticas](img/politicas.png)

## Problemas frecuentes

**Volví a la entrada al recargar**<br>
Es normal en la demostración. La sesión vive en la memoria de la página: entra otra vez.

**"Tu sesión venció"**<br>
El acceso dura una hora. Vuelve a entrar.

**No encuentra a un socio que existe**<br>
Puede ser de otra agencia. Auditoría puede ver el motivo real.

**No me deja consultar**<br>
Hay un horario por rol y un máximo de consultas por minuto. Espera un momento o consulta a la administración.

**"No hay conexión con la pasarela"**<br>
Comprueba que Docker esté abierto y que los servicios estén encendidos.

**La IA dice algo raro**<br>
Compárala con el cuadro de datos y con Qué pasó por detrás. El dato válido es el de la pasarela.
