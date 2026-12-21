<script setup lang="ts">
import BrandLogo from '@/components/shared/BrandLogo.vue'
import { computed, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import {
  LogOut,
  ShieldCheck,
  BadgeCheck,
  FileCheck2,
  Flag,
  LayoutDashboard,
  Scale,
  Users
} from '@lucide/vue'
import { useSessionStore } from '@/stores/session'
import { useAction } from '@/composables/useRequest'
import { dashboardTodos } from '@/api/admin'
import type { Schema } from '@/api/types'

type TodoType = NonNullable<Schema<'DashboardTodo'>['type']>

const route = useRoute()
const router = useRouter()
const session = useSessionStore()
const { busy, run } = useAction()
const queues = ['AdminUsersView', 'AdminVerificationQueue', 'AdminContentQueue', 'AdminDisputeQueue', 'AdminReportTargets']

async function logout() {
  if (await run(session.logout)) await router.replace({ name: 'login' })
}

const todoCounts = ref<Partial<Record<TodoType, number>>>({})

const links: { name: string; label: string; icon: typeof LayoutDashboard; todoType?: TodoType }[] = [
  { name: 'admin-dashboard', label: '运营看板', icon: LayoutDashboard },
  { name: 'admin-users', label: '用户管理', icon: Users },
  { name: 'admin-verifications', label: '实名审核', icon: BadgeCheck, todoType: 'VERIFICATION' },
  { name: 'admin-content-reviews', label: '内容审核', icon: FileCheck2, todoType: 'CONTENT_REVIEW' },
  { name: 'admin-reports', label: '举报处理', icon: Flag, todoType: 'REPORT' },
  { name: 'admin-disputes', label: '履约争议', icon: Scale, todoType: 'DISPUTED_TASK' }
]

const todos = computed(() => links.flatMap(item => item.todoType
  ? [{ name: item.name, label: item.label, count: todoCounts.value[item.todoType] }]
  : []))

const totalPending = computed(() =>
  Object.values(todoCounts.value).reduce((sum, value) => sum + (value ?? 0), 0)
)

async function loadTodos() {
  try {
    const items = await dashboardTodos()
    const next: Partial<Record<TodoType, number>> = {}
    for (const item of items) {
      if (item.type) next[item.type] = item.count ?? 0
    }
    todoCounts.value = next
  } catch {
    // Keep previous counts if transient network failure occurs.
  }
}

watch(() => route.fullPath, () => {
  void loadTodos()
}, { immediate: true })

function isActive(name: string) {
  const current = String(route.name ?? '')
  if (name === 'admin-content-reviews') return current.startsWith('admin-content') || current === 'admin-archived-post'
  if (name === 'admin-users') return current === 'admin-users' || current === 'admin-user'
  if (name === 'admin-reports') return current.startsWith('admin-report')
  if (name === 'admin-disputes') return current.startsWith('admin-dispute')
  return current === name
}
</script>

<template>
  <div class="admin-shell">
    <aside class="admin-rail">
      <div class="admin-rail__top">
        <router-link class="admin-brand" to="/admin" aria-label="CampusBridge 管理后台">
          <BrandLogo />
        </router-link>

        <div v-if="totalPending > 0" class="admin-summary-pill">
          <span class="status-dot status-dot--warn" aria-hidden="true" />
          <span>当前共 <strong class="tabular">{{ totalPending }}</strong> 项待处理</span>
        </div>

        <nav class="admin-nav" aria-label="管理导航">
          <template v-for="item in links" :key="item.name">
            <router-link
              v-if="router.hasRoute(item.name)"
              :to="{ name: item.name }"
              class="admin-nav__item"
              :class="{ 'is-active': isActive(item.name) }"
            >
              <span class="admin-nav__left">
                <component :is="item.icon" :size="16" aria-hidden="true" />
                <span>{{ item.label }}</span>
              </span>
              <span
                v-if="item.todoType && (todoCounts[item.todoType] ?? 0) > 0"
                class="admin-nav__badge tabular"
              >
                {{ (todoCounts[item.todoType] ?? 0) > 99 ? '99+' : todoCounts[item.todoType] }}
              </span>
            </router-link>
          </template>
        </nav>
      </div>

      <div class="admin-rail__footer">
        <router-link class="admin-back-link" :to="{ name: 'admin-security' }">
          <ShieldCheck :size="15" aria-hidden="true" />账号安全
        </router-link>
        <button type="button" class="admin-back-link" :disabled="busy" @click="logout">
          <LogOut :size="15" aria-hidden="true" />退出登录
        </button>
      </div>
    </aside>

    <main class="admin-content">
      <div class="admin-content__inner">
        <router-view v-slot="{ Component }">
          <KeepAlive :key="session.sessionVersion" :include="queues">
            <component
              :is="Component"
              :key="route.name"
              v-bind="route.name === 'admin-dashboard' ? { todos } : {}"
              @queue-changed="loadTodos"
            />
          </KeepAlive>
        </router-view>
      </div>
    </main>
  </div>
</template>

<style scoped>
.admin-shell {
  min-height: 100vh;
  display: grid;
  grid-template-columns: 244px minmax(0, 1fr);
}

.admin-rail {
  position: sticky;
  top: 0;
  height: 100vh;
  display: flex;
  flex-direction: column;
  justify-content: space-between;
  gap: 20px;
  padding: 18px 14px;
  background: var(--color-surface);
  border-right: var(--shell-border);
}

.admin-rail__top {
  display: grid;
  grid-template-columns: minmax(0, 1fr);
  gap: 16px;
}

.admin-brand {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 4px 6px 14px;
  border-bottom: 1px solid var(--color-border-soft);
}

.admin-summary-pill {
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 8px 11px;
  background: var(--color-warning-bg);
  border: 1px solid var(--color-warning-border);
  border-radius: var(--radius-control);
  font-size: var(--font-size-xs);
  color: var(--color-warning-text);
}

.admin-nav {
  display: grid;
  gap: 4px;
}

.admin-nav__item {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
  padding: 9px 12px;
  font-size: var(--font-size-sm);
  font-weight: 500;
  color: var(--color-text-secondary);
  border: 1px solid transparent;
  border-radius: var(--radius-control);
  transition: background-color var(--transition-fast), color var(--transition-fast),
    border-color var(--transition-fast), box-shadow var(--transition-fast);
}

.admin-nav__left {
  display: inline-flex;
  align-items: center;
  gap: 10px;
}

.admin-nav__item:hover {
  background: var(--color-surface-hover);
  color: var(--color-text);
}

.admin-nav__item.is-active {
  color: var(--color-brand);
  font-weight: 700;
}

.admin-nav__badge {
  min-width: 20px;
  height: 20px;
  padding: 0 6px;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  border-radius: var(--radius-badge);
  font-size: 0.7rem;
  font-weight: 700;
  background: var(--color-brand);
  color: var(--color-text-on-primary);
}

.admin-rail__footer {
  display: grid;
  gap: 10px;
  padding-top: 14px;
  border-top: 1px solid var(--color-border-soft);
}

.admin-back-link {
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 8px;
  padding: 9px 12px;
  font-size: var(--font-size-sm);
  font-weight: 500;
  color: var(--color-text-secondary);
  background: var(--color-surface);
  border: 1px solid var(--control-border);
  border-radius: var(--radius-control);
  transition: background-color var(--transition-fast), color var(--transition-fast), border-color var(--transition-fast);
}

.admin-back-link.router-link-active,
.admin-back-link:hover {
  background: var(--color-surface-hover);
  color: var(--color-brand);
  border-color: var(--control-border-hover);
}

.admin-content {
  background: var(--color-surface);
  min-width: 0;
  padding: 24px clamp(16px, 3vw, 32px) 56px;
}

.admin-content__inner {
  width: min(100%, 1200px);
  margin-inline: auto;
}

.admin-content :deep(.paper-surface) {
  border: 0;
  box-shadow: none;
}

.admin-content :deep(.admin-filter) {
  width: 148px;
}

@media (max-width: 860px) {
  .admin-shell {
    grid-template-columns: minmax(0, 1fr);
    grid-template-rows: auto 1fr;
  }

  .admin-rail {
    display: grid;
    grid-template-columns: minmax(0, 1fr) auto;
    align-items: center;
    position: static;
    height: auto;
    z-index: 40;
    padding: 12px 16px;
    gap: 10px;
    border-right: none;
    border-bottom: var(--shell-border);
  }

  .admin-rail__top {
    display: contents;
  }

  .admin-brand {
    --brand-logo-scale: 0.82;
    padding: 0;
    border: none;
  }

  .admin-summary-pill {
    display: none;
  }

  .admin-nav {
    grid-column: 1 / -1;
    display: grid;
    grid-template-columns: repeat(3, minmax(0, 1fr));
    gap: 4px;
    padding-bottom: 2px;
  }

  .admin-nav__item {
    gap: 4px;
    white-space: nowrap;
    padding: 7px 5px;
  }

  .admin-nav__left {
    gap: 4px;
  }

  .admin-rail__footer {
    grid-area: 1 / 2;
    display: flex;
    gap: 4px;
    padding: 0;
    border: 0;
  }

  .admin-back-link {
    gap: 4px;
    padding: 8px 5px;
    border-color: transparent;
  }

  .admin-content { padding-top: 18px; }
  .admin-content :deep(.tab-strip) { flex-wrap: wrap; }
}
@media (max-width: 480px) {
  .admin-nav__left svg, .admin-back-link svg { display: none; }
  .admin-nav__item { justify-content: center; padding-inline: 0; }
  .admin-nav__badge { padding-inline: 4px; }
  .admin-content :deep(.tab-strip__btn) { padding-inline: 6px; }
  .admin-content :deep(.surface-bar) { padding: 0; border: 0; box-shadow: none; }
}
@media (max-width: 360px) {
  .admin-brand { --brand-logo-scale: 0.71; }
  .admin-back-link { font-size: var(--font-size-xs); }
  .admin-nav__item { font-size: var(--font-size-xs); }
}
</style>
