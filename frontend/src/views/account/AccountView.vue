<script setup lang="ts">
import { computed } from 'vue'
import { useRoute } from 'vue-router'
import ProfileEditor from '@/components/account/ProfileEditor.vue'
import VerificationPanel from '@/components/account/VerificationPanel.vue'
import SecuritySettings from '@/components/account/SecuritySettings.vue'
import CreditHistory from '@/components/account/CreditHistory.vue'
import BlockList from '@/components/chat/BlockList.vue'
import MyShell from '@/components/account/MyShell.vue'

const route = useRoute()
const section = computed(() => {
  switch (route.query.section) {
    case 'verification': return { title: '校园实名', component: VerificationPanel }
    case 'email':
    case 'password':
    case 'security': return { title: '账号安全', component: SecuritySettings }
    case 'credit': return { title: '信用记录', component: CreditHistory }
    case 'blocks': return { title: '黑名单', component: BlockList }
    default: return { title: '个人资料', component: ProfileEditor }
  }
})
</script>
<template>
  <MyShell>
    <h1 class="mine-head__title">{{ section.title }}</h1>
    <article class="paper-surface settings-card"><component :is="section.component" /></article>
  </MyShell>
</template>
<style scoped>
.settings-card { padding: 24px clamp(16px, 3vw, 28px) 28px; }
</style>
