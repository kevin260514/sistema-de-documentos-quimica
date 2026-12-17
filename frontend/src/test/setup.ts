import '@testing-library/jest-dom/vitest'
import { cleanup } from '@testing-library/react'
import { afterEach } from 'vitest'
import { clearSession } from '../auth/session'

afterEach(() => {
  cleanup()
  clearSession()
  sessionStorage.clear()
})
