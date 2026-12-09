<script setup lang="ts">
import { reactive, ref, watch } from 'vue'
import { ElMessageBox } from 'element-plus'
import { useUnsavedChanges } from '@/composables/useUnsavedChanges'
import { Search } from '@lucide/vue'
import { disableAdminUser, enableAdminUser, listAdminUsers } from '@/api/admin'
import type { Schema } from '@/api/types'
import { accountRoles, creditLevels } from '@/constants/account'
import { formatDateTime } from '@/composables/presentation'
import { useAdminPage } from '@/composables/useAdminPage'
import { useAction } from '@/composables/useRequest'
import DisplayLabel from '@/components/shared/DisplayLabel.vue'
import LoadState from '@/components/shared/LoadState.vue'
import PagePagination from '@/components/shared/PagePagination.vue'
import UserAvatar from '@/components/shared/UserAvatar.vue'

type AdminUser = Schema<'AdminUserView'>

const keyword = ref('')
const submittedKeyword = ref('')
const enabledFilter = ref<'all' | 'enabled' | 'disabled'>('all')
const verifiedFilter = ref<'all' | 'verified' | 'unverified'>('all')

const { data, loading, error, page, reload, reset } = useAdminPage(page => listAdminUsers({
  keyword: submittedKeyword.value || undefined,
  enabled: enabledFilter.value === 'all' ? undefined : enabledFilter.value === 'enabled',
  verified: verifiedFilter.value === 'all' ? undefined : verifiedFilter.value === 'verified',
  page
}))
const { busy, run } = useAction()

const banTarget = ref<AdminUser | null>(null)
const banDialogOpen = ref(false)
const banDuration = ref<'temporary' | 'permanent'>('temporary')
const banForm = reactive<{ days?: number; reason: string }>({ days: undefined, reason: '' })

watch([submittedKeyword, enabledFilter, verifiedFilter], reset)

function submitSearch() {
  submittedKeyword.value = keyword.value.trim()
}

function clearSearch() {
  keyword.value = ''
  submittedKeyword.value = ''
}

function openBanDialog(user: AdminUser) {
  banTarget.value = user
  banForm.days = 7
  banDuration.value = 'temporary'
  banForm.reason = ''
  banDialogOpen.value = true
}

const { confirmDiscard } = useUnsavedChanges(() => banDialogOpen.value && !!banForm.reason.trim(), () => banDialogOpen.value && busy.value)
async function closeBan(done?: () => void) { if (await confirmDiscard()) { banDialogOpen.value = false; done?.() } }

async function confirmBan() {
  const userId = banTarget.value?.userId
  if (!userId || (banDuration.value === 'temporary' && !banForm.days)) return
  const payload: Schema<'DisableAccountRequest'> = {
    days: banDuration.value === 'permanent' ? undefined : banForm.days,
    reason: banForm.reason.trim() || undefined
  }
  const ok = await run(() => disableAdminUser(userId, payload), '已封禁该账号')
  if (ok) {
    banDialogOpen.value = false
    banTarget.value = null
    await reload()
  }
}

async function unban(user: AdminUser) {
  if (!user.userId) return
  const confirmed = await ElMessageBox.confirm(
    `确认解除用户「${user.nickname || user.email || `#${user.userId}`}」的封禁状态？`,
    '解除封禁',
    { type: 'warning', confirmButtonText: '确认解禁', cancelButtonText: '取消' }
  ).then(() => true, () => false)
  if (!confirmed) return
  const id = user.userId
  if (await run(() => enableAdminUser(id), '已解除该账号封禁')) await reload()
}
</script>

<template>
  <section class="stack">
    <div class="view-toolbar">
      <div class="view-toolbar__left">
        <h1 class="section-title">用户管理</h1>
        <span v-if="data?.total !== undefined" class="muted tabular">共 {{ data.total }} 名用户</span>
      </div>
      <div class="user-filters">
        <form class="user-search" @submit.prevent="submitSearch">
          <el-input v-model="keyword" size="small" placeholder="搜索昵称或邮箱…" clearable @clear="clearSearch">
            <template #prefix><Search :size="14" aria-hidden="true" /></template>
          </el-input>
        </form>
        <el-select v-model="enabledFilter" size="small" class="admin-filter" aria-label="账号状态">
          <el-option label="全部账号状态" value="all" />
          <el-option label="正常启用" value="enabled" />
          <el-option label="已封禁" value="disabled" />
        </el-select>
        <el-select v-model="verifiedFilter" size="small" class="admin-filter" aria-label="实名状态">
          <el-option label="全部实名状态" value="all" />
          <el-option label="已校园实名" value="verified" />
          <el-option label="未实名" value="unverified" />
        </el-select>
      </div>
    </div>

    <section class="paper-surface task-subsection">
      <LoadState :loading="loading" :error="error" @retry="reload">
        <el-table :data="data?.items ?? []" row-key="userId" empty-text="没有匹配的用户记录">
          <el-table-column label="用户" min-width="190">
            <template #default="{ row }">
              <div class="user-cell">
                <UserAvatar :src="row.avatarUrl" :name="row.nickname" size="xs" />
                <div class="user-cell__meta">
                  <router-link v-if="row.userId" class="action-link" :to="{ name: 'user-profile', params: { userId: row.userId } }">
                    {{ row.nickname || `用户 #${row.userId}` }}
                  </router-link>
                  <span class="muted user-cell__email">{{ row.email }}</span>
                </div>
              </div>
            </template>
          </el-table-column>

          <el-table-column label="角色 / 实名" min-width="140">
            <template #default="{ row }">
              <div class="actions">
                <DisplayLabel :value="row.role" :labels="accountRoles" :dot="false" />
                <span v-if="row.verified" class="cb-badge cb-badge--success">已实名</span>
                <span v-else class="cb-badge cb-badge--neutral">未实名</span>
              </div>
            </template>
          </el-table-column>

          <el-table-column label="信用" width="120">
            <template #default="{ row }">
              <div class="actions tabular">
                <strong>{{ row.creditScore ?? '—' }}</strong>
                <DisplayLabel :value="row.creditLevel" :labels="creditLevels" :dot="false" />
              </div>
            </template>
          </el-table-column>

          <el-table-column label="账号状态" min-width="190">
            <template #default="{ row }">
              <span v-if="row.enabled" class="cb-badge cb-badge--success">正常</span>
              <div v-else class="ban-meta">
                <span class="cb-badge cb-badge--danger">
                  {{ row.disabledUntil ? `封禁至 ${formatDateTime(row.disabledUntil)}` : '永久封禁' }}
                </span>
                <span v-if="row.disabledReason" class="muted ban-meta__reason">{{ row.disabledReason }}</span>
              </div>
            </template>
          </el-table-column>

          <el-table-column label="注册时间" width="150">
            <template #default="{ row }">
              <span class="muted tabular">{{ formatDateTime(row.createdAt) }}</span>
            </template>
          </el-table-column>

          <el-table-column label="操作" width="100" fixed="right">
            <template #default="{ row }">
              <span v-if="row.role === 'ADMIN'" class="muted">—</span>
              <el-button v-else-if="row.enabled" link type="danger" :disabled="busy" @click="openBanDialog(row)">
                封禁
              </el-button>
              <el-button v-else link type="primary" :disabled="busy" @click="unban(row)">
                解禁
              </el-button>
            </template>
          </el-table-column>
        </el-table>
      </LoadState>
      <PagePagination v-model="page" :total="data?.total" :size="data?.size" />
    </section>

    <el-dialog
      v-model="banDialogOpen"
      append-to-body
      title="封禁用户账号"
      width="min(94vw, 480px)"
      destroy-on-close
      :close-on-click-modal="false" :before-close="closeBan" :show-close="!busy" :close-on-press-escape="!busy"
    >
      <div v-if="banTarget" class="stack">
        <p class="ban-summary">
          即将封禁用户 <strong>{{ banTarget.nickname || banTarget.email }}</strong>。封禁后会立即撤销其全部登录会话并发送站内通知。
        </p>
        <el-form label-position="top" :disabled="busy" @submit.prevent="confirmBan">
          <el-form-item label="封禁时长">
            <el-radio-group v-model="banDuration"><el-radio-button value="temporary">限时封禁</el-radio-button><el-radio-button value="permanent">永久封禁</el-radio-button></el-radio-group>
          </el-form-item>
          <el-form-item v-if="banDuration === 'temporary'" label="封禁天数">
            <el-input-number
              v-model="banForm.days"
              :min="1"
              :max="3650"
              :step="1"
              controls-position="right"
              placeholder="填写天数"
              style="width: 100%"
            />
          </el-form-item>
          <el-form-item label="封禁原因（选填，最多 200 字）">
            <el-input
              v-model="banForm.reason"
              type="textarea"
              :rows="3"
              maxlength="200"
              show-word-limit
              placeholder="说明违规事由或封禁依据"
            />
          </el-form-item>
          <div class="actions">
            <el-button type="danger" native-type="submit" :loading="busy" :disabled="banDuration === 'temporary' && !banForm.days">{{ banDuration === 'permanent' ? '永久封禁该用户' : `封禁 ${banForm.days ?? '—'} 天` }}</el-button>
            <el-button :disabled="busy" @click="closeBan()">取消</el-button>
          </div>
        </el-form>
      </div>
    </el-dialog>
  </section>
</template>

<style scoped>
.user-filters {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 8px;
}

.user-search {
  width: 210px;
  max-width: 100%;
}

.user-cell {
  display: flex;
  align-items: center;
  gap: 10px;
}

.user-cell__meta {
  display: grid;
  gap: 2px;
  min-width: 0;
}

.user-cell__email {
  font-size: var(--font-size-xs);
  overflow: hidden;
  text-overflow: ellipsis;
}

.ban-meta {
  display: grid;
  gap: 4px;
  justify-items: start;
}

.ban-meta__reason {
  font-size: var(--font-size-xs);
  line-height: 1.45;
}

.ban-summary {
  margin: 0;
  font-size: var(--font-size-sm);
  color: var(--color-text-secondary);
  line-height: 1.6;
}
</style>
