<script setup lang="ts">
import { computed } from 'vue'
import { useRoute, useRouter, type RouteLocationRaw } from 'vue-router'
import { ArrowLeft } from '@lucide/vue'

defineProps<{ fallback: RouteLocationRaw; label: string; iconOnly?: boolean }>()
const router = useRouter()
const route = useRoute()
const previous = computed(() => {
  // Reading the current route also refreshes the browser-history entry after navigation.
  void route.fullPath
  const back = router.options.history.state.back
  if (typeof back !== 'string' || !/^\/(?![/\\])/.test(back)) return undefined
  const target = router.resolve(back)
  if (target.meta.admin !== route.meta.admin) return undefined
  return target.name && target.name !== 'not-found' && !['login', 'register', 'reset-password'].includes(String(target.name)) ? back : undefined
})

const previousLabel = computed(() => {
  if (!previous.value) return
  const labels: Record<string, string> = {
    'my-tasks': '我的任务', 'task-detail': '任务详情', 'task-candidates': '申请人',
    'dispute-detail': '平台处理详情',
    discovery: '发现', agent: '校园助手'
  }
  const target = router.resolve(previous.value)
  if (target.name === 'messages') return target.query.tab === 'notifications' ? '通知' : '私信'
  return labels[String(target.name)] || '上一页'
})

function goBack(event: MouseEvent) {
  if (event.ctrlKey || event.metaKey || event.shiftKey || event.altKey || event.button !== 0) return
  event.preventDefault()
  if (previous.value) router.back()
  else void router.push((event.currentTarget as HTMLAnchorElement).getAttribute('href') || '/')
}
</script>

<template>
  <a class="crumb-back" :href="previous || router.resolve(fallback).href" @click="goBack">
    <ArrowLeft :size="iconOnly ? 18 : 15" aria-hidden="true" />
    <span :class="{ 'sr-only': iconOnly }">{{ previousLabel ? '返回' + previousLabel : label }}</span>
  </a>
</template>
