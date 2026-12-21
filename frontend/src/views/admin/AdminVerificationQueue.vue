<script setup lang="ts">
import { nextTick, ref, watch } from 'vue'
import { Search, X } from '@lucide/vue'
import { approveVerification, listVerifications, rejectVerification } from '@/api/admin'
import type { Query, Schema } from '@/api/types'
import { formatDateTime } from '@/composables/presentation'
import { useAdminPage } from '@/composables/useAdminPage'
import { useUnsavedChanges } from '@/composables/useUnsavedChanges'
import { useAction } from '@/composables/useRequest'
import { verificationStatuses } from '@/constants/account'
import ReviewActions from '@/components/admin/ReviewActions.vue'
import BusinessImage from '@/components/shared/BusinessImage.vue'
import DisplayLabel from '@/components/shared/DisplayLabel.vue'
import LoadState from '@/components/shared/LoadState.vue'
import ResizableColumns from '@/components/shared/ResizableColumns.vue'
import PagePagination from '@/components/shared/PagePagination.vue'

type VerificationStatus = Query<'listVerifications'>['status']

const emit = defineEmits<{ 'queue-changed': [] }>()
const status = ref<VerificationStatus>('PENDING')
const keyword = ref('')
const submittedKeyword = ref('')
const { data, loading, error, page, reload, reset } = useAdminPage(page => listVerifications({
  status: status.value,
  keyword: submittedKeyword.value || undefined,
  page
}))
const { busy, run } = useAction()
const reasons = ref<Record<number, string>>({})
useUnsavedChanges(() => Object.values(reasons.value).some(reason => !!reason.trim()), () => busy.value)
const detailPanel = ref<HTMLElement>()
const selected = ref<Schema<'VerificationDetail'>>()

const statusTabs: { value: VerificationStatus; label: string }[] = [
  { value: 'PENDING', label: verificationStatuses.PENDING },
  { value: 'VERIFIED', label: verificationStatuses.VERIFIED },
  { value: 'REJECTED', label: verificationStatuses.REJECTED },
  { value: undefined, label: '全部记录' }
]

watch([status, submittedKeyword], () => {
  selected.value = undefined
  reset()
})

watch(data, page => {
  if (selected.value) selected.value = page?.items?.find(item => item.id === selected.value?.id)
})

function submitSearch() {
  submittedKeyword.value = keyword.value.trim()
}

function clearSearch() {
  keyword.value = ''
  submittedKeyword.value = ''
}

async function selectItem(item: Schema<'VerificationDetail'>) {
  selected.value = selected.value?.id === item.id ? undefined : item
  await nextTick()
  const panel = detailPanel.value
  if (!panel) return
  panel.focus({ preventScroll: true })
  if (getComputedStyle(panel).position === 'static') panel.scrollIntoView({ block: 'start' })
}

async function review(reason?: string) {
  const id = selected.value?.id
  if (!id) return
  const success = await run(
    () => reason ? rejectVerification(id, { reason }) : approveVerification(id),
    reason ? '已驳回实名认证申请' : '已通过实名认证'
  )
  if (success) {
    delete reasons.value[id]
    selected.value = undefined
  }
  await reload()
  emit('queue-changed')
}
</script>

<template>
  <section class="stack">
    <div class="view-toolbar">
      <div class="view-toolbar__left">
        <h1 class="section-title">实名认证审核</h1>
      </div>
      <div class="verif-filters">
        <div class="segment-group" role="group" aria-label="实名状态筛选">
          <button
            v-for="tab in statusTabs"
            :key="tab.label"
            type="button"
            class="segment-btn"
            :class="{ 'is-active': status === tab.value }"
            @click="status = tab.value"
          >
            {{ tab.label }}
          </button>
        </div>
        <form class="verif-search" @submit.prevent="submitSearch">
          <el-input v-model="keyword" size="small" placeholder="搜索昵称、学校或院系…" clearable @clear="clearSearch">
            <template #prefix><Search :size="14" aria-hidden="true" /></template>
          </el-input>
        </form>
      </div>
    </div>

    <ResizableColumns class="verif-workspace" :disabled="!selected" name="verification" label="调整实名材料宽度"
      right :min="320" :initial="380" :max="560" :reserve="580">
      <section class="paper-surface task-subsection verif-table-wrap">
        <LoadState skeleton="table" :loading="loading" :error="error" @retry="reload">
          <el-table :data="data?.items ?? []" row-key="id" empty-text="当前筛选下没有实名认证记录">
            <el-table-column prop="realName" label="申请人" min-width="96" show-overflow-tooltip />
            <el-table-column label="学号" min-width="116">
              <template #default="{ row }"><span class="mono">{{ row.studentNumber }}</span></template>
            </el-table-column>
            <el-table-column v-if="!selected" prop="school" label="学校" min-width="110" show-overflow-tooltip />
            <el-table-column v-if="!selected" prop="department" label="院系" min-width="110" show-overflow-tooltip />
            <el-table-column label="状态" width="90">
              <template #default="{ row }"><DisplayLabel :value="row.status" :labels="verificationStatuses" /></template>
            </el-table-column>
            <el-table-column label="提交时间" min-width="136">
              <template #default="{ row }"><span class="muted tabular">{{ formatDateTime(row.createdAt) }}</span></template>
            </el-table-column>
            <el-table-column label="操作" width="76" align="right">
              <template #default="{ row }">
                <el-button type="primary" link @click="selectItem(row)">
                  {{ selected?.id === row.id ? '收起' : row.status === 'PENDING' ? '审核' : '查看' }}
                </el-button>
              </template>
            </el-table-column>
          </el-table>
        </LoadState>
        <PagePagination v-model="page" :total="data?.total" :size="data?.size" />
      </section>

      <aside ref="detailPanel" tabindex="-1" v-if="selected" class="paper-surface verif-detail" aria-label="实名材料详情">
        <header class="verif-detail__head">
          <h2>实名申请材料</h2>
          <button type="button" class="quiet-control verif-detail__close" aria-label="关闭详情" @click="selected = undefined">
            <X :size="15" aria-hidden="true" />
          </button>
        </header>

        <dl class="verif-meta">
          <div>
            <dt>真实姓名</dt>
            <dd>{{ selected.realName }}</dd>
          </div>
          <div>
            <dt>用户</dt>
            <dd>
              <router-link v-if="selected.userId" class="action-link mono" :to="{ name: 'admin-user', params: { userId: selected.userId } }">
                #{{ selected.userId }}
              </router-link>
              <span v-else class="muted">—</span>
            </dd>
          </div>
          <div>
            <dt>学号</dt>
            <dd class="mono">{{ selected.studentNumber }}</dd>
          </div>
          <div>
            <dt>状态</dt>
            <dd><DisplayLabel :value="selected.status" :labels="verificationStatuses" /></dd>
          </div>
          <div>
            <dt>学校</dt>
            <dd>{{ selected.school }}</dd>
          </div>
          <div>
            <dt>院系</dt>
            <dd>{{ selected.department ?? '—' }}</dd>
          </div>
          <div v-if="selected.reviewedAt"><dt>审核时间</dt><dd>{{ formatDateTime(selected.reviewedAt) }}</dd></div>
          <div v-if="selected.reviewerId"><dt>审核人</dt><dd>#{{ selected.reviewerId }}</dd></div>
          <div v-if="selected.rejectReason" class="verif-meta__full">
            <dt>驳回原因</dt>
            <dd>{{ selected.rejectReason }}</dd>
          </div>
        </dl>

        <div class="verif-evidence">
          <span class="verif-evidence__label">证明材料</span>
          <BusinessImage v-if="selected.evidenceUrl" :src="selected.evidenceUrl" alt="实名证明" fit="contain" class="verif-evidence__img" />
          <span v-else class="muted">暂无证明图片</span>
        </div>

        <ReviewActions v-if="selected.id && selected.status === 'PENDING'" :key="selected.id" v-model:reason="reasons[selected.id]"
          :busy="busy" :reason-limit="200" @approve="review()" @reject="review" />
      </aside>
    </ResizableColumns>
  </section>
</template>

<style scoped>
.verif-detail { scroll-margin-top: calc(var(--header-offset, 60px) + 20px); }

.verif-filters {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 8px;
}

.verif-search {
  width: 210px;
  max-width: 100%;
}

.verif-workspace {
  display: grid;
  gap: 16px;
  align-items: start;
  grid-template-columns: minmax(0, 1fr);
}

.verif-workspace.is-split {
  grid-template-columns: minmax(0, 1fr) var(--pane-width);
}

.verif-workspace :deep(.pane-divider) {
  right: -14px;
}

.verif-workspace :deep(.pane-divider::before) {
  left: 5px;
}

.verif-table-wrap {
  min-width: 0;
}

.verif-workspace.is-split .verif-detail {
  position: sticky;
  top: 20px;
}

.verif-detail {
  display: grid;
  gap: 16px;
  padding: 18px 20px;
}

.verif-detail__head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
  padding-bottom: 10px;
  border-bottom: 1px solid var(--color-border-soft);
}

.verif-detail__head h2 {
  margin: 0;
  font-size: var(--font-size-base);
  font-weight: 700;
  color: var(--color-text);
}

.verif-detail__close {
  min-height: 28px;
  padding: 4px 6px;
}

.verif-meta {
  margin: 0;
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 10px 14px;
}

.verif-meta > div {
  display: grid;
  gap: 2px;
}

.verif-meta__full {
  grid-column: 1 / -1;
}

.verif-meta dt {
  margin: 0;
  font-size: var(--font-size-xs);
  color: var(--color-text-muted);
}

.verif-meta dd {
  margin: 0;
  font-size: var(--font-size-sm);
  color: var(--color-text);
  overflow-wrap: anywhere;
}

.verif-evidence {
  display: grid;
  gap: 8px;
}

.verif-evidence__label {
  font-size: var(--font-size-xs);
  color: var(--color-text-muted);
}

.verif-evidence__img {
  width: 100%;
  max-height: max(240px, calc(var(--pane-width, 360px) * 2 / 3));
  border-radius: var(--radius-control);
  border: 1px solid var(--color-border-soft);
  background: var(--color-surface-subtle);
}
</style>
