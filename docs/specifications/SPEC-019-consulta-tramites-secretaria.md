# SPEC-019 Consulta de todos los trámites para Secretaría

La bandeja (SPEC-012) solo muestra lo que espera una acción de Secretaría. En cuanto un trámite termina, se cancela o pasa al Subdecanato, sale de la bandeja y Secretaría no tenía cómo volver a encontrarlo. Esta consulta lista todos los trámites, en cualquier estado.

## Reglas

- **Qué se ve:** los trámites que se enviaron alguna vez (`enviada_en`), igual que en el expediente. Los borradores, incluso cancelados, siguen siendo privados del estudiante (SPEC-018).
- **Orden:** el trámite que cambió más recientemente (`actualizado_en`) primero.
- **Búsqueda libre:** un solo texto que se busca en la cédula, el nombre completo del estudiante y el nombre de la entidad receptora. Encuentra coincidencias parciales, no distingue mayúsculas ni tildes ("jose perez" encuentra a "José Pérez") y trata `%` y `_` como texto.
- **Filtros:** estado y período académico, opcionales y combinables con el texto.
- **Solo lectura:** abrir un resultado lleva al expediente de siempre, donde están las acciones.

## API

| Método y ruta | Rol | Respuesta |
|---|---|---|
| `GET /api/secretaria/tramites?texto=&estado=&periodo=&page=0&size=20` | SECRETARIO | `{ tramites, pagina, haySiguiente }` |
| `GET /api/secretaria/periodos` | SECRETARIO | Períodos académicos, el más reciente primero |

Cada trámite trae `id`, `estado`, `estudiante`, `cedula`, `carrera`, `periodo`, `entidad`, `enviadaEn` y `actualizadoEn`.

- **Errores:** un estado que no existe, un período que no es UUID, un texto de más de 100 caracteres o `size` fuera de 1–50 responden `400`.

## Pantalla

"Todos los trámites" es una pestaña junto a la bandeja. El filtro se guarda en la URL, así que se conserva al volver del expediente y se puede compartir el enlace.

## Pruebas

1. Lista los trámites enviados en cualquier estado y nunca los borradores.
2. Busca por nombre sin tildes ni mayúsculas, por parte de la cédula y por la entidad; `%` no encuentra todo.
3. Filtra por estado y por período.
4. La paginación no repite ni salta trámites.
5. Solo Secretaría accede; los filtros inválidos responden `400`.
