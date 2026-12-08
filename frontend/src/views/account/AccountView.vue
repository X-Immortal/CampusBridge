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
  <section class="page-detail stack">
    <h1 class="sr-only">账户设置</h1>

    <div class="settings-layout">
      <aside class="browse-rail" aria-label="设置分组">
        <div class="side-panel-rail side-nav">
          <div class="side-nav__section">
            <h2 class="side-nav__label">账户设置</h2>
            <button
              v-for="item in navItems"
              :key="item.key"
              type="button"
              class="side-nav__item"
              :aria-pressed="section === item.key"
              @click="section = item.key"
            >
              <component :is="item.icon" :size="16" aria-hidden="true" />
              <span>{{ item.label }}</span>
            </button>
          </div>
        </div>
      </aside>

      <div class="paper-surface settings-card">
        <header class="settings-card__head">
          <h2>{{ currentItem.label }}</h2>
          <p class="page-subtitle">{{ currentItem.subtitle }}</p>
        </header>
        <div class="settings-card__body">
          <ProfileEditor v-if="section === 'profile'" />
          <VerificationPanel v-else-if="section === 'verification'" />
          <EmailSettings v-else-if="section === 'email'" />
          <PasswordSettings v-else />
        </div>
      </div>
    </div>
  </section>
</template>

<style scoped>
.settings-card__head {
  display: grid;
  gap: 4px;
  padding: 20px clamp(18px, 3vw, 28px) 16px;
  border-bottom: 1px solid var(--color-border-soft);
}

.settings-card__head h2 {
  margin: 0;
  font-size: var(--font-size-lg);
  font-weight: 700;
  color: var(--color-text);
}

.settings-card__body {
  padding: 22px clamp(18px, 3vw, 28px) 28px;
}

@media (max-width: 860px) {
  .side-nav__section {
    display: flex;
    flex-wrap: wrap;
    gap: 6px;
  }

  .side-nav__label {
    width: 100%;
    margin-bottom: 2px;
  }

  .side-nav__item {
    width: auto;
  }
}
</style>
