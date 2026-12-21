<script setup lang="ts">
import BrowseLink from '@/components/shared/BrowseLink.vue'
import { ShieldBan } from '@lucide/vue'
import { getBlockedUsers, unblockUser } from '@/api/chat'
import { formatRecordTime } from '@/composables/presentation'
import { useAction, useRequest } from '@/composables/useRequest'
import LoadState from '@/components/shared/LoadState.vue'
import UserAvatar from '@/components/shared/UserAvatar.vue'

const emit = defineEmits<{ changed: [] }>()
const { data, error, loading, load } = useRequest<Awaited<ReturnType<typeof getBlockedUsers>>>()
const { busy, run } = useAction()
const reload = () => load(getBlockedUsers)
void reload()

async function remove(id?: number) {
  if (!id) return
  if (await run(() => unblockUser(id), '已解除拉黑')) {
    data.value = data.value?.filter(row => row.blockedId !== id)
    emit('changed')
  }
}
</script>

<template>
  <slot name="heading" :count="data?.length" />
  <LoadState skeleton="people" :loading="loading" :error="error" @retry="reload">
    <div v-if="data?.length" class="block-list">
      <article v-for="row in data" :key="row.id ?? row.blockedId" class="block-row">
        <BrowseLink class="block-user" :to="{ name: 'user-profile', params: { userId: row.blockedId } }">
          <UserAvatar class="block-avatar" :src="row.blockedAvatarUrl" :name="row.blockedNickname" />
          <span class="block-info">
            <strong>{{ row.blockedNickname || '已拉黑用户' }}</strong>
            <time v-if="row.createdAt" :datetime="row.createdAt" class="tabular">
              拉黑于 {{ formatRecordTime(row.createdAt) }}
            </time>
          </span>
        </BrowseLink>
        <el-popconfirm
          :title="'解除对「' + (row.blockedNickname || '该用户') + '」的拉黑？'"
          :width="250"
          placement="bottom-end"
          hide-icon
          confirm-button-text="确认解除"
          cancel-button-text="取消"
          @confirm="remove(row.blockedId)"
        >
          <template #reference>
            <button type="button" class="quiet-control" :disabled="busy" :aria-label="'解除拉黑 ' + (row.blockedNickname || '该用户')">
              解除拉黑
            </button>
          </template>
        </el-popconfirm>
      </article>
    </div>
    <div v-else class="block-empty">
      <ShieldBan :size="36" :stroke-width="1.4" aria-hidden="true" />
      当前没有拉黑的用户
    </div>
  </LoadState>
</template>

<style scoped>
.block-list { container-type: inline-size; }

.block-row,
.block-user {
  display: flex;
  align-items: center;
  gap: 14px;
  min-width: 0;
}

.block-row {
  justify-content: space-between;
  padding-block: 19px;
}

.block-row + .block-row { border-top: 1px solid var(--color-divider); }
.block-row button { flex-shrink: 0; min-height: 34px; }
.block-user:hover strong { color: var(--color-brand); }
.block-avatar { width: 46px; height: 46px; font-size: 1.12rem; }
.block-info { display: grid; gap: 3px; overflow-wrap: anywhere; }
.block-info strong { font-size: 1rem; font-weight: 650; }
.block-info time, .block-empty { color: var(--color-text-muted); font-size: var(--font-size-sm); }
.block-empty { display: grid; justify-items: center; gap: 12px; padding: 78px 0; }

@container (max-width: 440px) {
  .block-row, .block-user { gap: 10px; }
  .block-avatar { width: 40px; height: 40px; font-size: 1rem; }
  .block-info time { font-size: var(--font-size-xs); }
}
</style>
