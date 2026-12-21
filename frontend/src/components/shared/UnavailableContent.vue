<script setup lang="ts">
defineProps<{ heading: string }>()
</script>

<template>
  <section class="unavailable">
    <img src="@/assets/illustrations/lost-boat.svg" alt="" width="320" height="174" />
    <h1>{{ heading }}</h1>
    <router-link to="/" class="el-button el-button--primary">返回发现</router-link>
  </section>
</template>

<style scoped>
.unavailable { text-align: center; padding: 28px 20px 40px; }
img { max-width: 100%; height: auto; }
h1 { margin: 8px 0 24px; font-size: var(--font-size-xl); }
a { min-width: 132px; min-height: 38px; }
</style>
