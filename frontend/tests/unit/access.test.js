import { describe, expect, it } from 'vitest'
import { resolveFirstAuthorizedRoute } from '../../src/access'

describe('resolveFirstAuthorizedRoute', () => {
  it('uses the dashboard when the user has dashboard permission', () => {
    expect(
      resolveFirstAuthorizedRoute({
        permissions: ['dashboard:view', 'quality:view'],
      }),
    ).toBe('/dashboard')
  })

  it('uses the first permitted business page when dashboard is unavailable', () => {
    expect(
      resolveFirstAuthorizedRoute({
        permissions: ['warehouse:view', 'quality:view'],
      }),
    ).toBe('/warehouse')
  })

  it('uses the no-access page when the user has no business permission', () => {
    expect(resolveFirstAuthorizedRoute({ permissions: [] })).toBe('/no-access')
  })
})
