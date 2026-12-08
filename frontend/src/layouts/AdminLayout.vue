<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import {
  ArrowLeft,
  BadgeCheck,
  FileCheck2,
  Flag,
  LayoutDashboard,
  Scale
} from '@lucide/vue'
import { dashboardTodos } from '@/api/admin'
import type { Schema } from '@/api/types'
import StyleSwitcher from '@/components/shared/StyleSwitcher.vue'

type TodoType = NonNullable<Schema<'DashboardTodo'>['type']>

const route = useRoute()
const router = useRouter()
const todoCounts = ref<Partial<Record<TodoType, number>>>({})

const links: { name: string; label: string; icon: typeof LayoutDashboard; todoType?: TodoType }[] = [
  { name: 'admin-dashboard', label: '运营看板', icon: LayoutDashboard },
  { name: 'admin-verifications', label: '实名审核', icon: BadgeCheck, todoType: 'VERIFICATION' },
  { name: 'admin-content-reviews', label: '内容审核', icon: FileCheck2, todoType: 'CONTENT_REVIEW' },
  { name: 'admin-reports', label: '举报处理', icon: Flag, todoType: 'REPORT' },
  { name: 'admin-disputes', label: '履约争议', icon: Scale, todoType: 'DISPUTED_TASK' }
]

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
  if (name === 'admin-reports') return current.startsWith('admin-report')
  if (name === 'admin-disputes') return current.startsWith('admin-dispute')
  return current === name
}
</script>

<template>
  <div class="admin-shell">
    <aside class="admin-rail">
      <div class="admin-rail__top">
        <router-link class="admin-brand" to="/admin">
          <span class="admin-brand__mark" aria-hidden="true">
            <svg viewBox="0 0 28 28" width="28" height="28" fill="none">
              <rect width="28" height="28" rx="7" fill="currentColor" />
              <path d="M7.5 19.5V11.2L14 7.5L20.5 11.2V19.5" stroke="#fff" stroke-width="1.9" stroke-linejoin="round" />
              <path d="M11 19.5V14.8C11 13.4 12.3 12.3 14 12.3C15.7 12.3 17 13.4 17 14.8V19.5" stroke="#fff" stroke-width="1.9" stroke-linecap="round" />
            </svg>
          </span>
          <span class="admin-brand__copy">
            <span class="admin-brand__name">CampusBridge</span>
            <span class="admin-brand__sub">治理管理后台</span>
          </span>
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
        <StyleSwitcher block />
        <router-link class="admin-back-link" to="/">
          <ArrowLeft :size="15" aria-hidden="true" />
          <span>返回用户端</span>
        </router-link>
      </div>
    </aside>

    <main class="admin-content">
      <div class="admin-content__inner">
        <router-view />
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
  background: var(--color-shell);
  border-right: var(--shell-border);
}

.admin-rail__top {
  display: grid;
  gap: 16px;
}

.admin-brand {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 4px 6px 14px;
  border-bottom: 1px solid var(--color-border-soft);
}

.admin-brand__mark {
  display: inline-flex;
  color: var(--color-brand);
}

.admin-brand__copy {
  display: grid;
  line-height: 1.2;
}

.admin-brand__name {
  font-size: 0.96rem;
  font-weight: 700;
  letter-spacing: -0.02em;
  color: var(--color-text);
}

.admin-brand__sub {
  font-size: var(--font-size-xs);
  color: var(--color-text-muted);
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

:root[data-style='retro'] .admin-summary-pill {
  border: 1.5px solid var(--color-border-ink);
  box-shadow: var(--shadow-xs);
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
  border: 1.5px solid transparent;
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
  background: var(--color-brand-soft);
  color: var(--color-brand);
  font-weight: 600;
}

:root[data-style='retro'] .admin-nav__item.is-active {
  background: var(--color-surface);
  color: var(--color-brand);
  font-weight: 700;
  border-color: var(--color-border-ink);
  box-shadow: var(--shadow-xs);
}

.admin-nav__badge {
  min-width: 20px;
  height: 20px;
  padding: 0 6px;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  border-radius: var(--radius-pill);
  font-size: 0.7rem;
  font-weight: 700;
  background: var(--color-brand);
  color: #fff;
}

:root[data-style='retro'] .admin-nav__badge {
  border-radius: var(--radius-sm);
  border: 1px solid var(--color-border-ink);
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
  border: 1px solid var(--color-border);
  border-radius: var(--radius-control);
  transition: background-color var(--transition-fast), color var(--transition-fast), border-color var(--transition-fast);
}

:root[data-style='retro'] .admin-back-link {
  border: 1.5px solid var(--color-border-ink);
  box-shadow: var(--shadow-xs);
}

.admin-back-link:hover {
  background: var(--color-surface-hover);
  color: var(--color-brand);
  border-color: var(--color-brand-border);
}

.admin-content {
  min-width: 0;
  padding: 24px clamp(16px, 3vw, 32px) 56px;
}

.admin-content__inner {
  width: min(100%, 1120px);
  margin-inline: auto;
}

.admin-content :deep(.admin-filter) {
  width: 148px;
}

@media (max-width: 860px) {
  .admin-shell {
    grid-template-columns: 1fr;
  }

  .admin-rail {
    position: sticky;
    height: auto;
    z-index: 40;
    padding: 12px 16px;
    gap: 10px;
    border-right: none;
    border-bottom: var(--shell-border);
  }

  .admin-rail__top {
    gap: 10px;
  }

  .admin-brand {
    padding-bottom: 8px;
  }

  .admin-summary-pill {
    display: none;
  }

  .admin-nav {
    display: flex;
    overflow-x: auto;
    gap: 6px;
    padding-bottom: 2px;
  }

  .admin-nav__item {
    white-space: nowrap;
    padding: 7px 12px;
  }

  .admin-rail__footer {
    display: flex;
    flex-wrap: wrap;
    align-items: center;
    justify-content: space-between;
    gap: 8px;
    padding-top: 8px;
  }

  .admin-rail__footer :deep(.style-switcher--block) {
    width: auto;
  }

  .admin-back-link {
    display: inline-flex;
  }
}
</style>
