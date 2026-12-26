# Controles y normas

> Este documento relaciona controles técnicos con normas. No es una opinión legal ni declara cumplimiento. Legal y Cumplimiento deben validarlo.

## Qué norma aplica

| Norma | ¿Aplica a una COOPAC? | Uso en este proyecto |
|---|---|---|
| **Ley 26702, secreto bancario** | Sí. La [Ley 30822](https://busquedas.elperuano.pe/dispositivo/NL/1671756-1), disposición vigesimocuarta, numeral 1, literal p, extiende esas reglas a las COOPAC | Requisito |
| **[Ley 29733](https://www.gob.pe/institucion/anpd/normas-legales/6554453-16-2024-jus) y su reglamento, D. S. 016-2024-JUS** | Sí, como a toda entidad que trata datos personales | Requisito |
| **[Resolución SBS 02292-2026](https://busquedas.elperuano.pe/dispositivo/NL/2555604-1)** | Sí. Es específica para COOPAC | Requisito del caso de riesgo |
| **[Resolución SBS 504-2021](https://busquedas.elperuano.pe/dispositivo/NL/1929393-1)** | **Por confirmar.** Su artículo 1 no menciona a las COOPAC entre las empresas obligadas | Referencia de buenas prácticas |

El punto de la 504-2021 es importante: citarla como obligación directa sin confirmarlo podría ser un error. Cumplimiento debe revisar si otra norma la extiende a la cooperativa.

## Resolución SBS 504-2021, como referencia

| Tema | Artículo | Control de la pasarela | Evidencia | Pendiente de la COOPAC |
|---|---|---|---|---|
| Mínimo privilegio, necesidad de conocer y segregación de funciones | 12, num. 2, lit. b | RBAC, ABAC por agencia, tres cuentas de base y roles separados | `gw.tool_grant`, `01-roles.sh` | Revisar los accesos de forma periódica |
| Ambientes separados | 12, num. 3, lit. c | Datos y tokens simulados solo con el perfil `demo` | `application-demo.yml` | Crear los ambientes |
| Pruebas antes del pase | 12, num. 5, lit. e | Pruebas automáticas de seguridad | `backend/src/test` | Prueba de penetración |
| Monitoreo y evidencia de incidentes | 12, num. 6, lit. c y g | Auditoría encadenada con identificador de traza | `audit.event` | Enviar al SIEM y definir la respuesta |
| Cifrado en tránsito y en reposo | 12, num. 8, lit. a | La pasarela queda detrás de un proxy con TLS | [Despliegue](05-despliegue-on-premise.md) | Certificados y cifrado de disco |
| Llaves | 12, num. 8, lit. b | Secretos por variables; firma en el proveedor de identidad | `.env.example` | Bóveda y rotación |
| Autenticación | 17 | JWT de la intranet o de un proveedor OIDC, con firma asimétrica | `IdentityConfig` | MFA |
| APIs | 21 | Control de acceso, contrato documentado y validación estricta | [Contrato](04-contrato-herramientas.md) | Autenticación mutua si hay terceros |
| Terceros y nube | 22 a 25 | Despliegue local; el modelo es intercambiable | | Evaluar al proveedor del modelo |

## Secreto bancario y uso de un modelo externo

Este es el punto que más puede frenar un uso real.

La pasarela oculta DNI, cuentas, celular, correo y nombre. Aun así, devuelve importes, ingresos y un código de socio. La cooperativa puede volver a identificar a la persona con ese código, así que sigue siendo información protegida.

Antes de conectar datos reales, hay que decidir una de estas opciones con Legal y Cumplimiento:

1. **Modelo local.** Los datos no salen de la infraestructura. Es la opción más conservadora.
2. **Modelo en nube con contrato.** Requiere evaluar al proveedor, la ubicación de los datos, la retención, el uso para entrenamiento y la base legal.
3. **Solo datos ficticios.** Es el estado actual.

## Protección de datos personales

| Tema | Artículo del reglamento | Control | Pendiente |
|---|---|---|---|
| Control de acceso, monitoreo y trazabilidad | 46 | JWT, permisos y auditoría | Revisión periódica |
| Conservar registros al menos 2 años | 46.3 | La auditoría no se borra | Política de archivo |
| Documento de seguridad | 47 | Esta carpeta sirve de insumo | Aprobarlo y mantenerlo |
| Notificar incidentes en 48 horas | 34 | La traza ayuda a delimitar el alcance | Procedimiento y responsables |
| Encargo de tratamiento | 31 y 32 | | Contrato con el proveedor del modelo |

## Resolución SBS 02292-2026

| Tema | Artículo | Control |
|---|---|---|
| Deuda total, cónyuge y factor de 20 % | 6.1, num. 1 | `riesgo_resumen_deuda` |
| Ingreso neto sin restar cuotas | 6.1, num. 2 | `riesgo_capacidad_pago` |
| Número de entidades | 6.1, num. 3 | Regla `MAX_ENTIDADES` |
| No otorgar crédito sobre el límite | 6.2 | Regla `RATIO_MAXIMO`; decide el analista |
| Monitoreo y alertas | 7, lit. b y d | Estados `ALERTA` y `SOBREENDEUDADO` |

La norma **no fija** un ratio máximo ni un número de entidades. Los valores incluidos son ilustrativos. Los propone la Unidad de Riesgos y los aprueba el Consejo de Administración.
