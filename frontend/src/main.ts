import { createApp } from 'vue'
import { createPinia } from 'pinia'
import 'element-plus/es/components/message/style/css'
import 'element-plus/es/components/message-box/style/css'
import 'element-plus/theme-chalk/dark/css-vars.css'
import '@/styles/base.css'
import '@/styles/element.css'
import App from './App.vue'
import { createCampusRouter } from './router'
import { configureSession } from './api/http'
import { useSessionStore } from './stores/session'

// Retire credentials persisted by the previous frontend.
try { localStorage.removeItem('campusbridge.auth') } catch { /* Storage may be disabled. */ }

const pinia = createPinia()
const session = useSessionStore(pinia)
const router = createCampusRouter(session)

configureSession({
  token: () => session.accessToken,
  sessionId: () => session.identity?.sid,
  refresh: session.refresh,
  expire: () => {
    session.clear()
    const route = router.currentRoute.value
    if (router.hasRoute('login') && route.name !== 'login') {
      void router.replace({ name: 'login', query: { redirect: route.fullPath } })
    }
  }
})

createApp(App)
  .use(pinia)
  .use(router)
  .mount('#app')
