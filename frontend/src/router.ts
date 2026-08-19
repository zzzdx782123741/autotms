import { createRouter, createWebHistory } from 'vue-router'
import SystemsView from './views/SystemsView.vue'
import RemoteLoginView from './views/RemoteLoginView.vue'
import CollectionView from './views/CollectionView.vue'
import WaybillsView from './views/WaybillsView.vue'
import MockTmsView from './views/MockTmsView.vue'
import TechnicalView from './views/TechnicalView.vue'
import LoginView from './views/LoginView.vue'
import ExceptionsView from './views/ExceptionsView.vue'
import { api } from './api'

const router = createRouter({
  history: createWebHistory(),
  routes: [
    { path: '/login', component: LoginView, meta: { public: true } },
    { path: '/', component: SystemsView },
    { path: '/systems/:id/login', component: RemoteLoginView },
    { path: '/systems/:id/collection', component: CollectionView },
    { path: '/waybills', component: WaybillsView },
    { path: '/exceptions', component: ExceptionsView },
    { path: '/mock-tms', component: MockTmsView },
    { path: '/technical', component: TechnicalView },
  ],
})

router.beforeEach(async (to) => {
  if (to.meta.public) return true
  try {
    await api.me()
    return true
  } catch {
    return { path: '/login', query: { redirect: to.fullPath } }
  }
})

export default router
