<a href="https://7dewsdyt7i.execute-api.us-east-1.amazonaws.com/index.html">
  <img src="docs/assets/eventomax-notify-banner.svg" alt="EventoMax — Notificaciones y Actas PDF" width="100%" />
</a>

> **Caso de Estudio 8:** Plataforma B2B de Producción y Montaje de Eventos &nbsp;|&nbsp; **Asignatura:** Desarrollo Cloud Native (`DSY1107`) &nbsp;|&nbsp; **Equipo:** Ignacio Valeria, Benjamín Flores, Benjamín Espinoza

## Propósito del Repositorio

`ms-eventomax-notify` ejecuta el procesamiento asíncrono de comandos AMQP recibidos desde **RabbitMQ** (`cmd.direct`) y la emisión de documentos y notificaciones de **EventoMax**:

- **Generación de Actas de Cierre PDF (`QuoteCommandListener` · `q.cmd.quote`):** Consolida datos de producción, contacto enmascarado del organizador, disponibilidad referencial de equipamiento (`RestCatalogReservationClient`) y trazabilidad vía `ProductionClosureDocumentBuilder`, renderizando un PDF multipágina con **OpenPDF (`2.0.3`)** y persistencia configurable (`LocalFileSystemDocumentStorageService` o `S3DocumentStorageService`).
- **Emisión de Tickets de Cuadrilla (`CrewCommandListener` · `q.cmd.crew`):** Registra órdenes técnicas (`crew_tickets`) cuando una producción avanza a ejecución.
- **Notificaciones por Correo (`EmailCommandListener` · `q.cmd.email`):** Procesa envíos de transición de estado con reintentos acotados (`NotificationRetryConfig`), auditoría en `notification_delivery_audit` y dos proveedores explícitos: `smtp` (`SmtpEmailSender` con `JavaMailSender`) o `logging` (`LoggingEmailSender` para simulación controlada).
- **Confiabilidad Manual ACK/NACK e Idempotencia:** Los listeners de comandos operan con ACK/NACK manual. Los eventos ya registrados en `processed_events` (`DatabaseProcessedEventStore`) reciben `basicAck` sin duplicar PDFs ni correos; errores permanentes del procesamiento original se rechazan sin reencolar hacia `cmd.dead.dlx` y las colas `*.dlq`.

## Novedades del Examen Final Transversal (EFT)

- **Topología RabbitMQ separada:** RabbitQueueConfiguration, RabbitExchangeConfiguration y RabbitBindingConfiguration; nombres centralizados en RabbitMQConfig. Se conservan seis colas (tres de negocio y tres DLQ), tres exchanges y nueve bindings.
- **Auditoría DLQ (IE8):** DlqAuditService registra metadatos acotados y sanitizados; DlqCommandListener confirma el mensaje después del registro. El historial de inspección es acotado en memoria, no un nuevo repositorio persistente.
- **Preservación ante fallos:** ante fallo del registro, NACK con requeue=true, registro DLQ_AUDIT_FALLBACK y solicitud de detener el listener al alcanzar el umbral de dos fallos consecutivos. El consumo automático de DLQ queda deshabilitado por defecto; no activarlo sobre mensajes operacionales que deban conservarse.
- **Demostración controlada:** comando inválido → NACK sin reencolar en el consumidor original → DLX/DLQ → inspección con reencolado → auditoría de un mensaje de prueba autorizado. No purgar colas productivas.

## Accesos relacionados previstos (Demo AWS)

| Recurso | Enlace HTTPS | Credenciales / Uso |
| :--- | :--- | :--- |
| **Portal Web EventoMax** | [Abrir Portal Web](https://7dewsdyt7i.execute-api.us-east-1.amazonaws.com/index.html) | Microsoft Entra ID (descarga de Acta PDF y Crew Ticket) |
| **RabbitMQ Management** | [Abrir RabbitMQ UI](https://7dewsdyt7i.execute-api.us-east-1.amazonaws.com/rabbitmq/) | Cuenta autorizada por canal seguro; red privada o túnel |

## Endpoints Internos (`expose 8080`)

| Método | Ruta | Consumidor Principal | Descripción |
| :--- | :--- | :--- | :--- |
| `GET` | `/api/notify/quotes/{productionId}/pdf` | `ms-eventomax-bff` (`GET /api/productions/{id}/quote-pdf`) | Entrega el binario `application/pdf` del Acta de Cierre |
| `GET` | `/api/notify/tickets/{productionId}` | `ms-eventomax-bff` (`GET /api/productions/{id}/crew-ticket`) | Consulta el Crew Ticket técnico emitido para la producción |
| `GET` | `/actuator/health`, `/actuator/info` | Interno | Estado de salud AMQP y PostgreSQL |

## Base de Datos y migraciones Flyway (V1–V2)

- **`processed_events`:** Almacena `eventId` ya procesados para garantizar idempotencia *effectively-once*.
- **`crew_tickets`:** Persiste asignaciones de cuadrilla generadas al pasar a ejecución.
- **`notification_delivery_audit`:** Audita cada intento de notificación (`SMTP` o `SIMULATED_LOGGING`).
- **`V2__durable_closure_delivery.sql`:** Coordinación durable de entrega de cierre; activación y migración en AWS pendientes de verificación.

## Stack Tecnológico

<table>
  <tr>
    <td align="center" width="20%">
      <img src="docs/assets/tech/spring-boot.svg" width="36" height="36" alt="Spring Boot" /><br />
      <strong>Java 25 · Boot 4.1.1</strong>
    </td>
    <td align="center" width="20%">
      <img src="docs/assets/tech/rabbitmq.svg" width="36" height="36" alt="RabbitMQ" /><br />
      <strong>RabbitMQ MANUAL ACK</strong>
    </td>
    <td align="center" width="20%">
      <img src="docs/assets/tech/postgresql.svg" width="36" height="36" alt="PostgreSQL" /><br />
      <strong>PostgreSQL · Flyway</strong>
    </td>
    <td align="center" width="20%">
      <img src="docs/assets/tech/aws-s3.svg" width="36" height="36" alt="AWS S3 &amp; OpenPDF" /><br />
      <strong>OpenPDF · AWS S3</strong>
    </td>
    <td align="center" width="20%">
      <img src="docs/assets/tech/docker.svg" width="36" height="36" alt="Docker" /><br />
      <strong>Docker (640m)</strong>
    </td>
  </tr>
</table>

## Arquitectura del Módulo

```mermaid
flowchart TB
    RMQ[["RabbitMQ (cmd.direct)<br/>q.cmd.quote · q.cmd.crew · q.cmd.email"]] -->|"MANUAL ACK/NACK"| NOTIFY
    DLX[["cmd.dead.dlx<br/>*.dlq"]]
    DLX -.->|"Consumo controlado; desactivado por defecto"| DLQA["DlqCommandListener · DlqAuditService"]
    DLQA -.->|"Fallo: NACK requeue=true"| DLX

    subgraph NOTIFY["ms-eventomax-notify (:8080)"]
        direction LR
        LISTEN["Listeners AMQP<br/>Quote · Crew · Email"] --> IDEMP["DatabaseProcessedEventStore<br/>+ Builders OpenPDF / SMTP"]
        IDEMP --> PG[("PostgreSQL (V1)<br/>processed_events · crew_tickets<br/>notification_delivery_audit")]
        REST["NotifyQuote &amp; Ticket Controllers"] --> PG
    end

    LISTEN -.->|"basicNack(requeue=false)"| DLX
    IDEMP -->|"GET /api/catalog/equipment"| CAT["ms-eventomax-catalog (:8080)"]
    BFF["ms-eventomax-bff"] -->|"GET /quotes/{id}/pdf · /tickets/{id}"| REST
```

## Variables de Entorno y Verificación

| Variable | Ejemplo | Descripción |
| :--- | :--- | :--- |
| `DB_URL` / `DB_USER` / `DB_PASSWORD` | `jdbc:postgresql://<HOST>:5432/postgres?currentSchema=notify` | Conexión PostgreSQL / RDS |
| `SPRING_RABBITMQ_ADDRESSES` | `rabbitmq-1:5672,rabbitmq-2:5672` | Nodos AMQP del clúster RabbitMQ |
| `CATALOG_BASE_URL` | `http://ms-eventomax-catalog:8080` | URL canónica de Catalog; `CATALOG_SERVICE_URL` se mantiene como alias de menor precedencia |
| `EVENTOMAX_NOTIFY_EMAIL_PROVIDER` | `smtp` o `logging` | Proveedor de correo saliente (`SmtpEmailSender` / `LoggingEmailSender`) |
| `EVENTOMAX_NOTIFY_QUOTE_PROVIDER` | `enterprise` | Generador OpenPDF empresarial (`OpenPdfClosureDocumentGenerator`) |
| `STORAGE_PROVIDER` / `STORAGE_LOCAL_BASE_DIR` | `local` (`/data/quotes`) o `s3` | Persistencia local en volumen o bucket S3 |
| `NOTIFY_DLQ_AUDIT_AUTO_CONSUME` | `false` | Activa consumo de auditoría DLQ solo en entorno autorizado |
| `SMTP_HOST` / `SMTP_PORT` | `mailpit` / `1025` (o relay SMTP) | Host y puerto del servidor SMTP |

```bash
# Suite completa con Testcontainers RabbitMQ y validación OpenPDF
./mvnw -B -ntp verify

# Despliegue Docker (mem_limit: 640m)
docker compose --env-file .env.prod -f docker-compose.prod.yml up -d --build
```

### Correcciones Notify 2A

La consulta documental usa `GET /api/catalog/reservations/production/{productionId}`.
Solo `200` con `[]` confirma una consulta sin reservas; `401/403` se distinguen de
indisponibilidad, y `404`, respuestas inválidas y timeouts no se convierten en inventario vacío.
Los estados recibidos se conservan, sin sustituir un estado ausente por `RESERVED`.

El destinatario debe venir de la resolución de contacto autorizado de Productions.
`NOTIFY_DEFAULT_RECIPIENT` y `eventomax.notify.mail.default-recipient` ya no habilitan
un destinatario de respaldo. SMTP bloquea el envío si el comando no trae contacto.
El proveedor logging sigue siendo una simulación, sin enviar correos.

La inspección previa de EC2 está en [NOTIFY-2A-READONLY-EC2.md](docs/NOTIFY-2A-READONLY-EC2.md).
Esta fase no cambia ACK, idempotencia SMTP, migraciones ni coordinación correo/PDF.

### Coordinación durable Notify 2B

Los comandos de cierre se confirman después de persistir Inbox e intención. El worker
genera el acta empresarial en una key inmutable, verifica identidad y checksum y adjunta
esos bytes exactos. Un resultado SMTP ambiguo queda UNKNOWN sin reenvío automático.
CONFIRMADO y EN_MONTAJE conservan su flujo anterior. La descarga existente consulta el
registro durable y mantiene acceso a documentos históricos sin registro nuevo.

`NOTIFY_CLOSURE_DISPATCH_ENABLED=false` mantiene el despacho durable pausado por defecto.
La migración V2 es aditiva y se incluye para revisión; no se ejecutó en producción.
Consultar [diseño y activación/rollback](docs/NOTIFY-2B-DESIGN.md) y
[validación local](docs/NOTIFY-2B-VALIDATION.md) antes de autorizar cualquier despliegue.

```bash
# Docker local requerido. Incluye regresión y broker/base efímeros; nunca usar producción.
./mvnw -B -ntp '-Dtest=*Test,*Tests,EmailRetryRabbitIT' verify
```

## Evidencias de validación EFT

| Evidencia | Resultado |
| :--- | :--- |
| Integración | [PR #17](https://github.com/Nachovn12/ms-eventomax-notify/pull/17) |
| CI de referencia | [GitHub Actions 49469816309](https://github.com/Nachovn12/ms-eventomax-notify/actions/runs/49469816309) |
| Commit de código validado | [`e390d00`](https://github.com/Nachovn12/ms-eventomax-notify/commit/e390d007b1bc821d3268aefb87c8d0e752e2ef21) |
| Pruebas y build | 286/286 pruebas aprobadas, Docker Build y reportes Surefire publicados. |

**Estado:** código integrado y probado en CI; despliegue definitivo y validación integral AWS pendientes. Las URLs de demo son referencias del entorno previsto, no disponibilidad confirmada.

[Runbook EFT de despliegue y rollback](https://github.com/Nachovn12/infra-eventomax/blob/7f8bb34ae5818439d9b4866bed1c334a799dd365/docs/RUNBOOK_COMPOSE_DESPLIEGUE.md) · [Infraestructura](https://github.com/Nachovn12/infra-eventomax)
