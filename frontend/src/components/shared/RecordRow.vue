<script setup lang="ts">
import { computed } from 'vue'
import type { RouteLocationRaw } from 'vue-router'

/**
 * 「我的」记录行：左边是这件事本身（标题、一句话摘要、元信息），
 * 右边是它的结果（状态、金额、下一步动作）。四个个人记录页共用同一种行，
 * 差异只通过插槽表达，不再各自长成不同的样子。
 */
const props = defineProps<{
  title?: string
  /** 一句话摘要，超长时截断到两行。 */
  description?: string | null
  /** 品类、校区、对方、时间等，按顺序以间隔点分隔。 */
  meta?: (string | number | null | undefined | false)[]
  to?: RouteLocationRaw
}>()

const metaItems = computed(() => (props.meta ?? []).filter((item): item is string | number => item !== null && item !== undefined && item !== false && item !== ''))
</script>

<template>
  <article class="record-row">
    <div class="record-row__main">
      <h2 class="record-row__title">
        <router-link v-if="to" class="card-link" :to="to">{{ title }}</router-link>
        <template v-else>{{ title }}</template>
      </h2>

      <p v-if="description" class="record-row__desc preserve-lines">{{ description }}</p>

      <p v-if="metaItems.length" class="record-row__meta tabular">
        <span v-for="item in metaItems" :key="item">{{ item }}</span>
      </p>

      <slot name="detail" />
    </div>

    <div class="record-row__side">
      <slot name="status" />
      <div class="record-row__result">
        <slot name="amount" />
        <slot name="action" />
      </div>
    </div>
  </article>
</template>

<style scoped>
.record-row {
  /* 标题链接的整行点击层以这一行为边界，不能溢出到上方的 tab 条 */
  position: relative;
  display: grid;
  grid-template-columns: minmax(0, 1fr) auto;
  align-items: center;
  gap: 12px 24px;
  padding: 15px 2px;
}

.record-row + .record-row {
  border-top: 1px solid var(--color-divider);
}

.record-row__main {
  display: grid;
  gap: 4px;
  min-width: 0;
}

.record-row__title {
  margin: 0;
  font-size: 1.02rem;
  font-weight: 650;
  line-height: 1.45;
  letter-spacing: -0.012em;
  color: var(--color-text);
  overflow-wrap: anywhere;
}

.record-row__title a {
  transition: color var(--transition-fast);
}

.record-row:hover .record-row__title a {
  color: var(--color-brand);
}

.record-row__desc {
  margin: 0;
  font-size: var(--font-size-sm);
  line-height: 1.6;
  color: var(--color-text-secondary);
  display: -webkit-box;
  -webkit-box-orient: vertical;
  -webkit-line-clamp: 2;
  overflow: hidden;
  overflow-wrap: anywhere;
}

.record-row__meta {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 4px 12px;
  margin: 1px 0 0;
  font-size: var(--font-size-xs);
  color: var(--color-text-muted);
}

.record-row__side {
  display: grid;
  justify-items: end;
  gap: 6px;
  text-align: right;
  white-space: nowrap;
}

.record-row__result {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  justify-content: flex-end;
  gap: 4px 12px;
}

@media (max-width: 700px) {
  .record-row {
    grid-template-columns: minmax(0, 1fr);
    gap: 8px;
  }

  .record-row__side {
    justify-items: start;
    text-align: left;
  }

  .record-row__result {
    justify-content: flex-start;
  }
}
</style>
