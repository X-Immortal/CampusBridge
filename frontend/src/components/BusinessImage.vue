<script setup>
import { useAuth } from '../stores/auth'
import { useBusinessImage } from '../composables/useBusinessImage'

const props = defineProps({
  requireAuth: { type: Boolean, default: true },
  src: { type: String, required: true },
  alt: { type: String, default: '业务图片' },
  linkOnly: { type: Boolean, default: false }
})
const { state } = useAuth()
const { imageUrl, error } = useBusinessImage(() => props.src, () => state.token, props.requireAuth)
</script>

<template>
  <a
    v-if="imageUrl"
    :href="imageUrl"
    target="_blank"
    rel="noopener noreferrer"
  >
    <span v-if="linkOnly">{{ alt }}</span>
    <img
      v-else
      :src="imageUrl"
      :alt="alt"
    >
  </a>
  <span
    v-else
    role="status"
  >{{ error || (state.token || !requireAuth ? '图片加载中…' : '请登录后查看图片') }}</span>
</template>

<style scoped>
img { display: block; max-width: 100%; max-height: 320px; object-fit: contain; }
</style>
