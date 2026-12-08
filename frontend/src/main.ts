import { createApp, watch } from 'vue'
import { createPinia } from 'pinia'
import 'element-plus/dist/index.css'
import '@/styles/tokens.css'
import '@/styles/themes/retro.css'
import '@/styles/themes/modern.css'
import '@/styles/base.css'
import '@/styles/element.css'
import '@/styles/layout.css'
import App from './App.vue'
import { createCampusRouter } from './router'
import { configureSession } from './api/http'
import { useSessionStore } from './stores/session'
import { initUiStyle } from './composables/theme'

initUiStyle()

// Retire credentials persisted by the previous frontend.
try {
  localStorage.removeItem('campusbridge.auth')
  localStorage.removeItem('campusbridge.rememberedLogin')
} catch { /* Storage may be disabled. */ }

const pinia = createPinia()
const session = useSessionStore(pinia)
const router = createCampusRouter(session)

function promptLogin() {
  const route = router.currentRoute.value
  if (router.hasRoute('login') && route.name !== 'login') {
    void router.replace({ name: 'login', query: { redirect: route.fullPath } })
  }
}

configureSession({
  token: () => session.accessToken,
  version: () => session.sessionVersion,
  isCurrent: session.isCurrent,
  renewSession: session.renewSession,
  expire: session.expire
})

watch(() => session.sessionVersion, (version) => {
  if (version.startsWith('expired:')) promptLogin()
})
session.listenForSessionChanges(() => {
  const route = router.currentRoute.value
  if (route.meta.admin && session.identity && !session.isAdmin) void router.replace('/')
  else if (route.meta.auth && !session.identity) promptLogin()
})

createApp(App)
  .use(pinia)
  .use(router)
  .mount('#app')
