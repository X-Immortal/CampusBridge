<script setup lang="ts">
import { computed } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import EmailSettings from './EmailSettings.vue'
import PasswordSettings from './PasswordSettings.vue'

const route = useRoute()
const router = useRouter()
const panel = computed({
  get: () => route.query.section === 'password' ? 'password' : 'email',
  set: (section: string) => { void router.replace({ query: { ...route.query, section } }) }
})
</script>

<template>
  <div class="stack">
    <div class="mine-tabs">
      <button class="mine-tab" :class="{ 'is-active': panel === 'email' }" @click="panel = 'email'">登录邮箱</button>
      <button class="mine-tab" :class="{ 'is-active': panel === 'password' }" @click="panel = 'password'">修改密码</button>
    </div>
    <PasswordSettings v-if="panel === 'password'" />
    <EmailSettings v-else />
  </div>
</template>
