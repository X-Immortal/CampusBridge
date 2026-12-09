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
  { key: 'profile', label: '个人资料', subtitle: '头像、昵称、简介、校区与标签', icon: UserRound },
  { key: 'verification', label: '实名认证', subtitle: '校园卡或学生证人工核验，保障双方履约安全', icon: BadgeCheck },
  { key: 'email', label: '登录邮箱', subtitle: '修改用于登录和接收验证码的邮箱地址', icon: Mail },
  { key: 'password', label: '修改密码', subtitle: '定期更新密码以保护账户安全', icon: KeyRound }
] as const

type SectionKey = typeof navItems[number]['key']
const validKeys = new Set<string>(navItems.map(item => item.key))

const section = computed<SectionKey>({
  get: () => typeof route.query.section === 'string' && validKeys.has(route.query.section) ? route.query.section as SectionKey : 'profile',
  set: (value) => { void router.replace({ query: { ...route.query, section: value } }) }
})

const currentItem = computed(() => navItems.find(item => item.key === section.value) ?? navItems[0])
</script>

<template>
  <section class="page-article stack">
    <header class="settings-top">
      <div class="settings-top__titles">
        <h1 class="section-title">账户设置</h1>
        <p class="page-subtitle">{{ currentItem.subtitle }}</p>
      </div>

      <nav class="settings-tabs" role="tablist" aria-label="设置分组">
        <button
          v-for="item in navItems"
          :key="item.key"
          type="button"
          role="tab"
          class="settings-tab"
          :class="{ 'is-active': section === item.key }"
          :aria-selected="section === item.key"
          @click="section = item.key"
        >
          <component :is="item.icon" :size="15" aria-hidden="true" />
          <span>{{ item.label }}</span>
        </button>
      </nav>
    </header>

    <article class="paper-surface settings-card">
      <ProfileEditor v-if="section === 'profile'" />
      <VerificationPanel v-else-if="section === 'verification'" />
      <EmailSettings v-else-if="section === 'email'" />
      <PasswordSettings v-else />
    </article>
  </section>
</template>

<style scoped>
.settings-top {
  display: grid;
  gap: 14px;
}

.settings-top__titles {
  display: grid;
  gap: 4px;
}

.settings-tabs {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 4px;
  border-bottom: 1px solid var(--color-border);
}

.settings-tab {
  position: relative;
  display: inline-flex;
  align-items: center;
  gap: 6px;
  padding: 10px 14px;
  border: 0;
  background: transparent;
  color: var(--color-text-secondary);
  font-size: var(--font-size-sm);
  font-weight: 500;
  transition: color var(--transition-fast);
}

.settings-tab:hover {
  color: var(--color-text);
}

.settings-tab.is-active {
  color: var(--color-brand);
  font-weight: 700;
}

.settings-tab.is-active::after {
  content: '';
  position: absolute;
  left: 10px;
  right: 10px;
  bottom: -1px;
  height: 2px;
  background: var(--color-brand);
}

.settings-card {
  padding: 24px clamp(18px, 3vw, 28px) 28px;
}
</style>
