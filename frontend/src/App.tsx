import { BrowserRouter, Navigate, Route, Routes } from 'react-router-dom'
import { ProtectedRoute } from './auth/ProtectedRoute'
import { rutaInicioDe } from './auth/rutas'
import { useAuth } from './auth/useAuth'
import { MainLayout } from './layouts/MainLayout'
import { LoginPage } from './pages/LoginPage'
import { ChangePasswordPage } from './pages/ChangePasswordPage'
import { NoAutorizadoPage } from './pages/NoAutorizadoPage'
import { AdminPage } from './pages/admin/AdminPage'
import { MisTramitesPage } from './pages/estudiante/MisTramitesPage'
import { NotificacionesPage } from './pages/notificaciones/NotificacionesPage'
import { TramitePage } from './pages/estudiante/TramitePage'
import { BandejaPage } from './pages/secretario/BandejaPage'
import { RevisionSolicitudPage } from './pages/secretario/RevisionSolicitudPage'
import { TramitesPage } from './pages/secretario/TramitesPage'
import { AvalesPendientesPage } from './pages/subdecano/AvalesPendientesPage'
import { FirmaAvalPage } from './pages/subdecano/FirmaAvalPage'

function Inicio() {
  const { usuario } = useAuth()
  if (!usuario) return <Navigate to="/login" replace />
  const destino = usuario.debeCambiarPassword ? '/cambiar-contrasena' : rutaInicioDe(usuario.roles)
  return <Navigate to={destino} replace />
}

export default function App() {
  const { restaurando } = useAuth()

  if (restaurando) {
    return <p role="status" className="p-6">Comprobando sesión…</p>
  }

  return (
    <BrowserRouter>
      <Routes>
        <Route path="/login" element={<LoginPage />} />
        <Route path="/no-autorizado" element={<NoAutorizadoPage />} />
        <Route path="/" element={<Inicio />} />

        <Route element={<ProtectedRoute passwordChange />}>
          <Route element={<MainLayout />}>
            <Route path="/cambiar-contrasena" element={<ChangePasswordPage />} />
          </Route>
        </Route>
        <Route element={<ProtectedRoute />}>
          <Route element={<MainLayout />}>
            <Route path="/notificaciones" element={<NotificacionesPage />} />
            <Route element={<ProtectedRoute roles={['ESTUDIANTE']} />}>
              <Route path="/estudiante" element={<MisTramitesPage />} />
              <Route path="/estudiante/tramites/:id" element={<TramitePage />} />
            </Route>
            <Route element={<ProtectedRoute roles={['SECRETARIO']} />}>
              <Route path="/secretario" element={<BandejaPage />} />
              <Route path="/secretario/tramites" element={<TramitesPage />} />
              <Route path="/secretario/solicitudes/:id" element={<RevisionSolicitudPage />} />
            </Route>
            <Route element={<ProtectedRoute roles={['SUBDECANO']} />}>
              <Route path="/subdecano" element={<AvalesPendientesPage />} />
              <Route path="/subdecano/tramites/:id" element={<FirmaAvalPage />} />
            </Route>
            <Route element={<ProtectedRoute roles={['ADMIN']} />}>
              <Route path="/admin" element={<AdminPage />} />
            </Route>
          </Route>
        </Route>

        <Route path="*" element={<Navigate to="/" replace />} />
      </Routes>
    </BrowserRouter>
  )
}
