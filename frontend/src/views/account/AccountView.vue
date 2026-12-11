<script setup lang="ts">
import { computed } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { BadgeCheck, KeyRound, Mail, UserRound } from '@lucide/vue'
import ProfileEditor from '@/components/account/ProfileEditor.vue'
import VerificationPanel from '@/components/account/VerificationPanel.vue'
import EmailSettings from '@/components/account/EmailSettings.vue'
import PasswordSettings from '@/components/account/PasswordSettings.vue'
import MyShell from '@/components/account/MyShell.vue'

const route = useRoute()
const router = useRouter()

const navItems = [
  { key: 'profile', label: '个人资料', icon: UserRound },
  { key: 'verification', label: '实名认证', icon: BadgeCheck },
  { key: 'email', label: '登录邮箱', icon: Mail },
  { key: 'password', label: '修改密码', icon: KeyRound }
] as const

type SectionKey = typeof navItems[number]['key']
const validKeys = new Set<string>(navItems.map(item => item.key))

const section = computed<SectionKey>({
  get: () => typeof route.query.section === 'string' && validKeys.has(route.query.section) ? route.query.section as SectionKey : 'profile',
  set: (value) => { void router.replace({ query: { ...route.query, section: value } }) }
})

</script>

<template>
  <MyShell>
    <h1 class="mine-head__title">账户设置</h1>

    <div class="mine-tabs" role="tablist" aria-label="设置分组">
      <button
        v-for="item in navItems"
        :key="item.key"
        type="button"
        role="tab"
        class="mine-tab"
        :class="{ 'is-active': section === item.key }"
        :aria-selected="section === item.key"
        @click="section = item.key"
      >
        <component :is="item.icon" :size="14" aria-hidden="true" />
        {{ item.label }}
      </button>
    </div>

    <article class="paper-surface settings-card">
      <ProfileEditor v-if="section === 'profile'" />
      <VerificationPanel v-else-if="section === 'verification'" />
      <EmailSettings v-else-if="section === 'email'" />
      <PasswordSettings v-else />
    </article>
  </MyShell>
</template>

<style scoped>
.settings-card {
  padding: 24px clamp(18px, 3vw, 28px) 28px;
}
</style>
