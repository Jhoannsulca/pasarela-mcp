# Manual del laboratorio de calidad y seguridad

Pone a prueba la pasarela como lo haría una persona y como lo haría un atacante. Todo corre en tu computadora con herramientas gratuitas. GitHub repite las mismas pruebas en cada cambio y todos los lunes.

| Prueba | Herramienta | Qué responde |
|---|---|---|
| `web` | Playwright y axe | ¿Funciona el panel, respeta los permisos y es accesible? |
| `codigo` | Semgrep | ¿Hay errores de seguridad en el código? |
| `dependencias` | Trivy | ¿Alguna librería, imagen o configuración tiene fallas conocidas? |
| `ataque` | OWASP ZAP | ¿Resiste ataques reales mientras funciona? |

## Antes de empezar

1. Abre Docker Desktop.
2. En PowerShell, dentro de la carpeta del proyecto, enciende la demostración: `docker compose up -d --build --wait`

Las herramientas ocupan unos 9 GB en disco y se descargan una sola vez. Reserva al menos 12 GB libres.

## Ejecutar

Los comandos son iguales en Windows, Linux y macOS. Ejecútalos uno por uno, desde la raíz del proyecto:

```powershell
docker compose -f calidad/compose.yml run --rm web
docker compose -f calidad/compose.yml run --rm codigo
docker compose -f calidad/compose.yml run --rm dependencias
docker compose -f calidad/compose.yml run --rm ataque
docker compose -f calidad/compose.yml run --rm resumen
```

`codigo` y `dependencias` necesitan internet para descargar reglas y listas de fallas. Ninguna prueba sube tu código.

El ataque y las pruebas dejan tickets y eventos de más. Para volver a los datos iniciales: `docker compose down -v` y enciende otra vez.

## Leer los resultados

Quedan en `calidad/informes/`, que no se sube a GitHub:

| Archivo | Contenido |
|---|---|
| `resumen.md` | Una tabla con todo. Empieza por aquí |
| `web/index.html` | Cada prueba, con captura y grabación si falló |
| `ataque.html` | Cada hallazgo de ZAP y cómo corregirlo |
| `dependencias-*.json`, `codigo.json` | El detalle completo |

En GitHub: pestaña **Actions**, **Calidad y seguridad**, y elige una ejecución. El resumen está en esa página y los informes al final, en **Artifacts**.

## Qué hacer si algo falla

- **Web.** Abre `web/index.html` y mira la captura. Decide si se rompió la aplicación o si cambió a propósito y toca actualizar la prueba.
- **Código.** Ve a la línea indicada. Corrige la causa. Si es una falsa alarma, escribe encima `// nosemgrep: nombre-de-la-regla` y el motivo.
- **Dependencias.** Sube la versión a la que indica **Corrección**. Si no se puede todavía, comprueba si la falla afecta a este proyecto. Solo entonces agrégala a [`aceptadas.yaml`](seguridad/trivy/aceptadas.yaml) con motivo y fecha de vencimiento.
- **Ataque.** Falla con riesgo alto. Repite a mano la solicitud del informe, corrige y agrega una prueba para que no vuelva.

Un resultado limpio no demuestra que un sistema sea seguro. Las herramientas no entienden el negocio: revisa a mano los permisos, los montos y los flujos.

## Qué encontró (27/12/2026)

| Hallazgo | Encontrado con | Estado |
|---|---|---|
| Un carácter nulo en una consulta hacía que el intento rechazado **no quedara en la auditoría**. No entregaba datos | ZAP y revisión a mano | Corregido, con prueba |
| Consultar a un socio de otra agencia se registraba como ERROR y no como DENEGADA, así que auditoría no lo veía al buscar rechazos | Playwright | Corregido, con prueba |
| Un filtro de auditoría con ese carácter respondía error 500 | ZAP | Corregido, con prueba |
| El asistente respondía "pasarela caída" (502) ante una solicitud mal formada | ZAP | Corregido, con prueba |
| Tomcat, el controlador de PostgreSQL y Jackson con fallas conocidas | Trivy | Actualizados |
| Paquetes del sistema desactualizados en las imágenes, y el panel corría como `root` | Trivy | Corregido |
| La política de contenido permitía estilos incrustados y no limitaba formularios | ZAP | Corregido |
| Las acciones de GitHub se usaban por etiqueta, que su autor puede cambiar | Semgrep | Fijadas a una versión exacta |
| El panel reenviaba a la pasarela el nombre de servidor que escribe el visitante | Semgrep | Corregido |
| La respuesta técnica del chat no se podía recorrer con el teclado | axe | Corregido |
| Un mensaje MCP mal formado, del protocolo anterior y con sesión válida, devolvía la traza interna del código. No exponía datos | Comparación de respuestas al migrar | Corregido, con prueba |
| Spring Boot 3.5 y Angular 17 ya no recibían parches abiertos, con 20 fallas aceptadas por un tiempo | Trivy | Corregido al migrar a Spring Boot 4.2 y Angular 22. La lista de aceptadas quedó vacía |

ZAP también informa con riesgo medio que `/actuator/health` es público. Es a propósito: Docker lo usa y solo responde si el servicio está vivo.

## Cómo está hecho

| Carpeta | Contenido |
|---|---|
| `web/pruebas` | Pruebas de la web. `apoyo.ts` tiene las acciones comunes |
| `seguridad/semgrep` | Reglas propias, con ejemplos que comprueban que funcionan |
| `seguridad/trivy` | Revisión de dependencias y fallas aceptadas |
| `seguridad/zap` | Plan de ataque. El destino está fijo en la demostración |
| `metodologia` | Cómo evaluar otro sistema |

Límites: no hay pruebas de carga todavía. ZAP no ataca los cambios de políticas ni la decisión de aprobaciones, que se cubren con pruebas. El límite de uso por persona también frena a ZAP en el chat, así que no agota esa parte.

## Evaluar otro sistema

Lee primero [Evaluar otro sistema](metodologia/evaluar-otro-sistema.md). Exige una autorización firmada, incluso si trabajas en la organización dueña.

`revision-pasiva` navega un sitio y mira sus respuestas sin atacarlo. En PowerShell:

```powershell
$env:OBJETIVO = "https://pruebas.ejemplo.pe"
$env:AUTORIZACION = "AUT-001 del 15/01/2027"
docker compose -f calidad/compose.yml run --rm revision-pasiva
```
