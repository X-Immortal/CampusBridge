<script setup lang="ts">
import { useRouter } from 'vue-router'
import { getBlockedUsers, unblockUser } from '@/api/chat'
import { formatDateTime } from '@/composables/presentation'
import { useAction, useRequest } from '@/composables/useRequest'
import LoadState from '@/components/shared/LoadState.vue'
import UserAvatar from '@/components/shared/UserAvatar.vue'

const emit = defineEmits<{ changed: [] }>()
const router = useRouter()
const { data, error, loading, load } = useRequest<Awaited<ReturnType<typeof getBlockedUsers>>>()
const { busy, run } = useAction()
const reload = () => load(getBlockedUsers)
void reload()

async function remove(id?: number) {
  if (!id) return
  await run(async () => {
    await unblockUser(id)
    await reload()
    emit('changed')
  }, '已解除拉黑')
}
</script>

<template>
    <LoadState :loading="loading" :error="error" :empty="!data?.length" empty-text="当前没有拉黑的用户" @retry="reload">
      <div class="block-list">
        <article v-for="row in data" :key="row.id ?? row.blockedId" class="block-row">
          <div class="block-row__user">
            <UserAvatar :src="row.blockedAvatarUrl" :name="row.blockedNickname || '屏'" size="sm" />
            <div class="block-row__meta">
              <router-link
                v-if="row.blockedId && router.hasRoute('user-profile')"
                class="link-title"
                :to="{ name: 'user-profile', params: { userId: row.blockedId } }"
              >
                {{ row.blockedNickname || '查看已拉黑用户主页' }}
              </router-link>
              <span v-else class="link-title">{{ row.blockedNickname || '已拉黑用户' }}</span>
              <time v-if="row.createdAt" :datetime="row.createdAt" class="muted tabular">
                拉黑于 {{ formatDateTime(row.createdAt) }}
              </time>
            </div>
          </div>
          <button type="button" class="quiet-control block-row__btn" :disabled="busy" @click="remove(row.blockedId)">
            解除拉黑
          </button>
        </article>
      </div>
    </LoadState>
</template>

<style scoped>
.block-list {
  display: grid;
  gap: 10px;
}

.block-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  padding: 12px 14px;
  border: 1px solid var(--color-border-soft);
  border-radius: var(--radius-control);
  background: var(--color-surface);
}

.block-row__user {
  display: flex;
  align-items: center;
  gap: 10px;
  min-width: 0;
}

.block-row__meta {
  display: grid;
  gap: 2px;
  min-width: 0;
}

.block-row__meta time {
  font-size: var(--font-size-xs);
}

.block-row__btn {
  flex-shrink: 0;
  min-height: 28px;
  padding: 3px 10px;
  font-size: var(--font-size-xs);
}
</style>
