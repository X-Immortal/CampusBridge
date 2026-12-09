<script setup lang="ts">
import { computed, onScopeDispose, ref, watch } from 'vue'
import { useRouter } from 'vue-router'
import { BadgeCheck, MapPin, MessageSquarePlus, Search } from '@lucide/vue'
import { searchUsers } from '@/api/account'
import { createConversation } from '@/api/chat'
import type { Schema } from '@/api/types'
import { useAction, useRequest } from '@/composables/useRequest'
import { useSessionStore } from '@/stores/session'
import LoadState from '@/components/shared/LoadState.vue'
import UserAvatar from '@/components/shared/UserAvatar.vue'

const open = defineModel<boolean>({ required: true })
const emit = defineEmits<{ started: [conversationId: number] }>()

const router = useRouter()
const session = useSessionStore()
const keyword = ref('')
const hasSearched = ref(false)
const { data, loading, error, load } = useRequest<Schema<'PagedResultUserSearchView'>>()
const { busy, run } = useAction()
let timer: ReturnType<typeof setTimeout> | undefined

const trimmedKeyword = computed(() => keyword.value.trim())
const candidates = computed(() =>
  (data.value?.items ?? []).filter(user => user.userId && user.userId !== session.identity?.id)
)

async function runSearch() {
  const q = trimmedKeyword.value
  if (!q) {
    data.value = undefined
    error.value = ''
    hasSearched.value = false
    return
  }
  hasSearched.value = true
  await load(() => searchUsers({ keyword: q, page: 1, size: 20 }))
}

watch(open, visible => {
  clearTimeout(timer)
  if (!visible) return
  keyword.value = ''
  data.value = undefined
  error.value = ''
  hasSearched.value = false
})

watch(keyword, () => {
  if (!open.value) return
  clearTimeout(timer)
  if (!trimmedKeyword.value) {
    data.value = undefined
    error.value = ''
    hasSearched.value = false
    return
  }
  timer = setTimeout(() => void runSearch(), 220)
})

onScopeDispose(() => clearTimeout(timer))

async function startChat(user: Schema<'UserSearchView'>) {
  if (!user.userId) return
  let createdId: number | undefined
  const ok = await run(async () => {
    const conv = await createConversation({ peerUserId: user.userId! })
    createdId = conv.id
  })
  if (ok && createdId) {
    open.value = false
    emit('started', createdId)
    await router.push({ name: 'conversation-detail', params: { conversationId: createdId } })
  }
}
</script>

<template>
  <el-dialog v-model="open" append-to-body title="发起私聊" width="min(94vw, 460px)" destroy-on-close>
    <div class="picker">
      <el-input
        v-model="keyword"
        placeholder="输入对方昵称关键字搜索…"
        clearable
        autofocus
        aria-label="按昵称搜索同学"
        @keydown.enter.prevent="runSearch"
      >
        <template #prefix><Search :size="15" aria-hidden="true" /></template>
      </el-input>

      <div class="picker__list">
        <div v-if="!hasSearched && !trimmedKeyword" class="picker-prompt">
          <div class="picker-prompt__icon" aria-hidden="true">
            <Search :size="20" />
          </div>
          <p class="picker-prompt__title">按昵称查找同学</p>
          <p class="muted picker-prompt__sub">输入对方昵称关键字，从搜索结果中选择并开始站内私聊。</p>
        </div>

        <LoadState
          v-else
          :loading="loading"
          :error="error"
          :empty="!candidates.length"
          empty-text="没有找到匹配该昵称的同学"
          @retry="runSearch"
        >
          <div class="picker__rows">
            <article v-for="user in candidates" :key="user.userId" class="picker-row">
              <div class="picker-row__user">
                <UserAvatar :src="user.avatarUrl" :name="user.nickname" size="sm" />
                <div class="picker-row__meta">
                  <div class="picker-row__name-row">
                    <strong>{{ user.nickname || '同学' }}</strong>
                    <BadgeCheck v-if="user.verified" :size="14" class="picker-row__verified" aria-label="已校园实名" />
                  </div>
                  <span v-if="user.campus" class="muted picker-row__campus">
                    <MapPin :size="11" aria-hidden="true" />
                    {{ user.campus }}
                  </span>
                </div>
              </div>
              <button type="button" class="quiet-control picker-row__btn" :disabled="busy" @click="startChat(user)">
                <MessageSquarePlus :size="13" aria-hidden="true" />
                发私信
              </button>
            </article>
          </div>
        </LoadState>
      </div>
    </div>
  </el-dialog>
</template>

<style scoped>
.picker {
  display: grid;
  gap: 12px;
}

.picker__list {
  min-height: 168px;
  max-height: 360px;
  overflow-y: auto;
}

.picker-prompt {
  display: grid;
  justify-items: center;
  text-align: center;
  gap: 6px;
  padding: 36px 20px;
}

.picker-prompt__icon {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 40px;
  height: 40px;
  border-radius: var(--radius-control);
  background: var(--color-surface-subtle);
  border: 1px solid var(--color-border-soft);
  color: var(--color-text-muted);
  margin-bottom: 4px;
}

.picker-prompt__title {
  margin: 0;
  font-size: var(--font-size-sm);
  font-weight: 600;
  color: var(--color-text);
}

.picker-prompt__sub {
  margin: 0;
  max-width: 280px;
  font-size: var(--font-size-xs);
  line-height: 1.55;
}

.picker__rows {
  display: grid;
  gap: 6px;
}

.picker-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
  padding: 9px 12px;
  border-radius: var(--radius-control);
  border: 1px solid var(--color-border-soft);
  background: var(--color-surface);
  transition: background-color var(--transition-fast), border-color var(--transition-fast);
}

.picker-row:hover {
  background: var(--color-surface-hover);
  border-color: var(--color-brand-border);
}

.picker-row__user {
  display: flex;
  align-items: center;
  gap: 10px;
  min-width: 0;
}

.picker-row__meta {
  display: grid;
  gap: 2px;
  min-width: 0;
}

.picker-row__name-row {
  display: flex;
  align-items: center;
  gap: 5px;
  font-size: var(--font-size-sm);
  color: var(--color-text);
}

.picker-row__verified {
  color: var(--color-success-text);
  flex-shrink: 0;
}

.picker-row__campus {
  display: inline-flex;
  align-items: center;
  gap: 3px;
  font-size: var(--font-size-xs);
}

.picker-row__btn {
  flex-shrink: 0;
  min-height: 28px;
  padding: 3px 10px;
  font-size: var(--font-size-xs);
}
</style>
