import { afterEach } from 'vitest'

if (typeof window !== 'undefined' && !window.matchMedia) {
  window.matchMedia = () => ({
    matches: false,
    addEventListener() {},
    removeEventListener() {},
    addListener() {},
    removeListener() {},
  })
}

afterEach(() => {
  document.body.innerHTML = ''
})
