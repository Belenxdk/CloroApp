# Diagramas de CloroApp

## Arquitectura

```mermaid
flowchart LR
  Compose --> ViewModel
  ViewModel --> AccountRepository --> Control
  ViewModel --> CloroRepository
  CloroRepository --> SharedPreferences
  CloroRepository -->|Retrofit y Bearer| Control
  Control -->|consulta de sesión| Identidad
  Control --> DBControl[(Base Control)]
  Identidad --> DBIdentidad[(Base Identidad)]
  ViewModel -->|HTTPS Retrofit| OpenMeteo[Open-Meteo]
  Compose -->|permiso en primer plano| LocationManager
  Compose -->|FileProvider| Cámara
```

## Navegación

```mermaid
flowchart TD
  Acceso --> Registro --> Pendiente
  Acceso --> Recuperacion --> Restablecer
  Acceso -->|Administrador| Usuarios
  Usuarios --> Perfil
  Ajustes --> Perfil
  Acceso --> Inicio
  Inicio --> Puntos
  Inicio --> Alertas
  Inicio --> Ajustes
  Inicio -->|Jefatura| Reportes
  Puntos --> Detalle
  Alertas --> Detalle
  Puntos -->|Supervisor conectado| Administrar
  Detalle --> Control
  Detalle --> Seguimiento
  Detalle --> Histórico
  Inicio -->|Cerrar sesión| Acceso
```

## Datos de una medición

```mermaid
sequenceDiagram
  actor Operario
  participant UI as Compose
  participant VM as CloroViewModel
  participant Cola as Caché y cola local
  participant API as Control
  participant ID as Identidad
  participant DB as Base Control
  Operario->>UI: Leer y guardar
  UI->>VM: Valor, punto y ubicación opcional
  VM->>Cola: Guardar medición y evento
  VM->>API: POST /events al sincronizar
  API->>ID: GET /session
  API->>DB: Guardar evento, medición y alerta en una transacción
  API-->>VM: Evento aceptado
  VM->>Cola: Quitar evento confirmado
  VM->>API: GET /snapshot
  API-->>UI: Snapshot a través de Repository y ViewModel
```

## Entidad-relación

```mermaid
erDiagram
  ACCOUNTS {
    string id PK
    string email UK
    string role_name
    string farms
    string password_hash
    boolean enabled
    long session_version
    long request_until
    long reset_until
    string reset_hash
  }
  FARMS ||--o{ BARNS : contiene
  BARNS ||--o{ POINTS : agrupa
  POINTS ||--o{ RECORDS : registra
  POINTS ||--o{ EVIDENCE : adjunta
  RECORDS o|--o{ RECORDS : relaciona
  RECORDS {
    string id PK
    string kind
    string point_id FK
    string parent_id FK
    long occurred
    string body
  }
  EVENTS {
    string id PK
    string owner
    string body_hash
  }
  EVIDENCE {
    string point_id PK,FK
    string id PK
    long captured_at
    string author
    binary image_bytes
  }
```

Identidad almacena cuentas y roles. `farms` contiene IDs de granjas del otro servicio, por lo que la relación se aplica en la autorización. En `records`, una corrección referencia su lectura original, una alerta referencia la lectura que la motivó y una acción referencia su alerta.
