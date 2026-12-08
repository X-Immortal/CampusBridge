<script setup lang="ts">
import { ArrowLeft } from '@lucide/vue'
import StyleSwitcher from '@/components/shared/StyleSwitcher.vue'
</script>

<template>
  <div class="auth-page">
    <header class="auth-header">
      <router-link class="auth-brand" to="/" aria-label="CampusBridge 首页">
        <span class="auth-brand__mark" aria-hidden="true">
          <span class="auth-brand__stamp mono">CB</span>
          <svg class="auth-brand__svg" viewBox="0 0 28 28" width="28" height="28" fill="none">
            <rect width="28" height="28" rx="7" fill="currentColor" />
            <path d="M7.5 19.5V11.2L14 7.5L20.5 11.2V19.5" stroke="#fff" stroke-width="1.9" stroke-linejoin="round" />
            <path d="M11 19.5V14.8C11 13.4 12.3 12.3 14 12.3C15.7 12.3 17 13.4 17 14.8V19.5" stroke="#fff" stroke-width="1.9" stroke-linecap="round" />
          </svg>
        </span>
        <span class="auth-brand__copy">
          <span class="auth-brand__name">CampusBridge</span>
          <span class="auth-brand__tag mono">CAMPUS AID</span>
        </span>
      </router-link>

      <div class="auth-header__right">
        <StyleSwitcher />
        <router-link class="auth-back" to="/">
          <ArrowLeft :size="15" aria-hidden="true" />
          <span>返回广场</span>
        </router-link>
      </div>
    </header>

    <main class="auth-main">
      <router-view />
    </main>
  </div>
</template>

<style scoped>
.auth-page {
  min-height: 100vh;
  min-height: 100svh;
  display: flex;
  flex-direction: column;
}

.auth-header {
  width: min(1040px, calc(100% - 48px));
  margin-inline: auto;
  padding: 22px 0;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
}

.auth-brand {
  display: inline-flex;
  align-items: center;
  gap: 10px;
  flex-shrink: 0;
}

.auth-brand__mark {
  display: inline-flex;
  color: var(--color-brand);
}

.auth-brand__stamp {
  display: none;
  width: 30px;
  height: 30px;
  align-items: center;
  justify-content: center;
  background: var(--color-brand);
  color: var(--color-text-on-primary);
  border: 1.5px solid var(--color-border-ink);
  border-radius: var(--radius-sm);
  box-shadow: 2px 2px 0 var(--color-border-ink);
  font-size: 0.78rem;
  font-weight: 700;
  letter-spacing: 0.04em;
}

.auth-brand__svg {
  display: block;
}

:root[data-style='retro'] .auth-brand__stamp {
  display: inline-flex;
}

:root[data-style='retro'] .auth-brand__svg {
  display: none;
}

.auth-brand__copy {
  display: grid;
  line-height: 1.12;
}

.auth-brand__name {
  font-size: 1.02rem;
  font-weight: 700;
  letter-spacing: -0.025em;
  color: var(--color-text);
}

.auth-brand__tag {
  font-size: 0.64rem;
  font-weight: 600;
  letter-spacing: 0.07em;
  color: var(--color-text-muted);
  margin-top: 2px;
}

.auth-header__right {
  display: flex;
  align-items: center;
  gap: 12px;
}

.auth-back {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  height: 32px;
  padding: 0 10px;
  font-size: var(--font-size-sm);
  font-weight: 500;
  color: var(--color-text-secondary);
  border-radius: var(--radius-control);
  border: 1px solid transparent;
  transition: color var(--transition-fast), background-color var(--transition-fast), border-color var(--transition-fast);
}

.auth-back:hover {
  color: var(--color-brand);
  background: var(--color-surface);
  border-color: var(--color-border);
}

:root[data-style='retro'] .auth-back {
  background: var(--color-surface);
  border: 1.5px solid var(--color-border-ink);
  box-shadow: var(--shadow-xs);
}

:root[data-style='retro'] .auth-back:hover {
  background: var(--color-surface-hover);
  border-color: var(--color-border-ink);
}

.auth-main {
  flex: 1;
  display: grid;
  place-items: center;
  padding: 16px 16px 72px;
}

@media (max-width: 640px) {
  .auth-header {
    width: calc(100% - 32px);
    padding: 16px 0;
  }

  .auth-brand__tag {
    display: none;
  }

  .auth-main {
    align-items: start;
    padding: 20px 16px 40px;
  }
}
</style>
