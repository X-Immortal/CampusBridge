<script setup lang="ts">
import { computed } from 'vue'
import type { RouteLocationRaw } from 'vue-router'
import { useBrowsing } from '@/stores/browsing'

const props = defineProps<{ to: RouteLocationRaw }>()
const browsing = useBrowsing()
const newTab = computed(() => browsing.opensInNewTab(props.to))
</script>

<template>
  <router-link :to="to" :target="newTab ? '_blank' : undefined" :rel="newTab ? 'noopener' : undefined">
    <slot />
  </router-link>
</template>
