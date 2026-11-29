
## 23. Evidencia final del entorno Docker

### 23.1. Estado de los contenedores

| Servicio | Estado observado |
|---|---|
| Backend Spring Boot | Up |
| PostgreSQL 16 | Up (healthy) |
| Frontend React | Up (healthy) |

Los tres contenedores se encuentran en ejecución.

El backend fue reconstruido con los cambios correspondientes a SPEC-004.

### 23.2. Historial de migraciones Flyway

| Versión | Descripción | Resultado |
|---|---|---|
| V1 | Esquema inicial | Success |
| V2 | Migración de identificadores UUID | Success |
| V3 | Esquema de autenticación | Success |
| V4 | Límites operativos de autenticación | Success |

La migración V4 se aplicó correctamente sobre la base de datos del entorno de desarrollo.

### 23.3. Validación del frontend

La interfaz React carga correctamente en:

    http://localhost:8080

La solicitud de inicio de sesión devuelve HTTP 404.

Este comportamiento es coherente con el alcance de SPEC-004, debido a que todavía no existe un endpoint funcional de autenticación.

La implementación del controlador de autenticación y JWT corresponde a especificaciones posteriores.

### 23.4. Resultado consolidado

| Indicador | Resultado |
|---|---|
| Pruebas automatizadas | 604 |
| Fallos | 0 |
| Errores | 0 |
| Pruebas omitidas | 0 |
| Migraciones aplicadas | 4 de 4 |
| Contenedores en ejecución | 3 de 3 |
| Carga del frontend | Correcta |
| Endpoint de autenticación | Pendiente |

### 23.5. Limitaciones de la evidencia

El estado Up del backend confirma que el contenedor se encuentra en ejecución, pero no sustituye una comprobación explícita del endpoint de salud.

El resultado de las pruebas y migraciones no constituye una certificación integral de seguridad.

La integración definitiva en dev permanece pendiente hasta completar la revisión del Pull Request.



