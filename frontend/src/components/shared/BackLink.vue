<script setup lang="ts">
import { computed } from 'vue'
import { useRoute, useRouter, type RouteLocationRaw } from 'vue-router'
import { ArrowLeft } from '@lucide/vue'

defineProps<{ fallback: RouteLocationRaw; label: string }>()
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

function goBack(event: MouseEvent) {
  if (event.ctrlKey || event.metaKey || event.shiftKey || event.altKey || event.button !== 0) return
  event.preventDefault()
  if (previous.value) router.back()
  else void router.push((event.currentTarget as HTMLAnchorElement).getAttribute('href') || '/')
}
</script>

<template>
  <a class="crumb-back" :href="previous || router.resolve(fallback).href" @click="goBack">
    <ArrowLeft :size="15" aria-hidden="true" />
    {{ previous ? '返回上一页' : label }}
  </a>
</template>
