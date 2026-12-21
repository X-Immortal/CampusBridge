<script setup lang="ts">
export type SkeletonLayout = 'text' | 'feed' | 'article' | 'list' | 'people' | 'chat' | 'table' | 'form'
withDefaults(defineProps<{ layout?: SkeletonLayout }>(), { layout: 'text' })
</script>

<template>
  <div class="load-skeleton" :class="layout" role="status" aria-label="正在加载" aria-busy="true">
    <template v-if="layout === 'article' || layout === 'feed'">
      <div v-for="i in layout === 'feed' ? 2 : 1" :key="i" aria-hidden="true" class="story">
        <div class="row">
          <span class="avatar" />
          <div class="lines"><span /><span /></div>
        </div>
        <span class="heading" />
        <div class="lines"><span /><span v-if="layout === 'article'" /><span /></div>
      </div>
    </template>
    <template v-else-if="layout === 'form'">
      <div v-for="i in 3" :key="i" class="lines" aria-hidden="true"><span /><span /></div>
    </template>
    <div v-else-if="layout === 'text'" class="lines" aria-hidden="true"><span /><span /></div>
    <template v-else>
      <div v-for="i in layout === 'table' ? 5 : 3" :key="i" class="row" aria-hidden="true">
        <template v-if="layout === 'table'"><span v-for="column in 4" :key="column" /></template>
        <template v-else>
          <span v-if="layout !== 'list'" class="avatar" />
          <span v-if="layout === 'chat'" class="bubble" />
          <div v-else class="lines"><span /><span /></div>
        </template>
      </div>
    </template>
  </div>
</template>

<style scoped>
.load-skeleton, .story, .lines { display: grid; gap: 12px; }
.load-skeleton { padding: 20px; gap: 26px; }
.load-skeleton.chat { padding: 0; }
.row { display: flex; gap: 12px; align-items: center; }
span {
  display: block;
  height: 11px;
  border-radius: 5px;
  background: var(--color-surface-active);
}
.lines { flex: 1; }
.lines span:last-child { width: 64%; }
.row .lines span:first-child { width: 42%; }
.row .lines span:last-child { width: 84%; }
.list .row .lines span:first-child { width: 82%; height: 14px; }
.list .row .lines span:last-child { width: 57%; }
.story .row { max-width: 196px; }
.heading { width: 76%; height: 18px; margin-block: 6px; }
.article .heading { height: 24px; }
.avatar { flex: none; width: 38px; height: 38px; border-radius: 50%; }
.form .lines span:first-child { width: 6em; }
.form .lines span:last-child { height: 36px; width: 100%; }
.table .row span { flex: 1; }
.table .row span:first-child { flex: 2; }
.chat .row:nth-child(even) { flex-direction: row-reverse; }
.chat span { background: var(--color-border); }
.bubble { height: 38px; width: 44%; border-radius: var(--radius-bubble-in); }
.chat .row:nth-child(even) .bubble { width: 30%; border-radius: var(--radius-bubble-out); }
@media (prefers-reduced-motion: no-preference) {
  .load-skeleton { animation: pulse 1.6s ease-in-out infinite; }
  @keyframes pulse { 50% { opacity: .45; } }
}
</style>
