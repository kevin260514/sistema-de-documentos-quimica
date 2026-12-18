# SPEC-022 Bandejas con búsqueda, aval con membrete e identidad de la Facultad

Secretaría recibe muchas solicitudes, y el Subdecanato solo veía los avales pendientes, sin poder buscar los ya firmados. Esta especificación hace las bandejas fáciles de revisar y da al aval y a la interfaz la identidad de la Facultad de Ingeniería Química.

## Bandeja de Secretaría

`GET /api/secretaria/solicitudes` acepta dos filtros opcionales:

- `tarea`: `REVISAR_SOLICITUD`, `REVISAR_EVIDENCIAS` o `GENERAR_AVAL`.
- `texto`: busca en la cédula, el nombre del estudiante y la entidad, sin distinguir mayúsculas ni tildes.

La respuesta trae `totales`, con los pendientes de cada tarea que coinciden con el texto. El orden no cambia: primero lo que lleva más tiempo esperando.

En la pantalla:

- El buscador filtra mientras se escribe.
- Los filtros por tarea muestran su contador.
- Cada fila dice cuántos días lleva esperando, resaltado desde los 5 días.
- Cada fila tiene un botón con la acción: «Revisar» o «Generar aval».

El filtro queda en la URL.

## Avales del Subdecanato

`GET /api/subdecano/avales` lista avales de cualquier estado:

- Primero los pendientes de firma, del más antiguo al más reciente; después los resueltos, del más reciente al más antiguo.
- `estado` filtra por estado y `texto` busca también por el número de aval.
- `totales` trae cuántos avales hay de cada estado.

Sin `estado`, la respuesta incluye todos. La pantalla abre en «Pendientes de firma» y con un clic muestra los firmados, rechazados, anulados o todos. La fila de un aval pendiente lleva el botón «Firmar» y las demás, «Ver».

La búsqueda sin tildes es una sola para las tres bandejas (`common/BusquedaTexto`), también para la búsqueda de trámites de SPEC-019.

## Aval en PDF

- **Membrete:** el escudo de la Facultad y, a su lado, la universidad, la facultad y el Subdecanato. Debajo va un filete dorado.
- **Título:** centrado; el número del aval va debajo.
- **Cuerpo:** justificado.
- **Firma:** una raya dibujada y debajo el cargo.
- **Pie de cada página:** el título del documento y «Página n de N».

El escudo es `pdf/escudo-fiq.jpg`. Se incrusta tal cual (DCTDecode), así que el PDF sigue sin dependencias externas.

La migración V19 agrega la versión 2 de la plantilla, con el nombre «Facultad de Ingeniería Química» y el semestre del estudiante en palabras («estudiante de octavo semestre»), tomado del nivel de su ficha. En el encabezado de la plantilla, las líneas que empiezan con `# ` son el título; las demás, el membrete. La versión 1 sigue siendo válida: su última línea se toma como título.

## Semestre del estudiante

El semestre sale del nivel de la ficha, que registra Administración. No lo escribe el estudiante, para que no pueda declarar uno distinto. Se muestra en:

- las filas de las bandejas de Secretaría y del Subdecanato («8.º semestre»);
- el expediente;
- el aval.

## Interfaz

- Paleta tomada del escudo: violeta, celeste y oro.
- El escudo aparece en la barra y en el ingreso, y difuminado de fondo.
- La ruta del trámite muestra los pasos, en cuál está y a quién le toca.
- Los botones de regreso son visibles.
- El fondo es claro y el texto tiene más contraste.

## Pruebas

1. Secretaría filtra su bandeja por tarea y por cédula, y los totales cuentan por tarea.
2. El Subdecanato busca un aval por su número en minúsculas, filtra por estado y ve los totales.
3. Sobre el PDF:
   - incrusta el escudo como JPEG;
   - numera las páginas;
   - sin escudo no incrusta ninguna imagen;
   - se genera igual cada vez.
4. La plantilla separa membrete y título con `# ` y sigue leyendo las plantillas anteriores.
5. El nivel se escribe como ordinal apocopado: «primer», «tercer», «octavo».
