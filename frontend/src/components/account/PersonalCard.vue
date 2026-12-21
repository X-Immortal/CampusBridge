<script setup lang="ts">
import { computed, onMounted, onUnmounted, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { BadgeCheck, LogOut, Settings } from '@lucide/vue'
import { announceCheckIn, onTabChange } from '@/composables/tabChanges'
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
const profile = computed(() => ({ name: 'user-profile', params: { userId: session.identity?.id } }))
const root = ref<HTMLElement>()
const open = ref(false)
const { data, load, error } = useRequest<Result<'account'>>()
const { run: runCheckIn, busy: checkingIn } = useAction()
const { run: runLogout, busy: loggingOut } = useAction()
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

function onAvatarClick(event: MouseEvent) {
  const touch = event instanceof PointerEvent
    ? event.pointerType === 'touch' || event.pointerType === 'pen'
    : event.detail > 0 && window.matchMedia('(hover: none)').matches
  if (touch) event.preventDefault()
  setOpen(touch && !open.value)
}

function outside(event: Event) {
  if (!root.value?.contains(event.target as Node)) setOpen(false)
}

function escape(event: KeyboardEvent) {
  if (event.key !== 'Escape' || !open.value) return
  const restoreFocus = root.value?.contains(document.activeElement)
  setOpen(false)
  if (restoreFocus) root.value?.querySelector<HTMLAnchorElement>('.avatar-link')?.focus()
}

async function signIn() {
  if (await runCheckIn(async () => { data.value = await checkIn() })) {
    announceCheckIn()
  }
}
onTabChange(change => {
  if (change.kind === 'check-in' && open.value && !data.value?.checkedInToday) void load(getPointAccount)
})

async function logout() {
  if (await runLogout(session.logout)) await router.replace('/')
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
    <router-link class="avatar-link" :to="profile"
      aria-label="我的个人主页" :aria-expanded="open" aria-keyshortcuts="ArrowDown Space"
      @click.capture="onAvatarClick" @keydown.down.prevent="setOpen(true)" @keydown.space.prevent="setOpen(!open)">
      <UserAvatar :src="inbox.profile?.avatarUrl" :name="name" />
    </router-link>
    <div v-if="open" class="personal-panel">
      <div class="profile-head">
        <router-link class="portrait" :to="profile" aria-label="查看我的主页" @click="setOpen(false)">
          <UserAvatar :src="inbox.profile?.avatarUrl" :name="name" size="lg" />
        </router-link>
        <div>
          <strong>{{ name }}</strong>
          <router-link class="identity" :to="{ name: 'account', query: { section: 'verification' } }">
            <BadgeCheck v-if="session.identity.verified" :size="14" aria-hidden="true" />
            {{ session.identity.verified ? '已通过校园实名' : '去完成校园实名' }}
          </router-link>
        </div>
      </div>
      <div class="assets tabular">
        <router-link :to="{ name: 'points' }"><b>{{ data?.balance ?? '—' }}</b>可用积分</router-link>
        <router-link :to="{ name: 'points', query: { panel: 'frozen' } }"><b>{{ data?.frozenBalance ?? '—' }}</b>冻结积分</router-link>
      </div>
      <el-button v-if="error" @click="load(getPointAccount)">重新加载积分</el-button>
      <el-button v-else type="primary" plain :disabled="loggingOut || !data || data.checkedInToday" :loading="checkingIn" aria-live="polite" @click="signIn">
        {{ data?.checkedInToday ? '今日已签到 · 近七天 ' + (data.recentCheckInDates?.length ?? 0) + ' 天' : '签到领 5 积分' }}
      </el-button>
      <router-link class="entry" :to="{ name: 'account' }" @click="setOpen(false)"><Settings :size="16" />个人中心</router-link>
      <button class="entry" type="button" :disabled="loggingOut || checkingIn" :aria-busy="loggingOut" @click="logout">
        <LogOut :size="16" />{{ loggingOut ? '正在退出…' : '退出登录' }}
      </button>
    </div>
  </div>
</template>

<style scoped>
.personal, .avatar-link, .entry { display: flex; align-items: center; }
.personal { position: relative; --panel-gap: 18px; }
.avatar-link {
  border-radius: var(--radius-avatar);
  -webkit-tap-highlight-color: var(--color-brand-glow);
}
.entry { border: 0; background: transparent; color: var(--color-text-secondary); }
.personal :deep(.user-avatar__fallback) {
  background: var(--color-brand-soft);
  color: var(--color-brand);
  border: none;
}
.is-open::after {
  content: '';
  position: absolute;
  top: 100%;
  inset-inline: calc(-1 * var(--header-gutter));
  height: var(--panel-gap);
}
.personal-panel {
  position: absolute;
  z-index: 1;
  top: calc(100% + var(--panel-gap));
  right: calc(-1 * var(--header-gutter));
  width: min(275px, 88vw);
  border: 1px solid var(--color-border);
  border-radius: var(--radius-card);
  background: var(--color-surface);
  padding: 18px 18px 10px;
  display: grid;
  box-shadow: var(--shadow-dropdown);
  max-height: calc(100dvh - 76px);
  overflow: auto;
}
.profile-head { display: flex; align-items: center; gap: 12px; }
.portrait { display: flex; flex-shrink: 0; border-radius: var(--radius-avatar); }
.portrait .user-avatar { width: 50px; height: 50px; }
.profile-head strong { display: block; font-size: var(--font-size-lg); overflow-wrap: anywhere; }
.identity { display: flex; align-items: center; gap: 4px; margin-top: 2px; }
.identity svg { color: var(--color-brand); }
.identity, .assets { font-size: var(--font-size-xs); color: var(--color-text-muted); }
.assets { display: grid; grid-template-columns: 1fr 1fr; text-align: center; margin: 16px 0; }
.assets a + a { border-left: 1px solid var(--color-border); }
.assets b { display: block; font-size: 1.24rem; color: var(--color-text); }
.entry { gap: 10px; padding: 10px; border-radius: var(--radius-control); font-size: var(--font-size-sm); }
.entry:hover { background: var(--color-brand-soft); }
.personal-panel a:hover, .entry:hover, .assets a:hover b { color: var(--color-brand); }
.personal-panel .el-button { margin-bottom: 10px; }
@media (max-width: 900px) {
  .personal { position: static; --panel-gap: 6px; }
  .is-open::after { display: none; }
  .personal-panel {
    right: 16px;
    max-height: calc(100dvh - 100% - 16px);
  }
}
</style>
