<script setup lang="ts">
import MyNav from '@/components/account/MyNav.vue'
</script>

<template>
  <section class="page-detail workspace-layout">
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
</style>
