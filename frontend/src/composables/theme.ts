import { readonly, ref } from 'vue'

export type UiStyle = 'retro' | 'modern'

const STORAGE_KEY = 'campusbridge.uiStyle'
const DEFAULT_STYLE: UiStyle = 'retro'

function readStoredStyle(): UiStyle {
  try {
    const raw = localStorage.getItem(STORAGE_KEY)
    if (raw === 'retro' || raw === 'modern') return raw
  } catch {
    // Ignore storage access errors in restricted browsing modes.
  }
  return DEFAULT_STYLE
}

const currentStyle = ref<UiStyle>(readStoredStyle())

function applyStyle(style: UiStyle) {
  if (typeof document !== 'undefined') {
    document.documentElement.dataset.style = style
    const icon = document.querySelector<HTMLLinkElement>('link[rel="icon"]')
    if (icon) icon.href = `${import.meta.env.BASE_URL}favicon-${style}.svg`
  }
}

export function initUiStyle() {
  const style = readStoredStyle()
  currentStyle.value = style
  applyStyle(style)
}

export function useUiStyle() {
  function setStyle(style: UiStyle) {
    currentStyle.value = style
    applyStyle(style)
    try {
      localStorage.setItem(STORAGE_KEY, style)
    } catch {
      // Ignore storage quota / privacy mode errors.
    }
  }

  function toggleStyle() {
    setStyle(currentStyle.value === 'retro' ? 'modern' : 'retro')
  }

  return {
    style: readonly(currentStyle),
    setStyle,
    toggleStyle
  }
}
