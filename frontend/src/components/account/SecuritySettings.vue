<script setup lang="ts">
import { computed } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { KeyRound, Mail } from '@lucide/vue'
import { getCurrentUser } from '@/api/account'
import type { Result } from '@/api/types'
import { useRequest } from '@/composables/useRequest'
import EmailSettings from './EmailSettings.vue'
import PasswordSettings from './PasswordSettings.vue'

const route = useRoute()
const router = useRouter()
const { data: user, loading, error, load } = useRequest<Result<'getCurrentUser'>>()
const reload = () => load(getCurrentUser)
void reload()

const panel = computed(() => route.query.section)
function select(section: 'email' | 'password' | 'security') {
  void router.replace({ query: { ...route.query, section } })
}
function close() {
  select('security')
}
function emailChanged() {
  close()
  void reload()
}
</script>

<template>
  <div class="security-settings" @keydown.esc="(panel === 'email' || panel === 'password') && close()">
    <section class="setting">
      <div class="setting-head">
        <span class="setting-icon"><Mail :size="21" aria-hidden="true" /></span>
        <div>
          <h2>登录邮箱</h2>
          <p v-if="error">邮箱加载失败，<button type="button" class="action-link" @click="reload">重新加载</button></p>
          <p v-else>{{ loading ? '加载中…' : user?.email }}</p>
        </div>
        <button type="button" class="quiet-control" :aria-expanded="panel === 'email'" @click="panel === 'email' ? close() : select('email')">
          {{ panel === 'email' ? '取消' : '更换邮箱' }}
        </button>
      </div>
      <EmailSettings v-if="panel === 'email'" class="setting-editor" @changed="emailChanged" />
    </section>
    <section class="setting">
      <div class="setting-head">
        <span class="setting-icon"><KeyRound :size="21" aria-hidden="true" /></span>
        <div>
          <h2>登录密码</h2>
          <p v-if="panel === 'password'">修改后，其他设备需要重新登录。</p>
        </div>
        <button type="button" class="quiet-control" :aria-expanded="panel === 'password'" @click="panel === 'password' ? close() : select('password')">
          {{ panel === 'password' ? '取消' : '修改密码' }}
        </button>
      </div>
      <PasswordSettings v-if="panel === 'password'" class="setting-editor" @changed="close" />
    </section>
  </div>
</template>

<style scoped>
.security-settings { container-type: inline-size; }
.setting { padding-block: 22px; border-bottom: 1px solid var(--color-divider); }
.setting-head { display: grid; grid-template-columns: auto minmax(0, 1fr) auto; align-items: center; gap: 15px; }
.setting-head h2 { margin: 0; font-size: 1rem; }
.setting-head p { margin: 4px 0 0; overflow-wrap: anywhere; color: var(--color-text-secondary); font-size: var(--font-size-sm); }
.setting-icon {
  display: grid;
  place-items: center;
  width: 42px;
  height: 42px;
  background: var(--color-brand-soft);
  color: var(--color-brand);
  border-radius: 50%;
}
.setting-head .quiet-control { min-width: 88px; min-height: 34px; }
.setting-head [aria-expanded="true"] {
  background: var(--color-brand-soft);
  border-color: transparent;
  color: var(--color-brand);
}
.setting-editor { margin: 20px 0 0 57px; max-width: 410px; }
@container (max-width: 480px) {
  .setting { padding-block: 16px; }
  .setting-head { gap: 10px; }
  .setting-icon { width: 36px; height: 36px; }
  .setting-head .quiet-control { min-width: 78px; padding-inline: 9px; }
  .setting-editor { margin-left: 0; }
}
</style>
