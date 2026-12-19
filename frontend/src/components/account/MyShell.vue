<script setup lang="ts">
import MyNav from '@/components/account/MyNav.vue'
</script>

<template>
  <section class="workspace-layout">
    <MyNav />
    <div class="my-content stack">
      <slot />
    </div>
  </section>
</template>

<style scoped>
.my-content {
  min-width: 0;
}

@media (max-width: 540px) {
  .my-content :deep(.el-pagination) { justify-content: center; }
  .my-content :deep(.el-pagination__total) { display: none; }
  .my-content :deep(.el-pagination :is(button, .el-pager li)) {
    margin-inline: 1px;
    padding-inline: 2px;
    min-width: 28px;
    font-size: var(--font-size-xs);
  }
}
</style>
