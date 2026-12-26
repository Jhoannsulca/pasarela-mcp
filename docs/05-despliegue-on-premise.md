# Despliegue on-premise

Esta guía describe el paso de la demostración a un servidor de la cooperativa. Docker Compose sirve para la demostración y para un piloto en un solo servidor.

## Topología recomendada

```mermaid
flowchart LR
  U[Personas y asistente] -- TLS --> X[Proxy inverso]
  subgraph APP [Zona de aplicaciones]
    X --> W[Panel] & G[Pasarela]
    O[Emisor de JWT]
    M[Mesa de servicios]
  end
  subgraph DATOS [Zona de datos]
    Q[(PostgreSQL)]
    V[(Réplica del core<br/>vistas de lectura)]
  end
  G --> Q & V & M
  G -- eventos --> S[SIEM]
```

Solo el proxy recibe tráfico de usuarios. PostgreSQL y la pasarela no se publican.

## Requisitos

- Linux con Docker Engine y Compose v2, o Java 21 y PostgreSQL 17 instalados por separado.
- Punto de partida para un piloto: 2 CPU, 4 GB de memoria y 20 GB de disco. Es una estimación, no el resultado de una prueba de carga.
- Un emisor de JWT con firma asimétrica: la intranet o Keycloak.

## Pasos

1. **Imágenes.** Constrúyelas en un equipo con internet, analízalas y súbelas al registro interno. El servidor no necesita salida a internet.
2. **Secretos.** Genera una contraseña distinta por cuenta y guárdalas en la bóveda. No copies `.env` de la demostración.
3. **Base de datos.** Ejecuta `db/init/01-roles.sh` una vez con el superusuario. La pasarela usa `gateway_app`; solo Flyway usa `gateway_owner`.
4. **Identidad.** Configura las variables de la sección siguiente. Exige MFA en el emisor.
5. **Perfil.** No actives `demo`. Ese perfil crea datos ficticios y un emisor de tokens de prueba. Sin él, la pasarela exige `JWT_ISSUER`. El panel incluido entra sin contraseña y solo sirve en `demo`: en producción, monta sus rutas en la intranet y entrega la sesión con `PASARELA_IDENTITY`.
6. **Adaptadores.** Implementa `CorePort`, `CreditBureauPort` y `KnowledgePort` contra las vistas o APIs reales. Para los tickets, apunta `INTRANET_URL` a una API equivalente o adapta `IntranetClient`. Sin adaptadores, la pasarela no arranca fuera de `demo`.
7. **TLS.** Termina TLS 1.2 o superior en el proxy. Cifra también la conexión a PostgreSQL con `sslmode=verify-full`.
8. **Auditoría externa.** Envía al SIEM los puntos de control, que la pasarela escribe en su registro con el prefijo `AUDIT_CHECKPOINT`.
9. **Políticas.** Reemplaza los parámetros de riesgo ilustrativos por los que aprobó el Consejo.
10. **Verificación.** Prueba un caso permitido y uno denegado por cada rol, y verifica la cadena desde el panel.

## Identidad

La pasarela acepta tokens RS256 y exige `sub`, `iss`, `aud`, `exp`, los roles y la agencia. Rechaza HS256: con una clave compartida, quien valida tokens también puede crearlos, y la pasarela podría suplantar a cualquier persona en la intranet.

| Variable | Token emitido por la intranet | Keycloak |
|---|---|---|
| `JWT_ISSUER` | El valor de `iss`, por ejemplo `https://intranet.example` | `https://keycloak.example/realms/cooperativa` |
| `JWT_PUBLIC_KEY` | `file:/run/secrets/intranet.pem` | |
| `JWT_JWK_SET_URI` | Dirección del JWKS, si existe | Opcional, se descubre con el emisor |
| `JWT_AUDIENCE` | `pasarela-mcp` | `pasarela-mcp`, con un *audience mapper* |
| `JWT_ROLES_CLAIM` | `roles` | `realm_access.roles` |
| `JWT_AGENCY_CLAIM` | `agencia` | `agencia`, con un *user attribute mapper* |

### Si la intranet firma con HS256

No hace falta cambiar la firma de toda la intranet. El servicio de autenticación puede emitir, además, un token RS256 de corta duración y con audiencia `pasarela-mcp`:

1. La persona entra a la intranet como siempre.
2. El cliente pide el token de la pasarela con esa sesión.
3. El servicio lo firma con una clave privada que solo él conoce. La pasarela recibe la clave pública.

Los demás microservicios no cambian y el token de la intranet nunca sale hacia la pasarela.

### Roles

`role-map` traduce los roles del emisor. Un rol sin traducción se descarta. Se define en un `application.yml` externo o con esta variable:

```bash
SPRING_APPLICATION_JSON='{"pasarela":{"identity":{"role-map":{"ROLE_CREDITOS":"ANALISTA_CREDITO"}}}}'
```

Configúralo siempre. Con el mapa vacío, los roles del token se usan tal cual, y un nombre coincidente daría acceso.

### Cambiar de emisor

Cambia las variables y reinicia. Se acepta un solo emisor a la vez, así que los tokens del anterior dejan de servir.

## Vistas del core

Pide al dueño del core vistas con las columnas mínimas y una cuenta que solo pueda leerlas:

- Usa una réplica, para no afectar la operación.
- Enmascara DNI, cuenta y teléfono dentro de la vista cuando sea posible. La pasarela los vuelve a enmascarar.
- Define un tiempo máximo de consulta.
- Si el core no usa PostgreSQL, agrega el controlador JDBC de su base de datos y ajusta las consultas del adaptador.

## Operación

| Tarea | Frecuencia sugerida |
|---|---|
| Verificar la cadena de auditoría | Diaria |
| Probar la restauración de una copia | Trimestral |
| Revisar permisos y personas | Trimestral |
| Rotar contraseñas y llaves | Según la política interna |
| Actualizar dependencias | Mensual y ante alertas críticas |

## Actualizar y volver atrás

Flyway aplica los cambios al arrancar. Haz una copia antes de actualizar. Para volver atrás, restaura la versión anterior de la imagen y, si hubo una migración incompatible, también la copia. Los eventos ocurridos entre la copia y la restauración se pierden de la base: consérvalos desde el SIEM.
