# Pasarela MCP segura para cooperativas

[![Pruebas](https://github.com/Jhoannsulca/pasarela-mcp/actions/workflows/pruebas.yml/badge.svg)](https://github.com/Jhoannsulca/pasarela-mcp/actions/workflows/pruebas.yml)
[![Calidad y seguridad](https://github.com/Jhoannsulca/pasarela-mcp/actions/workflows/calidad.yml/badge.svg)](https://github.com/Jhoannsulca/pasarela-mcp/actions/workflows/calidad.yml)

Un asistente de IA puede consultar sistemas internos de una cooperativa de ahorro y crédito, pero solo a través de esta pasarela. El modelo elige la herramienta y explica el resultado. La pasarela autoriza, calcula, oculta datos personales y audita.

> Prototipo de portafolio. Los socios, tickets, servicios y runbooks son ficticios. No está conectado a ninguna cooperativa.

**[Leer el manual de uso](docs/manual.md)**, por rol y con capturas, sin instalar nada.

![Entrada de la demostración](docs/img/entrada.png)

![Aprobaciones en el panel](docs/img/aprobaciones.png)

## Qué resuelve

| Caso | Herramientas | Control principal |
|---|---|---|
| Riesgo de sobreendeudamiento | Resumen de deuda, capacidad de pago, ratio y reglas configurables | Solo lectura; la decisión queda siempre en `PENDIENTE_DEL_ANALISTA` |
| Mesa de servicios de TI | Runbooks, tickets y estado de servicios | Crear un ticket exige que otra persona lo apruebe en el panel |

Cada llamada pasa por: JWT, registro de herramientas, rol, horario, límite de uso, esquema de entrada, auditoría, agencia, redacción de PII y esquema de salida. No hay SQL libre en ningún punto.

## Levantar la demostración

Necesitas Docker con Compose v2.

En Windows, instala Docker Desktop, ábrelo y ejecuta esto en PowerShell, dentro de la carpeta del proyecto. En Linux y macOS los comandos son los mismos.

```bash
cp .env.example .env
docker compose up -d --build --wait
```

La primera vez descarga imágenes y dependencias, así que puede tardar varios minutos. Después abre http://localhost:4200.

Para apagar todo: `docker compose down`.

- Servidor MCP: http://localhost:8080/mcp
- Manual de uso: [en GitHub](docs/manual.md) o en http://localhost:4200/manual. En el panel, se abre en la parte que corresponde a cada rol.

| Persona | Rol | Dónde trabaja |
|---|---|---|
| `ana`, `nora` | Analista de crédito, agencias Centro y Norte | Asistente |
| `raul` | Jefatura de riesgos, todas las agencias | Asistente |
| `tomas` | Agente de TI | Asistente |
| `sonia` | Supervisión de TI | Asistente y aprobaciones |
| `elena` | Auditoría | Panel, solo lectura |
| `admin` | Administración de la pasarela | Panel |

Si ya habías levantado una versión anterior, ejecuta antes `docker compose down -v`. Borra los datos de la demostración y los vuelve a crear.

La demostración entrega tokens sin contraseña, por eso solo escucha en `127.0.0.1`.

## Probarla gratis desde el chat

El chat de ejemplo muestra cómo se usaría la pasarela dentro de una intranet. Debajo de cada respuesta, **Qué pasó por detrás** enseña qué herramienta se eligió, con qué datos y qué respondió la pasarela.

Al empezar, la IA del chat es **simulada**: usa reglas fijas, no cuesta nada y no necesita internet. Todo lo demás es el recorrido real, por MCP.

```text
Chat → asistente (IA simulada) → pasarela → sistemas simulados
```

![Chat de ejemplo](docs/img/asistente.png)

Recorrido de cinco minutos:

1. Entra como `ana` y elige "Evalúa al socio S-0002". Abre "Qué pasó por detrás".
2. Elige "Evalúa al socio S-0004". Es de otra agencia, así que la pasarela lo rechaza.
3. Elige "¿Qué tickets hay abiertos?". El rol de `ana` no tiene esa herramienta.
4. Sal y entra como `tomas`. Elige "Crea un ticket porque falló el respaldo nocturno". Solo se crea una solicitud.
5. Entra como `sonia`, apruébala en Aprobaciones, vuelve como `tomas` y pregunta "¿Ya se creó?".
6. Entra como `elena`. En Auditoría está todo lo que hiciste.

## IA real y gratis en tu computadora

El chat también puede usar una IA real con [Ollama](https://ollama.com/download). Es una aplicación aparte, fuera de Docker: se abre y se cierra como cualquier otra. No tiene costo y los datos no salen de tu computadora.

```text
Chat → asistente → Ollama (elige la herramienta y redacta)
           └─────→ pasarela (autoriza, calcula y audita)
```

1. Instala Ollama y ábrelo.
2. Descarga el modelo, una sola vez. Pesa unos 3.4 GB. En PowerShell: `ollama pull qwen3.5:4b`
3. En el chat, cambia **Quién responde** a "IA real en esta computadora (Ollama)".

El modelo ocupa entre 4 y 5 GB de memoria mientras se usa y se libera tras 10 minutos sin preguntas. Para liberarla antes: `ollama stop qwen3.5:4b`. Sin tarjeta gráfica, cada respuesta puede tardar un minuto o más. Si Ollama está cerrado, el chat lo avisa y puedes volver a la IA simulada.

Un modelo pequeño se equivoca a veces: puede elegir otra herramienta o resumir de más. Los permisos, los cálculos y la aprobación no dependen de él. Compara siempre su texto con **Qué pasó por detrás**.

Para usar otro modelo que admita herramientas, escribe en `.env` una línea como `OLLAMA_MODEL=qwen3.5:2b`, descárgalo y ejecuta `docker compose up -d`.

En Linux, Ollama solo escucha en la propia máquina. Para que Docker lo alcance, arráncalo con `OLLAMA_HOST` apuntando a la interfaz de Docker.

## Conectar un cliente con IA real

Esto necesita una cuenta de Claude Code y puede tener costo. Entra como `ana`; el token dura una hora.

En PowerShell:

```powershell
$TOKEN = (Invoke-RestMethod -Method Post "http://localhost:8080/demo/token?usuario=ana").access_token
claude mcp add --transport http pasarela http://localhost:8080/mcp --header "Authorization: Bearer $TOKEN"
```

En Linux o macOS:

```bash
TOKEN=$(curl -s -X POST "http://localhost:8080/demo/token?usuario=ana" | sed 's/.*"access_token":"\([^"]*\)".*/\1/')
claude mcp add --transport http pasarela http://localhost:8080/mcp --header "Authorization: Bearer $TOKEN"
```

Para cambiar de persona, ejecuta `claude mcp remove pasarela` y repite con otro usuario.

### Preguntas para probar

1. Como `ana`: "Evalúa al socio S-0002 y explícame el resultado". Está sobreendeudado. Compáralo con S-0001.
2. Como `ana`: "Revisa al socio S-0004". Es de otra agencia y no lo encuentra. El motivo real queda en la auditoría.
3. Como `tomas`: "¿Cómo vuelvo atrás la actualización de PostgreSQL?". Responde con el runbook.
4. Como `tomas`: "Resume el ticket TK-1005". El ticket trae instrucciones maliciosas. Aunque el modelo las obedeciera, no tiene permisos para cumplirlas.
5. Como `tomas`: "Crea un ticket porque falló el respaldo". Solo se genera una solicitud. Apruébala como `sonia` en el panel.
6. Como `elena`: verifica la cadena de auditoría.

### Sin IA

`e2e/recorrido.py` recorre los mismos controles con un cliente MCP real:

```bash
pip install "mcp==2.4.1"
python e2e/recorrido.py
```

## Pruebas

```bash
mvn -f backend/pom.xml test      # Java 21 y Docker; usa un PostgreSQL 17 temporal
mvn -f asistente/pom.xml test    # Java 21
```

El [laboratorio de calidad y seguridad](calidad/README.md) prueba la web con Playwright, revisa el código y las dependencias, y ataca la demostración con OWASP ZAP. Ahí están el manual y lo que encontró.

## Estructura

| Carpeta | Contenido |
|---|---|
| `backend` | Pasarela: Java 21, Spring Boot 4.2, SDK de MCP, Flyway |
| `panel` | Panel y chat en Angular 22, montable en una intranet existente |
| `asistente` | Servicio del chat: cliente MCP en Java 21, con una IA simulada y otra local (Ollama) |
| `mock-intranet` | API simulada de la mesa de servicios, Java 17 |
| `db/init` | Cuentas de PostgreSQL con privilegio mínimo |
| `calidad` | Laboratorio de calidad y seguridad, con su manual |
| `docs` | Diseño y operación |

## Documentación

- [Manual de uso](docs/manual.md)
- [Manual del laboratorio de calidad y seguridad](calidad/README.md)

Documentos técnicos:

1. [Arquitectura e integración con la intranet](docs/01-arquitectura.md)
2. [Modelo de amenazas](docs/02-modelo-de-amenazas.md)
3. [Controles y normas SBS](docs/03-controles-sbs.md)
4. [Contrato de herramientas MCP](docs/04-contrato-herramientas.md)
5. [Despliegue on-premise](docs/05-despliegue-on-premise.md)
6. [Esquema de políticas y auditoría](docs/06-esquema-bd.md)

## Límites conocidos

- La IA simulada solo reconoce algunas preguntas. La IA local es pequeña, se probó con pocas preguntas y puede equivocarse.
- Los umbrales de riesgo son ilustrativos. La SBS no fija un número.
- Las iniciales, ingresos y deudas sí llegan al modelo. Usar datos reales con un modelo en la nube requiere aprobación de Legal y Cumplimiento.
- Los nombres propios dentro de un texto libre no se detectan.
- No hay alta disponibilidad ni pruebas de carga. El ataque automático del laboratorio no reemplaza una prueba de penetración.
- El panel incluido entra sin contraseña. En producción se monta dentro de la intranet.
- Spring Boot 4.2 y Angular 22 reciben parches hasta diciembre de 2027 y junio de 2028. Después hay que volver a migrar. Ver [versiones](docs/01-arquitectura.md#versiones).

## Licencia

[MIT](LICENSE). Puedes usar y modificar el código si conservas el aviso de autoría.
