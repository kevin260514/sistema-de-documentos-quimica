# 0002. En la Fase 1 el aval se firma a mano y se sube escaneado

- Estado: aceptada
- Fecha: 2026-12-13
- Reemplaza a: [0001](0001-firma-externa-del-aval.md)

## Contexto
El ADR 0001 proponía que el subdecano firmara el aval electrónicamente (PAdES) y que el sistema verificara la
firma. La línea base MVP v1.2 (README y `docs/auditoria-mvp-v1.2.md`) cambió el alcance: en la Fase 1 el aval se
firma a mano y la firma electrónica queda para la Fase 2.

## Decisión
- El sistema genera el aval en PDF.
- El Subdecanato lo descarga, lo imprime, lo firma a mano y sube el escaneo en PDF.
- El sistema guarda el escaneo con su SHA-256, quién lo subió y cuándo, y no lo modifica.
- Que el propio Subdecanato suba el escaneo desde su sesión es la confirmación humana de que el documento es el aval
  firmado.
- El sistema no intenta reconocer la firma en la imagen.

## Consecuencias
- No hace falta manejar certificados ni librerías de firma en la Fase 1.
- El hash acredita que el archivo no cambió después de subirlo, no la autenticidad de la firma: esa responsabilidad
  queda en el Subdecanato y en la auditoría de quién subió el archivo.
- La tabla `firma`, pensada para guardar el resultado de verificar firmas electrónicas, queda sin uso hasta la
  Fase 2. Cuando llegue la firma electrónica, el aval firmado seguirá entrando por el mismo endpoint y se añadirá la
  verificación descrita en el ADR 0001.
