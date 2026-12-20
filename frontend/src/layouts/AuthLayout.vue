<script setup lang="ts">
import { ArrowLeft } from '@lucide/vue'
import BrandLogo from '@/components/shared/BrandLogo.vue'
</script>

<template>
  <main class="auth-page">
    <BrandLogo />
    <router-view />
    <router-link class="auth-back" to="/">
      <ArrowLeft :size="16" aria-hidden="true" />返回发现
    </router-link>
  </main>
</template>

<style scoped>
.auth-page {
  --brand-logo-scale: 1.25;
  min-height: 100svh;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  padding: 28px 16px 36px;
}

.brand-logo { margin-bottom: 28px; }
.auth-back {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  margin-top: 16px;
  padding: 8px 12px;
  color: var(--color-text-secondary);
  font-size: 0.875rem;
  border-radius: var(--radius-control);
  transition: color var(--transition-fast);
}
.auth-back:hover { color: var(--color-brand); }

@media (max-width: 520px), (max-height: 730px) {
  .auth-page { --brand-logo-scale: 1.1; padding-block: 20px; }
  .brand-logo { margin-bottom: 20px; }
  .auth-back { margin-top: 10px; }
}
</style>
