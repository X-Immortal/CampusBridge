<script setup lang="ts">
import { computed } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { BadgeCheck, KeyRound, Mail, UserRound } from '@lucide/vue'
import ProfileEditor from '@/components/account/ProfileEditor.vue'
import VerificationPanel from '@/components/account/VerificationPanel.vue'
import EmailSettings from '@/components/account/EmailSettings.vue'
import PasswordSettings from '@/components/account/PasswordSettings.vue'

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
  <section class="settings-shell settings-layout">
    <h1 class="sr-only">账户设置</h1>
    <aside class="browse-rail settings-rail" aria-label="账户设置导航">
      <div class="side-panel-rail side-nav">
        <nav class="side-nav__section" role="tablist" aria-label="设置分组">
          <button
            v-for="item in navItems"
            :key="item.key"
            type="button"
            role="tab"
            class="side-nav__item"
            :aria-selected="section === item.key"
            :aria-pressed="section === item.key"
            @click="section = item.key"
          >
            <component :is="item.icon" :size="16" aria-hidden="true" />
            <span>{{ item.label }}</span>
          </button>
        </nav>
      </div>
    </aside>

    <article class="paper-surface settings-card">
      <ProfileEditor v-if="section === 'profile'" />
      <VerificationPanel v-else-if="section === 'verification'" />
      <EmailSettings v-else-if="section === 'email'" />
      <PasswordSettings v-else />
    </article>
  </section>
</template>

<style scoped>
.settings-shell {
  width: min(100%, 1060px);
  margin-inline: auto;
}

.settings-card {
  padding: 24px clamp(18px, 3vw, 28px) 28px;
}

@media (max-width: 860px) {
  .settings-rail .side-nav__section {
    display: flex;
    flex-wrap: wrap;
    gap: 6px;
  }

  .settings-rail .side-nav__item {
    width: auto;
    padding: 6px 12px;
  }
}
</style>
