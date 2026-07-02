# UNIVERSIDAD TECNOLÓGICA ISRAEL

**Facultad de Ciencias de la Ingeniería**
**Microservicios**

Ing. Viviana Flores, MSc. | Microservicios | UTI

---

# TAREA AUTÓNOMA

## Sistema de Reservas de Hotel con Microservicios

- **Asignatura:** Microservicios
- **Docente:** Ing. Viviana Flores, MSc.
- **Carrera:** Ingeniería en Sistemas / Informática
- **Modalidad:** Individual o en parejas
- **Ponderación:** 10 puntos

## 1. Objetivo

Construir un sistema de reservas hoteleras basado en arquitectura de microservicios, aplicando los patrones de comunicación entre servicios estudiados en clase: diseño de contratos REST, RestTemplate, WebClient y Resilience4j (Circuit Breaker, Retry y Fallback).

## 2. Contexto del Negocio

El Hotel "Los Andes" necesita digitalizar su sistema de reservas. Se requiere desarrollar dos microservicios independientes que se comuniquen entre sí:

- **svc-rooms** — Gestiona el catálogo de habitaciones del hotel y su disponibilidad.
- **svc-reservations** — Gestiona las reservas de los clientes. Consume svc-rooms para verificar disponibilidad y obtener datos de la habitación al momento de crear una reserva.

## 3. Arquitectura Requerida

El sistema debe implementarse con la siguiente arquitectura de microservicios:

```
Cliente (Postman)
        ↓
Nginx :80 (API Gateway)
        ↓
   ┌────┴────┐
   ↓         ↓
svc-rooms  svc-reservations
:8081      :8082
   ↓         ↓
rooms-db   reservations-db
(PostgreSQL) (PostgreSQL)
```

**Reglas de arquitectura obligatorias:**

- Cada microservicio debe tener su propia base de datos independiente (Database per Service).
- La comunicación entre svc-reservations y svc-rooms es exclusivamente por HTTP REST.
- Todo el sistema debe levantarse con un solo comando: `docker-compose up -d --build`.
- Nginx actúa como API Gateway enrutando peticiones al servicio correcto según la URI.

## 4. Microservicio 1 — svc-rooms

Este microservicio gestiona el inventario de habitaciones del hotel. Es el proveedor de información para svc-reservations.

### 4.1 Estructura de paquetes

```
com.uti.svcrooms
├── config/
├── controller/
├── dto/
├── exception/
├── mapper/
├── model/
├── repository/
├── service/
│   └── impl/
```

### 4.2 Modelo de datos — Entidad Room

| Campo | Tipo | Restricción | Descripción |
|---|---|---|---|
| id | Long | PK, autoincremental | Identificador único |
| roomNumber | String | NOT NULL, UNIQUE | Número de habitación (ej: 101) |
| type | Enum | NOT NULL | SINGLE, DOUBLE, SUITE |
| pricePerNight | Double | NOT NULL | Precio por noche en USD |
| totalCapacity | Integer | NOT NULL | Total de habitaciones de este tipo |
| availableRooms | Integer | NOT NULL | Habitaciones disponibles actualmente |
| floor | Integer | — | Piso de la habitación |
| description | String | — | Descripción adicional |

### 4.3 Endpoints requeridos

| Método | URI | Descripción | Código éxito |
|---|---|---|---|
| GET | /api/v1/rooms | Listar todas las habitaciones | 200 OK |
| GET | /api/v1/rooms/{id} | Obtener habitación por ID | 200 OK |
| POST | /api/v1/rooms | Registrar nueva habitación | 201 Created |
| GET | /api/v1/rooms/{id}/availability | Consultar disponibilidad | 200 OK |
| PATCH | /api/v1/rooms/{id}/availability | Actualizar disponibilidad | 200 OK |

### 4.4 Reglas de negocio

- roomNumber debe ser único en todo el sistema — lanzar 409 Conflict si ya existe.
- availableRooms no puede ser negativo — lanzar 422 Unprocessable Entity.
- availableRooms no puede superar totalCapacity — lanzar 422 Unprocessable Entity.
- Todas las respuestas de error deben tener formato uniforme: timestamp, status, error, message, path.

### 4.5 Formato de respuesta de disponibilidad

```json
{
  "roomId": 1,
  "available": true,
  "availableRooms": 3
}
```

## 5. Microservicio 2 — svc-reservations

Este microservicio gestiona las reservas de los huéspedes. Es el consumidor — llama a svc-rooms para verificar disponibilidad y obtener datos de la habitación.

### 5.1 Estructura de paquetes

```
com.uti.svcreservations
├── config/     ← AppConfig con beans RestTemplate y WebClient
├── controller/
├── dto/
├── exception/
├── mapper/
├── model/
├── repository/
├── service/
│   └── impl/
└── client/     ← RoomsRestTemplateClient y RoomsWebClient
```

### 5.2 Modelo de datos — Entidad Reservation

| Campo | Tipo | Restricción | Descripción |
|---|---|---|---|
| id | Long | PK, autoincremental | Identificador único |
| roomId | Long | NOT NULL | ID de la habitación en svc-rooms |
| guestName | String | NOT NULL | Nombre completo del huésped |
| guestEmail | String | NOT NULL | Email del huésped |
| checkInDate | LocalDate | NOT NULL | Fecha de entrada |
| checkOutDate | LocalDate | NOT NULL | Fecha de salida |
| status | Enum | NOT NULL | ACTIVE, COMPLETED, CANCELLED |
| totalNights | Integer | Calculado | checkOutDate - checkInDate |
| createdAt | LocalDateTime | Automático | Timestamp de creación |

### 5.3 Endpoints requeridos

| Método | URI | Descripción | Código éxito |
|---|---|---|---|
| POST | /api/v1/reservations | Crear reserva | 201 Created |
| GET | /api/v1/reservations/{id} | Obtener reserva con datos del cuarto | 200 OK |
| GET | /api/v1/reservations/guest/{email} | Reservas por email del huésped | 200 OK |
| PATCH | /api/v1/reservations/{id}/checkout | Registrar salida del huésped | 200 OK |

### 5.4 Reglas de negocio

- Al crear una reserva: verificar disponibilidad en svc-rooms. Si available=false lanzar 422 Unprocessable Entity.
- Un huésped no puede tener dos reservas ACTIVE para la misma habitación — lanzar 422.
- checkOutDate debe ser posterior a checkInDate — lanzar 400 Bad Request si no se cumple.
- totalNights se calcula automáticamente: checkOutDate - checkInDate en días.
- Solo se puede hacer checkout de una reserva con status ACTIVE.

### 5.5 Formato de respuesta enriquecida (POST /reservations)

```json
{
  "id": 1,
  "roomId": 1,
  "guestName": "Maria Torres",
  "guestEmail": "maria.torres@email.com",
  "checkInDate": "2026-07-01",
  "checkOutDate": "2026-07-05",
  "totalNights": 4,
  "status": "ACTIVE",
  "createdAt": "2026-06-24T10:30:00",
  "roomNumber": "101",
  "roomType": "DOUBLE",
  "pricePerNight": 85.00
}
```

> `roomNumber`, `roomType` y `pricePerNight` provienen de svc-rooms vía WebClient.
