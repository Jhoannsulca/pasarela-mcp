# Evaluar otro sistema

Guía para analizar la calidad y la seguridad de una intranet, una aplicación móvil, una banca web o una página pública.

## Reglas que no se negocian

1. **Sin autorización firmada no se prueba nada.** Usa la [plantilla](autorizacion.md). Trabajar en la organización no equivale a tener permiso.
2. **Ambiente de pruebas con datos ficticios.** Producción solo se mira de forma pasiva, salvo que la autorización diga otra cosa.
3. **Los terceros autorizan aparte:** nube, proveedor de la aplicación, pasarela de pagos.
4. **Los resultados son confidenciales.** Van en un repositorio privado de la organización, nunca en este, que es público. Tampoco se pegan en una IA externa sin permiso.
5. **Si aparece un dato real o un riesgo grave, detente** y avisa al contacto de la autorización.

## Pasos

| Paso | Qué haces | Qué entregas |
|---|---|---|
| 1. Autorización | Acordar alcance, fechas, contactos y límites | Documento firmado |
| 2. Inventario | Anotar direcciones, versiones, roles, datos que maneja y dueño | Ficha del sistema |
| 3. Calidad | Probar los flujos principales, errores, accesibilidad y celulares | Casos y resultados |
| 4. Revisión automática | Código, dependencias y revisión pasiva | Hallazgos por confirmar |
| 5. Revisión a mano | Permisos entre usuarios, sesión, montos y flujos | Hallazgos con evidencia |
| 6. Informe | Ordenar por riesgo y proponer la corrección | [Informe](informe.md) |
| 7. Nueva prueba | Confirmar cada corrección | Informe actualizado |

Empieza por el sistema de menor riesgo que tenga ambiente de pruebas. Deja la banca web y la aplicación de clientes para cuando el método ya esté probado.

## Qué mirar según el tipo

| Tipo | Referencia | Lo más importante |
|---|---|---|
| Intranet | [OWASP ASVS](https://owasp.org/www-project-asvs/), nivel 2 | Que cada rol vea solo lo suyo, archivos privados, cierre de sesión, cuentas de personas que ya no trabajan |
| Aplicación móvil para colaboradores | [OWASP MAS](https://owasp.org/mas) (MASVS y MASTG) | Datos guardados en el teléfono, permisos que pide, sesión en un equipo perdido |
| Aplicación móvil para clientes | OWASP MAS y ASVS para su API | Lo anterior, más operaciones, segundo factor y que la API no confíe en la aplicación |
| Banca web | ASVS, nivel 3 | Cambiar el número de cuenta de la solicitud, repetir una operación, límites, segundo factor y registro |
| Página pública | ASVS, nivel 1 | Gestor de contenidos y complementos al día, formularios, HTTPS y cabeceras |

Prueba también la API directamente, no solo la pantalla. Si varias aplicaciones comparten una API, una falla ahí las afecta a todas.

La banca web y la aplicación de clientes necesitan además una prueba de penetración independiente. Este laboratorio ayuda a llegar mejor preparado, no la reemplaza. Confirma con Riesgos y Cumplimiento qué exige la SBS a tu organización.

## Qué se reutiliza de este laboratorio

| Pieza | Para otro sistema |
|---|---|
| `revision-pasiva` | Sirve tal cual, con `OBJETIVO` y `AUTORIZACION` |
| `codigo` | Cambia la carpeta montada en `compose.yml` y quita las reglas propias de la pasarela |
| `dependencias` | Cambia las imágenes de `revisar.sh`. Funciona con Java, Angular y Flutter (`pubspec.lock`) |
| `web` | Reutiliza la configuración y la prueba de accesibilidad. Los flujos se escriben de nuevo |
| `ataque` | Está fijo en la demostración a propósito. Copia el plan a un repositorio privado y cámbialo cuando exista la autorización |
