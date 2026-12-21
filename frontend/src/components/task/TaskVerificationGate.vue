<script setup lang="ts">
import { computed } from 'vue'
import { useRoute } from 'vue-router'
import { getMyVerification } from '@/api/account'
import { useRequest } from '@/composables/useRequest'
import LoadState from '@/components/shared/LoadState.vue'

const route = useRoute()
const { data, loading, error, load } = useRequest<Awaited<ReturnType<typeof getMyVerification>>>()
const reload = () => load(getMyVerification)
void reload()

const prompt = computed(() => {
  switch (data.value?.status) {
    case 'PENDING': return { text: '校园实名审核中', action: '查看进度' }
    case 'REJECTED': return { text: '校园实名未通过', action: '查看原因' }
    case 'VERIFIED': return { text: '校园实名已通过', action: '更新实名状态' }
    default: return { text: '完成校园实名后即可保存草稿和发布任务', action: '去实名' }
  }
})
</script>

<template>
  <section class="verification-gate">
    <LoadState :loading="loading" :error="error" @retry="reload">
      <img src="@/assets/illustrations/campus-pass.svg" alt="" width="212" height="118" />
      <h2>{{ prompt.text }}</h2>
      <router-link
        class="el-button el-button--primary"
        :to="{ name: 'account', query: { section: 'verification', resume: route.fullPath } }"
      >{{ prompt.action }}</router-link>
    </LoadState>
  </section>
</template>

<style scoped>
.verification-gate { text-align: center; margin: auto; padding: 32px 18px 40px; }
img { max-width: 100%; height: auto; }
h2 { margin: 12px 0 22px; font-size: 1rem; text-wrap: balance; }
a { min-width: 112px; min-height: 38px; }
</style>
