import { useState, type FormEvent } from 'react'
import { ApiError } from '../../api/client'
import { guardarBorrador, type DatosBorrador, type DetalleTramite, type EntidadReceptora } from './tramite'
import { boton, botonPrincipal, campo } from '../../components/estilos'

interface Props {
  tramite: DetalleTramite
  alGuardar: (actualizado: DetalleTramite) => void
  alEditar: () => void
  alRecargar: () => void
}


/** El padre debe montarlo con una key que incluya tramite.version para mostrar los datos que devuelve el servidor tras guardar. */
export function FormularioBorrador({ tramite, alGuardar, alEditar, alRecargar }: Props) {
  const [guardando, setGuardando] = useState(false)
  const [error, setError] = useState<string | null>(null)
  const [desactualizado, setDesactualizado] = useState(false)

  async function guardar(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    if (guardando) return
    const datos = leerFormulario(new FormData(event.currentTarget))
    const invalido = validar(datos)
    if (invalido) {
      setError(invalido)
      return
    }

    setError(null)
    setGuardando(true)
    try {
      alGuardar(await guardarBorrador(tramite.id, tramite.version, datos))
    } catch (e) {
      setError(mensajeDeError(e))
      setDesactualizado(e instanceof ApiError && e.status === 409)
    } finally {
      setGuardando(false)
    }
  }

  const entidad = tramite.entidad
  return (
    <form aria-label="Datos del borrador" onSubmit={guardar} onChange={alEditar}
      className="space-y-4 rounded-lg border border-slate-200 bg-white p-4">
      <fieldset disabled={guardando} className="space-y-4">
        <fieldset className="space-y-3">
          <legend className="font-semibold">Entidad receptora</legend>
          <p className="text-sm text-slate-600">
            Usa el RUC de la entidad o, si es una persona natural sin RUC, su cédula. Si ya está registrada, se usarán sus datos registrados.
          </p>
          <div className="grid gap-3 sm:grid-cols-2">
            <label className="block text-sm">
              RUC o cédula
              <input className={campo} name="identificacion" defaultValue={entidad?.identificacion ?? ''}
                inputMode="numeric" pattern="[0-9]{10}|[0-9]{13}" maxLength={13}
                title="RUC de 13 dígitos o cédula de 10 dígitos" />
            </label>
            <label className="block text-sm">
              Nombre
              <input className={campo} name="nombre" defaultValue={entidad?.nombre ?? ''} maxLength={200} />
            </label>
            <label className="block text-sm sm:col-span-2">
              Dirección
              <input className={campo} name="direccion" defaultValue={entidad?.direccion ?? ''} maxLength={250} />
            </label>
            <label className="block text-sm">
              Persona de contacto
              <input className={campo} name="contactoNombre" defaultValue={entidad?.contactoNombre ?? ''}
                maxLength={150} />
            </label>
            <label className="block text-sm">
              Correo de contacto
              <input className={campo} name="contactoCorreo" type="email"
                defaultValue={entidad?.contactoCorreo ?? ''} maxLength={150} />
            </label>
            <label className="block text-sm">
              Teléfono de contacto
              <input className={campo} name="contactoTelefono" type="tel"
                defaultValue={entidad?.contactoTelefono ?? ''} maxLength={30} />
            </label>
          </div>
        </fieldset>

        <fieldset className="grid gap-3 sm:grid-cols-2">
          <legend className="mb-2 font-semibold">Tutores</legend>
          <label className="block text-sm">
            Tutor empresarial
            <input className={campo} name="tutorEmpresarial" defaultValue={tramite.tutorEmpresarial ?? ''}
              maxLength={150} />
          </label>
          <label className="block text-sm">
            Tutor académico
            <input className={campo} name="tutorAcademico" defaultValue={tramite.tutorAcademico ?? ''}
              maxLength={150} />
          </label>
        </fieldset>

        <fieldset className="grid gap-3 sm:grid-cols-3">
          <legend className="mb-2 font-semibold">Duración</legend>
          <label className="block text-sm">
            Fecha de inicio
            <input className={campo} name="fechaInicio" type="date" defaultValue={tramite.fechaInicio ?? ''} />
          </label>
          <label className="block text-sm">
            Fecha de fin
            <input className={campo} name="fechaFin" type="date" defaultValue={tramite.fechaFin ?? ''} />
          </label>
          <label className="block text-sm">
            Horas
            <input className={campo} name="horas" type="number" min={1} step={1}
              defaultValue={tramite.horas ?? ''} />
          </label>
        </fieldset>

        <p className="text-sm text-slate-600">
          {tramite.estado === 'BORRADOR'
            ? 'Puedes guardar aunque falten datos y continuar después.'
            : 'Al corregir la solicitud, los datos obligatorios no pueden quedar vacíos.'}
        </p>
        {error && <p role="alert" className="text-sm text-red-700">{error}</p>}
        <div className="flex flex-wrap gap-2">
          <button type="submit" className={botonPrincipal} disabled={desactualizado}>
            {guardando ? 'Guardando…' : 'Guardar cambios'}
          </button>
          {desactualizado && (
            <button type="button" className={boton} onClick={alRecargar}>Cargar datos actuales</button>
          )}
        </div>
      </fieldset>
    </form>
  )
}

function validar(datos: DatosBorrador): string | null {
  if (datos.entidad && (!datos.entidad.identificacion || !datos.entidad.nombre)) {
    return 'Para registrar la entidad completa al menos el RUC o la cédula y el nombre.'
  }
  if (datos.fechaInicio && datos.fechaFin && datos.fechaFin <= datos.fechaInicio) {
    return 'La fecha de fin debe ser posterior a la fecha de inicio.'
  }
  return null
}

function leerFormulario(campos: FormData): DatosBorrador {
  const texto = (nombre: string) => {
    const valor = String(campos.get(nombre) ?? '').trim()
    return valor === '' ? null : valor
  }
  const horas = texto('horas')
  return {
    entidad: leerEntidad(texto),
    tutorEmpresarial: texto('tutorEmpresarial'),
    tutorAcademico: texto('tutorAcademico'),
    fechaInicio: texto('fechaInicio'),
    fechaFin: texto('fechaFin'),
    horas: horas === null ? null : Number(horas),
  }
}

/** La entidad se omite solo si todos sus campos están vacíos; si no, el backend exige identificación y nombre. */
function leerEntidad(texto: (nombre: string) => string | null): EntidadReceptora | null {
  const entidad = {
    identificacion: texto('identificacion') ?? '',
    nombre: texto('nombre') ?? '',
    direccion: texto('direccion'),
    contactoNombre: texto('contactoNombre'),
    contactoCorreo: texto('contactoCorreo'),
    contactoTelefono: texto('contactoTelefono'),
  }
  const vacia = Object.values(entidad).every((valor) => !valor)
  return vacia ? null : entidad
}

function mensajeDeError(error: unknown): string {
  if (!(error instanceof ApiError)) return 'No pudimos guardar el borrador. Inténtalo de nuevo.'
  // 400, 404, 409 y 422 traen en "detail" un mensaje pensado para el estudiante.
  if ([400, 404, 409, 422].includes(error.status)) return error.message
  return 'No pudimos guardar el borrador. Inténtalo de nuevo.'
}
