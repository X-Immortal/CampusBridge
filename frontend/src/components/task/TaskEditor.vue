<script setup lang="ts">
import HelpTip from '@/components/shared/HelpTip.vue'
import LimitedInput from '@/components/shared/LimitedInput.vue'
import { campusPresets } from '@/constants/campus'
import { computed, nextTick, ref, watch } from 'vue'
import type { FormInstance, FormRules } from 'element-plus'
import type { Schema } from '@/api/types'
import { matchingModes, rewardTypes, taskCategories } from '@/constants/task'
import { campusTimestamp } from '@/composables/presentation'
import { deadlineInFuture, deliveryLimit, deliveryTimeError } from '@/composables/task/taskState'
import { defaultMatchingMode, toCreateTaskRequest, toDraftRequest } from '@/composables/task/taskForm'

type Draft = Schema<'SaveTaskDraftRequest'>

const form = defineModel<Draft>({ required: true })
const props = defineProps<{ embedded?: boolean; busy?: boolean; availablePoints?: number; original?: Schema<'TaskDetailView'>; conflict?: boolean }>()
const emit = defineEmits<{
  save: [body: Draft]
  publish: [body: Schema<'CreateTaskRequest'>]
}>()
const formRef = ref<FormInstance>()

const insufficientPoints = computed(() => (
  !props.original && form.value.rewardType === 'ONLINE'
  && props.availablePoints !== undefined
  && (form.value.rewardAmount ?? 0) > props.availablePoints
))

const requiredText = (message: string) => ({ required: true, type: 'string' as const, whitespace: true, message })
const rules = computed<FormRules<Draft>>(() => ({
  category: [{ required: true, message: '请选择任务品类' }],
  title: [requiredText('请填写标题')],
  description: [requiredText('请填写任务说明')],
  campus: [requiredText('请选择校区')],
  location: [requiredText('请填写地点')],
  completionStandard: [requiredText('请填写交付标准')],
  deadline: [{
    required: true,
    validator: (_rule, value: string, callback) => {
      callback(deadlineInFuture(value) ? undefined : new Error('请选择未来的招募截止时间'))
    }
  }],
  deliveryDeadline: [{
    required: true,
    validator: (_rule, value: string, callback) => {
      const message = deliveryTimeError(value, form.value.deadline, props.original?.createdAt)
      callback(message ? new Error(message) : undefined)
    }
  }],
  rewardType: [{ required: true, message: '请选择报酬方式' }],
  rewardAmount: form.value.rewardType === 'ONLINE'
    ? [{ required: true, type: 'integer', min: 1, max: 2_147_483_647, message: '请输入正整数金额（元）' }]
    : [],
  rewardDescription: form.value.rewardType === 'OFFLINE' ? [requiredText('请填写线下报酬说明')] : []
}))

function selectCategory(category: Draft['category']) {
  form.value.matchingMode = defaultMatchingMode(category)
}

function formatBeijingLocal(date: Date) {
  const parts = new Intl.DateTimeFormat('en-CA', {
    timeZone: 'Asia/Shanghai',
    year: 'numeric',
    month: '2-digit',
    day: '2-digit',
    hour: '2-digit',
    minute: '2-digit',
    second: '2-digit',
    hour12: false
  }).formatToParts(date)
  const get = (type: string) => parts.find(p => p.type === type)?.value ?? '00'
  return `${get('year')}-${get('month')}-${get('day')}T${get('hour')}:${get('minute')}:${get('second')}`
}

function setDeadlineHours(hours: number) {
  form.value.deadline = formatBeijingLocal(new Date(Date.now() + hours * 3_600_000))
  formRef.value?.clearValidate('deadline')
}

function disableDeliveryDate(date: Date) {
  const start = campusTimestamp(formatBeijingLocal(date).slice(0, 10) + 'T00:00:00')
  return start > deliveryLimit(props.original?.createdAt) || start + 86_400_000 <= Math.max(Date.now(), campusTimestamp(form.value.deadline) || 0)
}

const preview = ref(false)
const payment = ref<HTMLDetailsElement>()
watch(insufficientPoints, insufficient => {
  if (insufficient && payment.value) payment.value.open = true
}, { flush: 'post' })

async function publish() {
  const editor = formRef.value
  if (!editor || props.busy || props.conflict) return
  if (await editor.validate().catch(() => false) && !insufficientPoints.value) {
    preview.value = true
    return
  }

  await nextTick()
  const root: HTMLElement = editor.$el
  const errors = root.querySelectorAll<HTMLElement>('.el-form-item.is-error, .el-alert')
  for (const field of errors) {
    const section = field.closest('details')
    if (section) section.open = true
  }
  errors[0]?.scrollIntoView({ block: 'center' })
}

function confirmPublish() {
  preview.value = false
  const body = toCreateTaskRequest(form.value)
  if (body) emit('publish', body)
}
</script>

<template>
  <el-form
    ref="formRef"
    label-position="top"
    :model="form"
    :rules="rules"
    :validate-on-rule-change="false"
    :disabled="busy"
    class="task-editor-form"
    :class="{ compact: embedded }"
    @submit.prevent="publish"
  >
    <fieldset class="form-group">
      <legend :class="embedded ? 'sr-only' : 'form-group__title'">任务要求</legend>
      <p class="muted">公开内容请勿留联系方式，可通过私信沟通。</p>
      <div class="form-row-2 subject-fields">
        <el-form-item prop="category" label="任务品类">
          <el-select v-model="form.category" clearable placeholder="选择任务品类" style="width: 100%" @change="selectCategory">
            <el-option v-for="(label, value) in taskCategories" :key="value" :label="label" :value="value" />
          </el-select>
        </el-form-item>
        <el-form-item prop="title" label="任务标题">
          <LimitedInput v-model="form.title" maxlength="100" placeholder="例如：从菜鸟驿站取快递送到 9 栋" />
        </el-form-item>
      </div>
      <el-form-item prop="description" label="任务说明">
        <LimitedInput v-model="form.description" type="textarea" :rows="embedded ? 2 : 4" maxlength="2000" :placeholder="form.category === 'TUTORING' ? '学习主题、难点和时间要求' : form.category === 'AGENCY' ? '办理事项、材料和回执要求' : '工作量、取送要求和时间安排'" />
      </el-form-item>
      <el-form-item prop="completionStandard" label="验收要求">
        <LimitedInput
          v-model="form.completionStandard"
          type="textarea"
          :rows="embedded ? 2 : 3"
          maxlength="500"
          placeholder="怎样算完成任务？"
        />
      </el-form-item>

      <el-form-item prop="requiresProof">
        <el-checkbox v-model="form.requiresProof">建议接单者交付时附图</el-checkbox>
      </el-form-item>
    </fieldset>

    <details class="form-section" :open="!embedded">
      <summary class="form-group__title">地点与交付提示</summary>
      <div class="form-group">
        <p class="muted">地点公开可见，门牌和取件码请填在私密提示里。</p>
        <el-form-item prop="campus" label="所在校区">
          <div class="campus-presets" role="radiogroup" aria-label="所在校区">
            <button
              v-for="preset in campusPresets"
              :key="preset"
              type="button"
              role="radio"
              :disabled="busy"
              class="campus-choice"
              :class="{ 'is-active': form.campus === preset }"
              :aria-checked="form.campus === preset"
              @click="form.campus = preset"
            >
              {{ preset }}
            </button>
          </div>
        </el-form-item>

        <div class="form-row-2">
          <el-form-item prop="location" :label="form.category === 'ERRAND' ? '取件地点' : '任务地点'">
            <el-input v-model="form.location" maxlength="120" placeholder="例如：菜鸟驿站 / 图书馆二楼" />
          </el-form-item>
          <el-form-item prop="deliveryLocation" label="送达地点（选填）">
            <el-input v-model="form.deliveryLocation" maxlength="120" placeholder="例如：宿舍楼下" />
          </el-form-item>
        </div>

        <el-form-item prop="routeHint" label="私密交付提示（选填）">
          <LimitedInput
            v-model="form.routeHint"
            type="textarea"
            :rows="2"
            maxlength="300"
            placeholder="接单后对方可见"
          />
        </el-form-item>
      </div>
    </details>

    <details class="form-section" :open="!embedded">
      <summary class="form-group__title">招募与交付<span class="time-zone">北京时间</span></summary>
      <div class="form-group">
        <el-form-item prop="matchingMode" label="接单方式">
          <el-select v-model="form.matchingMode" clearable placeholder="选择接单方式" style="width: 100%">
            <el-option v-for="(label, value) in matchingModes" :key="value" :label="label" :value="value" />
          </el-select>
        </el-form-item>
        <el-form-item prop="deadline" label="招募截止时间">
          <div class="deadline-field">
            <el-date-picker
              v-model="form.deadline"
              type="datetime"
              format="YYYY-MM-DD HH:mm"
              value-format="YYYY-MM-DDTHH:mm:ss"
              placeholder="请选择招募截止时间"
            />
            <div class="deadline-presets">
              <button type="button" class="filter-chip" :disabled="busy" @click="setDeadlineHours(3)">3 小时后</button>
              <button type="button" class="filter-chip" :disabled="busy" @click="setDeadlineHours(12)">12 小时后</button>
              <button type="button" class="filter-chip" :disabled="busy" @click="setDeadlineHours(24)">明天此时</button>
              <button type="button" class="filter-chip" :disabled="busy" @click="setDeadlineHours(72)">3 天后</button>
            </div>
          </div>
        </el-form-item>

        <el-form-item prop="deliveryDeadline" label="交付截止时间" class="delivery-deadline">
          <el-date-picker
            v-model="form.deliveryDeadline"
            type="datetime"
            format="YYYY-MM-DD HH:mm"
            value-format="YYYY-MM-DDTHH:mm:ss"
            :disabled-date="disableDeliveryDate"
            placeholder="请选择交付截止时间"
          />
          <HelpTip label="交付截止时间" text="须晚于招募截止，最迟为发布后 30 天。" />
        </el-form-item>
      </div>
    </details>

    <details ref="payment" class="form-section" :open="!embedded">
      <summary class="form-group__title">任务报酬<span v-if="insufficientPoints" class="points-warning">可用积分不足</span></summary>
      <div class="form-group">
        <el-form-item prop="rewardType" label="报酬方式">
          <el-radio-group v-model="form.rewardType" :disabled="!!original">
            <el-radio-button v-for="(label, value) in rewardTypes" :key="value" :value="value">{{ label }}</el-radio-button>
          </el-radio-group>
        </el-form-item>

        <div v-if="form.rewardType === 'ONLINE'" class="points-row">
          <el-form-item prop="rewardAmount" label="报酬金额（元）">
            <el-input-number v-model="form.rewardAmount" :disabled="!!original" :min="1" :max="2147483647" :precision="0" controls-position="right" />
          </el-form-item>
          <div class="payment-channel">
            <strong>站内积分支付</strong>
            <span v-if="original">沿用已冻结的 {{ form.rewardAmount }} 积分。</span>
            <span v-else class="tabular">当前可用 {{ availablePoints ?? '—' }} 积分</span>
            <span v-if="!original && availablePoints !== undefined && form.rewardAmount && !insufficientPoints" class="tabular">
              发布后冻结 {{ form.rewardAmount }} 积分，还可用 {{ availablePoints - form.rewardAmount }} 积分
            </span>
          </div>
          <el-alert
            v-if="insufficientPoints"
            type="warning"
            show-icon
            :closable="false"
            :title="`当前可用积分 ${availablePoints} 不足，请降低金额，或签到后再发布`"
          />
        </div>

        <el-form-item
          prop="rewardDescription"
          :label="form.rewardType === 'OFFLINE' ? '线下报酬说明' : '补充说明（选填）'"
        >
          <LimitedInput
            v-model="form.rewardDescription"
            maxlength="200"
            :placeholder="form.rewardType === 'OFFLINE' ? '例如：请喝一杯奶茶 / 现场面议' : undefined"
          />
        </el-form-item>
      </div>
    </details>

    <div class="editor-footer">
      <el-button v-if="!original" :disabled="busy || conflict" @click="emit('save', toDraftRequest(form))">保存草稿</el-button>
      <el-button type="primary" native-type="submit" :loading="busy" :disabled="insufficientPoints || conflict">{{ original ? '核对修改' : '核对并发布' }}</el-button>
    </div>
  </el-form>
  <el-dialog v-model="preview" title="核对任务" width="min(520px, 94vw)" append-to-body>
    <div class="task-summary">
      <strong>{{ form.title }}</strong>
      <p>{{ form.description }}</p>
      <p>验收标准 · {{ form.completionStandard }}{{ form.requiresProof ? '（建议附图）' : '' }}</p>
      <p>{{ [form.campus, form.location, form.deliveryLocation].filter(Boolean).join(' → ') }}</p>
      <p v-if="form.routeHint" class="private-hint">私密交付提示 · {{ form.routeHint }}</p>
      <p>{{ form.matchingMode === 'APPLICATION' ? '申请挑人' : '先到先得' }}</p>
      <div class="actions">
        <span>招募截止 {{ form.deadline?.replace('T', ' ') }}</span>
        <span>交付截止 {{ form.deliveryDeadline?.replace('T', ' ') }}</span>
      </div>
      <p v-if="original && form.rewardType === 'ONLINE'">报酬 ¥{{ form.rewardAmount }} · 沿用已冻结的 {{ form.rewardAmount }} 积分</p>
      <p v-else-if="form.rewardType === 'ONLINE'">报酬 ¥{{ form.rewardAmount }} · 发布时冻结 {{ form.rewardAmount }} 积分<span v-if="!original && availablePoints !== undefined && form.rewardAmount">，剩余可用 {{ availablePoints - form.rewardAmount }} 积分</span></p>
      <p v-else>{{ form.rewardType === 'OFFLINE' ? '线下协商' : '无偿' }} · 不冻结积分</p>
      <p v-if="form.rewardDescription">{{ form.rewardDescription }}</p>
      <strong v-if="original">保存将取消剩余待选申请，任务可能需要重新审核。</strong>
      <strong v-else>发布后报酬类型与金额锁定。</strong>
    </div>
    <template #footer>
      <el-button @click="preview = false">继续修改</el-button>
      <el-button type="primary" :loading="busy" :disabled="insufficientPoints || conflict" @click="confirmPublish">{{ original ? '确认保存修改' : '确认发布任务' }}</el-button>
    </template>
  </el-dialog>
</template>

<style scoped>
.task-summary { display: grid; gap: 12px; max-height: 54dvh; overflow: auto; overflow-wrap: anywhere; white-space: pre-wrap; }
.task-summary p { margin: 0; }
.private-hint { padding: 10px; background: var(--color-surface-muted); border-left: 3px solid var(--color-primary); }

.payment-channel { display: flex; flex-wrap: wrap; gap: 8px 16px; align-items: center; padding: 14px 16px; background: var(--color-surface-subtle); border-radius: var(--radius-control); margin-bottom: 12px; }

.points-warning { margin-left: 10px; color: var(--color-warning-text); }
.task-editor-form {
  display: grid;
  gap: 24px;
}

.form-group {
  margin: 0;
  padding: 0;
  border: none;
  display: grid;
  gap: 4px;
}

.form-section { padding-top: 20px; }
.form-section > summary { cursor: pointer; }
.form-section > summary:hover { color: var(--color-brand); }
.form-section > summary::marker { font-size: var(--font-size-xs); color: var(--color-text-muted); }

.form-group__title {
  font-size: var(--font-size-base);
  font-weight: 700;
  color: var(--color-text);
  margin-bottom: 12px;
  padding: 0;
}

.form-row-2 {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 0 16px;
}

.subject-fields { grid-template-columns: min(30%, 154px) minmax(0, 1fr); }

.time-zone { margin-left: 8px; font-weight: 400; font-size: var(--font-size-sm); color: var(--color-text-muted); }

.delivery-deadline :deep(.el-form-item__content) { column-gap: 6px; }

.deadline-field {
  display: grid;
  gap: 8px;
  width: 100%;
}

.campus-presets,
.deadline-presets {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
}

.campus-choice {
  height: 34px;
  padding: 0 16px;
  border: 1px solid var(--color-border);
  border-radius: var(--radius-control);
  background: var(--color-surface);
  color: var(--color-text-secondary);
  font-size: var(--font-size-sm);
  font-weight: 500;
  transition: background-color var(--transition-fast), color var(--transition-fast), border-color var(--transition-fast);
}

.campus-choice:hover {
  border-color: var(--color-brand-border);
  color: var(--color-brand);
}

.campus-choice.is-active {
  background: var(--color-brand-soft);
  border-color: var(--color-brand-border);
  color: var(--color-brand);
  font-weight: 700;
}

.points-row {
  display: grid;
  gap: 8px;
  margin-bottom: 8px;
}

.editor-footer {
  display: flex;
  flex-wrap: wrap;
  justify-content: flex-end;
  gap: 10px;
  padding-top: 16px;
}
.editor-footer .el-button + .el-button { margin-left: 0; }
.task-editor-form.compact {
  display: flex;
  flex: 1 0 auto;
  flex-direction: column;
  gap: 0;
}
.compact .form-group { padding-bottom: 6px; }
.compact .subject-fields { margin-bottom: 4px; }
.compact .form-section { border-top: 1px solid var(--color-divider); padding: 0; }
.compact .form-group__title {
  padding-block: 9px;
  margin: 0;
  font-size: var(--font-size-sm);
  font-weight: 600;
  color: var(--color-text-secondary);
}
.compact .form-section[open] .form-group__title { margin-bottom: 6px; color: var(--color-text); }
.compact .muted { margin: 0 0 10px; }
.compact :deep(.el-form-item) { margin-bottom: 10px; }
.compact :deep(.el-form-item.is-error) { margin-bottom: 18px; }
.compact :deep(.el-form-item__label) { margin-bottom: 4px; }
.compact :deep(.el-textarea__inner) { height: 60px; }
.compact .editor-footer {
  position: sticky;
  bottom: 0;
  z-index: 2;
  background: var(--color-surface);
  margin-top: auto;
  padding: 13px 0;
  border-top: 1px solid var(--color-divider);
}
@media (min-width: 881px) and (min-height: 860px) {
  .compact > fieldset :deep(.el-textarea__inner) { height: 96px; }
  .compact .form-group__title { padding-block: 11px; }
}
@media (max-width: 880px) {
  .compact .editor-footer { position: static; }
}

@media (max-width: 640px) {
  .form-row-2 {
    grid-template-columns: 1fr;
  }
}
</style>
