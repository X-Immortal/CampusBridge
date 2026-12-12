<script setup lang="ts">
import { computed, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { searchUsers } from '@/api/account'
import type { Result } from '@/api/types'
import { useRequest } from '@/composables/useRequest'
import { useSessionStore } from '@/stores/session'
import UserAvatar from '@/components/shared/UserAvatar.vue'
import LoadState from '@/components/shared/LoadState.vue'
import PagePagination from '@/components/shared/PagePagination.vue'
import ChatStartButton from '@/components/chat/ChatStartButton.vue'

const route = useRoute()
const router = useRouter()
const session = useSessionStore()
const keyword = computed(() => typeof route.query.q === 'string' ? route.query.q.trim() : '')
const page = computed({
  get: () => Math.max(1, Math.floor(Number(route.query.page) || 1)),
  set: value => { void router.replace({ query: { ...route.query, page: value } }) }
})
const { data, loading, error, load } = useRequest<Result<'searchUsers'>>()
function reload() {
  if (keyword.value && session.identity) void load(() => searchUsers({ keyword: keyword.value, page: page.value, size: 12 }))
}
watch([keyword, page], reload, { immediate: true })
</script>
<template>
  <div class="stack">
    <h1 class="mine-head__title">找人</h1>
    <router-link v-if="!session.identity" class="action-link" :to="{ name: 'login', query: { redirect: route.fullPath } }">登录后按昵称找人</router-link>
    <p v-else-if="!keyword" class="muted">在顶栏输入昵称，查找校园里的同学。</p>
    <LoadState v-else :loading="loading" :error="error" :empty="!data?.total" :empty-text="'没找到昵称含「' + keyword + '」的同学'" @retry="reload">
      <div>
        <article v-for="person in data?.items" :key="person.userId" class="person">
          <router-link v-if="person.userId" :to="{ name: 'user-profile', params: { userId: person.userId } }">
            <UserAvatar :name="person.nickname" :src="person.avatarUrl" />
            <strong>{{ person.nickname }}</strong>
            <small v-if="person.verified" class="cb-badge cb-badge--success">已实名</small>
            <span class="muted">{{ person.campus }}</span>
          </router-link>
          <ChatStartButton v-if="person.userId !== session.identity.id" :peer-id="person.userId" />
        </article>
      </div>
      <PagePagination v-model="page" :size="data?.size" :total="data?.total" />
    </LoadState>
  </div>
</template>
<style scoped>
.person, .person a { display: flex; flex-wrap: wrap; gap: 10px; align-items: center; }
.person { padding: 15px 0; justify-content: space-between; border-bottom: 1px solid var(--color-divider); }
.person a:hover { color: var(--color-brand); }
</style>
