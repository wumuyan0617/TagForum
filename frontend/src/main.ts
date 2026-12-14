import { createApp } from 'vue'
import { createPinia } from 'pinia'
import App from './App.vue'
import router from './router'
import { UNAUTHORIZED_EVENT, http } from './api/request'
import { installMock } from './mocks'
import { useUserStore } from './stores/user'
import './styles/variables.css'
import './styles/base.css'

const app = createApp(App)

app.use(createPinia())
app.use(router)

// 默认启用 Mock；接真实后端时在 .env.local 里设置 VITE_USE_MOCK=false
if (import.meta.env.VITE_USE_MOCK !== 'false') {
  installMock(http)
}

// token 失效：清本地会话并带 redirect 跳登录页
window.addEventListener(UNAUTHORIZED_EVENT, () => {
  const userStore = useUserStore()
  userStore.reset()
  const current = router.currentRoute.value
  if (current.name === 'login') return
  void router.replace({ name: 'login', query: { redirect: current.fullPath } })
})

app.mount('#app')
