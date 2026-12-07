<script setup lang="ts">
import { watch } from 'vue'
import { useRouter } from 'vue-router'
import { getBlockedUsers, unblockUser } from '@/api/chat'
import { useAction, useRequest } from '@/composables/useRequest'
import LoadState from '@/components/shared/LoadState.vue'

const open = defineModel<boolean>({ required: true })
const emit = defineEmits<{ changed: [] }>()
const router = useRouter()
const { data, error, loading, load } = useRequest<Awaited<ReturnType<typeof getBlockedUsers>>>()
const { busy, run } = useAction()
const reload = () => load(getBlockedUsers)
watch(open, value => { if (value) void reload() })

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
  <el-drawer v-model="open" title="拉黑管理" size="min(95vw, 440px)">
    <LoadState :loading="loading" :error="error" :empty="!data?.length" empty-text="没有拉黑的用户" @retry="reload">
      <el-table :data="data ?? []">
        <el-table-column label="用户" min-width="100">
          <template #default="{ row }">
            <router-link v-if="row.blockedId && router.hasRoute('user-profile')" :to="{ name: 'user-profile', params: { userId: row.blockedId } }">用户 #{{ row.blockedId }}</router-link>
            <span v-else>用户 #{{ row.blockedId }}</span>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="110">
          <template #default="{ row }"><el-button link type="primary" :loading="busy" @click="remove(row.blockedId)">解除拉黑</el-button></template>
        </el-table-column>
      </el-table>
    </LoadState>
  </el-drawer>
</template>
