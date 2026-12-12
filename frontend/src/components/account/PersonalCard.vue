<script setup lang="ts">
import { computed, onMounted, onUnmounted, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ChevronDown, LogOut, Settings } from '@lucide/vue'
import { getPointAccount, checkIn } from '@/api/account'
import type { Result } from '@/api/types'
import { useInboxStore } from '@/stores/inbox'
import { useSessionStore } from '@/stores/session'
import { useAction, useRequest } from '@/composables/useRequest'
import UserAvatar from '@/components/shared/UserAvatar.vue'

const session = useSessionStore()
const inbox = useInboxStore()
const router = useRouter()
const route = useRoute()
const name = computed(() => inbox.profile?.nickname || '校园用户')
const root = ref<HTMLElement>()
const toggle = ref<HTMLButtonElement>()
const open = ref(false)
const { data, load, error } = useRequest<Result<'account'>>()
const { run, busy } = useAction()
let timer: ReturnType<typeof setTimeout> | undefined

function setOpen(value: boolean) {
  clearTimeout(timer)
  open.value = value
}

function hover(event: PointerEvent, value: boolean) {
  if (event.pointerType !== 'mouse') return
  clearTimeout(timer)
  if (!value && root.value?.contains(document.activeElement) && document.activeElement?.matches(':focus-visible')) return
  timer = setTimeout(() => setOpen(value), value ? 180 : 220)
}

function outside(event: Event) {
  if (!root.value?.contains(event.target as Node)) setOpen(false)
}

function escape(event: KeyboardEvent) {
  if (event.key !== 'Escape') return
  const restoreFocus = root.value?.contains(document.activeElement)
  setOpen(false)
  if (restoreFocus) toggle.value?.focus()
}

async function signIn() {
  if (await run(async () => { data.value = await checkIn() }, '签到成功，已获得 5 积分')) {
    if (route.name === 'points') emit('checked')
  }
}
const emit = defineEmits<{ checked: [] }>()

async function logout() {
  if (await run(session.logout, '已退出登录')) await router.replace('/')
}

watch(open, value => {
  if (value) void load(getPointAccount)
})
watch(() => route.fullPath, () => setOpen(false))
onMounted(() => {
  document.addEventListener('keydown', escape)
  document.addEventListener('pointerdown', outside)
  document.addEventListener('focusin', outside)
})
onUnmounted(() => {
  clearTimeout(timer)
  document.removeEventListener('keydown', escape)
  document.removeEventListener('pointerdown', outside)
  document.removeEventListener('focusin', outside)
})
</script>

<template>
  <div v-if="session.identity" ref="root" class="personal" :class="{ 'is-open': open }"
    @pointerenter="hover($event, true)" @pointerleave="hover($event, false)">
    <router-link class="avatar-link" :to="{ name: 'user-profile', params: { userId: session.identity.id } }"
      aria-label="我的个人主页" @click="setOpen(false)">
      <UserAvatar :src="inbox.profile?.avatarUrl" :name="name" size="sm" />
    </router-link>
    <button ref="toggle" class="expand" type="button" aria-label="个人菜单" :aria-expanded="open"
      @click="setOpen(!open)" @keydown.down.prevent="setOpen(true)">
      <ChevronDown :size="16" />
    </button>
    <div v-if="open" class="personal-panel">
      <strong>{{ name }}</strong>
      <router-link class="identity" :to="{ name: 'account', query: { section: 'verification' } }">
        {{ session.identity.verified ? '已通过校园实名' : '去完成校园实名' }}
      </router-link>
      <div class="assets tabular">
        <router-link :to="{ name: 'points' }"><b>{{ data?.balance ?? '—' }}</b>可用积分</router-link>
        <router-link :to="{ name: 'account', query: { section: 'credit' } }"><b>{{ inbox.profile?.creditScore ?? '—' }}</b>信用分</router-link>
      </div>
      <el-button v-if="error" @click="load(getPointAccount)">重新加载积分</el-button>
      <el-button v-else type="primary" plain :disabled="!data || data.checkedInToday" :loading="busy" @click="signIn">
        {{ data?.checkedInToday ? '今日已签到 · 连续 ' + data.streakDays + ' 天' : '签到领 5 积分' }}
      </el-button>
      <router-link class="entry" :to="{ name: 'account' }" @click="setOpen(false)"><Settings :size="16" />个人中心</router-link>
      <button class="entry" type="button" :disabled="busy" @click="logout"><LogOut :size="16" />退出登录</button>
    </div>
  </div>
</template>

<style scoped>
.personal, .avatar-link, .expand, .entry { display: flex; align-items: center; }
.personal { position: relative; }
.expand, .entry { border: 0; background: transparent; color: var(--color-text-secondary); }
.expand { padding: 10px 4px; }
.is-open .expand { transform: rotate(180deg); }
.avatar-link { position: relative; z-index: 2; transition: transform .2s; }
.is-open .avatar-link { transform: translateY(9px) scale(1.3); }
.personal-panel {
  position: absolute;
  z-index: 1;
  top: calc(100% + 5px);
  right: 0;
  width: min(275px, 88vw);
  border: 1px solid var(--color-border);
  border-radius: var(--radius-card);
  background: var(--color-surface);
  padding: 22px 18px 10px;
  display: grid;
  box-shadow: var(--shadow-dropdown);
  max-height: calc(100dvh - 72px);
  overflow: auto;
}
.personal-panel strong { font-size: 1.1rem; overflow-wrap: anywhere; }
.identity, .assets { font-size: var(--font-size-xs); color: var(--color-text-muted); }
.assets { display: grid; grid-template-columns: 1fr 1fr; text-align: center; margin: 16px 0; }
.assets a + a { border-left: 1px solid var(--color-border); }
.assets b { display: block; font-size: 1.24rem; color: var(--color-text); }
.entry { gap: 10px; padding: 10px; border-radius: var(--radius-control); font-size: var(--font-size-sm); }
.entry:hover { background: var(--color-brand-soft); }
.personal-panel a:hover, .entry:hover, .assets a:hover b { color: var(--color-brand); }
.personal-panel .el-button { margin-bottom: 10px; }
@media (prefers-reduced-motion: reduce) { .avatar-link { transition: none; } }
</style>
