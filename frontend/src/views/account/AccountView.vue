<script setup lang="ts">
import { computed } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { useSessionStore } from '@/stores/session'
import ProfileEditor from '@/components/account/ProfileEditor.vue'
import VerificationPanel from '@/components/account/VerificationPanel.vue'
import EmailSettings from '@/components/account/EmailSettings.vue'
import PasswordSettings from '@/components/account/PasswordSettings.vue'

const route = useRoute()
const router = useRouter()
const session = useSessionStore()
const sections = new Set(['profile', 'verification', 'email', 'password'])
const section = computed({
  get: () => typeof route.query.section === 'string' && sections.has(route.query.section) ? route.query.section : 'profile',
  set: (value) => { void router.replace({ query: { ...route.query, section: value } }) }
})
</script>

<template>
  <el-card>
    <div class="actions">
      <h1 class="section-title">我的账户</h1>
      <router-link :to="{ name: 'points' }">积分账户</router-link>
      <router-link v-if="session.identity" :to="{ name: 'user-profile', params: { userId: session.identity.id } }">公开主页</router-link>
    </div>
    <el-tabs v-model="section">
      <el-tab-pane label="个人资料" name="profile" lazy><ProfileEditor /></el-tab-pane>
      <el-tab-pane label="实名认证" name="verification" lazy><VerificationPanel /></el-tab-pane>
      <el-tab-pane label="登录邮箱" name="email" lazy><EmailSettings /></el-tab-pane>
      <el-tab-pane label="修改密码" name="password" lazy><PasswordSettings /></el-tab-pane>
    </el-tabs>
  </el-card>
</template>
