# Consulta de trámites del estudiante

`GET /api/pasantias/mias?page=0&size=20` lista los trámites del estudiante autenticado, del más reciente al más antiguo. El backend obtiene el identificador del token y filtra los registros por propietario.

La respuesta contiene `tramites`, `pagina` y `haySiguiente`. Cada elemento contiene `id`, `periodo`, `entidad`, `estado`, `actualizadoEn` y `observacion`. La entidad puede ser nula en borradores. La observación es el último comentario registrado para la etapa que está siendo observada, de solicitud o de evidencias. Una página sin trámites devuelve una lista vacía.

Para probar el flujo en un entorno local de desarrollo, activa la API de autenticación con `APP_SECURITY_AUTH_API_ENABLED=true` en el proceso del backend. La API requiere un JWT válido y rol ESTUDIANTE. Las cuentas con cambio de contraseña pendiente deben completarlo antes de consultar. `page` debe ser mayor o igual a cero y `size` admite 1 a 50. La respuesta usa `Cache-Control: no-store`.
