<script setup lang="ts">
import { useRoute, useRouter } from 'vue-router'
import {
  ArrowLeft,
  BadgeCheck,
  FileCheck2,
  Flag,
  LayoutDashboard,
  Scale
} from '@lucide/vue'

const route = useRoute()
const router = useRouter()

const links = [
  { name: 'admin-dashboard', label: '运营看板', icon: LayoutDashboard },
  { name: 'admin-verifications', label: '实名审核', icon: BadgeCheck },
  { name: 'admin-content-reviews', label: '内容审核', icon: FileCheck2 },
  { name: 'admin-reports', label: '举报处理', icon: Flag },
  { name: 'admin-disputes', label: '履约争议', icon: Scale }
] as const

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
          <span class="admin-brand__stamp mono" aria-hidden="true">CB</span>
          <span class="admin-brand__copy">
            <span class="admin-brand__name">CampusBridge</span>
            <span class="admin-brand__tag mono">ADMIN CONSOLE</span>
          </span>
        </router-link>

        <nav class="admin-nav" aria-label="管理导航">
          <template v-for="item in links" :key="item.name">
            <router-link
              v-if="router.hasRoute(item.name)"
              :to="{ name: item.name }"
              class="admin-nav__item"
              :class="{ 'is-active': isActive(item.name) }"
            >
              <component :is="item.icon" :size="16" aria-hidden="true" />
              <span>{{ item.label }}</span>
            </router-link>
          </template>
        </nav>
      </div>

      <div class="admin-rail__footer">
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
  grid-template-columns: 232px minmax(0, 1fr);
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
  border-right: 1.5px solid var(--color-border-ink);
}

.admin-rail__top {
  display: grid;
  gap: 20px;
}

.admin-brand {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 4px 6px 14px;
  border-bottom: 1px solid var(--color-border);
}

.admin-brand__stamp {
  width: 30px;
  height: 30px;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  background: var(--color-brand);
  color: var(--color-text-on-primary);
  border: 1.5px solid var(--color-border-ink);
  border-radius: var(--radius-sm);
  box-shadow: 2px 2px 0 var(--color-border-ink);
  font-size: 0.78rem;
  font-weight: 700;
}

.admin-brand__copy {
  display: grid;
  line-height: 1.15;
}

.admin-brand__name {
  font-size: 0.96rem;
  font-weight: 700;
  color: var(--color-text);
}

.admin-brand__tag {
  font-size: 0.64rem;
  color: var(--color-text-muted);
  letter-spacing: 0.06em;
}

.admin-nav {
  display: grid;
  gap: 6px;
}

.admin-nav__item {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 9px 12px;
  font-size: var(--font-size-sm);
  font-weight: 500;
  color: var(--color-text-secondary);
  border: 1.5px solid transparent;
  border-radius: var(--radius-control);
  transition: background-color var(--transition-fast), color var(--transition-fast), border-color var(--transition-fast);
}

.admin-nav__item:hover {
  background: rgba(251, 249, 242, 0.65);
  color: var(--color-text);
}

.admin-nav__item.is-active {
  background: var(--color-surface);
  color: var(--color-brand);
  font-weight: 700;
  border-color: var(--color-border-ink);
  box-shadow: var(--shadow-sm);
}

.admin-rail__footer {
  padding-top: 14px;
  border-top: 1px solid var(--color-border);
}

.admin-back-link {
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 8px 12px;
  font-size: var(--font-size-sm);
  font-weight: 500;
  color: var(--color-text);
  background: var(--color-surface);
  border: 1.5px solid var(--color-border-ink);
  border-radius: var(--radius-control);
  box-shadow: var(--shadow-sm);
  transition: background-color var(--transition-fast), transform var(--transition-fast);
}

.admin-back-link:hover {
  background: var(--color-surface-hover);
}

.admin-back-link:active {
  transform: translate(1px, 1px);
  box-shadow: none;
}

.admin-content {
  min-width: 0;
  padding: 24px clamp(16px, 3.5vw, 32px) 48px;
}

.admin-content__inner {
  width: min(100%, 1080px);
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
    gap: 12px;
    border-right: none;
    border-bottom: 1.5px solid var(--color-border-ink);
  }

  .admin-rail__top {
    gap: 10px;
  }

  .admin-brand {
    padding-bottom: 8px;
  }

  .admin-nav {
    display: flex;
    overflow-x: auto;
    gap: 6px;
    padding-bottom: 2px;
  }

  .admin-nav__item {
    white-space: nowrap;
    padding: 7px 11px;
  }

  .admin-rail__footer {
    padding-top: 8px;
  }

  .admin-back-link {
    display: inline-flex;
  }
}
</style>
