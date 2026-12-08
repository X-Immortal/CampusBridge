<script setup lang="ts">
import BrandMark from '@/components/shared/BrandMark.vue'
import { ArrowLeft } from '@lucide/vue'
import StyleSwitcher from '@/components/shared/StyleSwitcher.vue'
</script>

<template>
  <div class="auth-page">
    <header class="auth-header">
      <router-link class="auth-brand" to="/" aria-label="CampusBridge 首页">
        <BrandMark />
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
