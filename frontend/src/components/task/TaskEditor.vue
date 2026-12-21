<script setup lang="ts">
import ActionWarning from '@/components/shared/ActionWarning.vue'
import { ArrowRight, BookOpen, ChevronDown, Files, Flag, FolderOpen, LockKeyhole, MapPin, Package, Plus } from '@lucide/vue'
import EditorText from '@/components/shared/EditorText.vue'
import HelpTip from '@/components/shared/HelpTip.vue'
import LimitedInput from '@/components/shared/LimitedInput.vue'
import { campusPresets } from '@/constants/campus'
import { computed, nextTick, ref, watch } from 'vue'
import type { FormInstance, FormRules } from 'element-plus'
import type { Schema } from '@/api/types'
import { matchingModes, rewardTypes, taskCategories } from '@/constants/task'
import { campusTimestamp, formatRecordTime } from '@/composables/presentation'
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

const categoryIcons = { ERRAND: Package, AGENCY: Files, TUTORING: BookOpen }
const publisherModes = { ...matchingModes, APPLICATION: '由我选人' }
const matchingOptions = Object.entries(publisherModes).map(([value, label]) => ({ value, label }))
const rewardOptions = Object.entries(rewardTypes).map(([value, label]) => ({ value, label }))
const deadlinePresets = [
  { hours: 3, label: '3 小时后' }, { hours: 12, label: '12 小时后' },
  { hours: 24, label: '明天此时' }, { hours: 72, label: '3 天后' }
]
const sectionTag = computed(() => props.embedded ? 'details' : 'section')
const showHint = ref(Boolean(form.value.routeHint))
const showExtra = ref(Boolean(form.value.rewardDescription))
const bodyPlaceholder = computed(() => {
  switch (form.value.category) {
    case 'ERRAND': return '取送物品、数量和时间…'
    case 'AGENCY': return '代办事项、材料和回执要求…'
    case 'TUTORING': return '学习主题、难点和时间…'
    default: return '任务说明'
  }
})

const insufficientPoints = computed(() => (
  !props.original && form.value.rewardType === 'ONLINE'
  && props.availablePoints !== undefined
  && (form.value.rewardAmount ?? 0) > props.availablePoints
))

const pointsEffect = computed(() => {
  const amount = form.value.rewardAmount
  if (props.original || form.value.rewardType !== 'ONLINE' || !amount) return ''
  if (insufficientPoints.value) return '可用积分不足，请调低报酬金额。'
  const remaining = props.availablePoints !== undefined ? '，还可用 ' + (props.availablePoints - amount) + ' 积分' : ''
  return '发布后将冻结 ' + amount + ' 积分' + remaining + '。'
})

const requiredText = (message: string) => ({ required: true, type: 'string' as const, whitespace: true, message })
const rules = computed<FormRules<Draft>>(() => ({
  category: [{ required: true, message: '请选择任务类型' }],
  title: [requiredText('请填写标题')],
  description: [requiredText('请填写任务说明')],
  campus: [requiredText('请选择校区')],
  location: [requiredText('请填写地点')],
  completionStandard: [requiredText('请填写验收要求')],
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

function selectCategory() {
  form.value.matchingMode = defaultMatchingMode(form.value.category)
  formRef.value?.clearValidate('category')
}

function changeReward() {
  showExtra.value = Boolean(form.value.rewardDescription)
  formRef.value?.clearValidate(['rewardDescription', 'rewardAmount'])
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
const payment = ref<HTMLElement>()
watch(insufficientPoints, insufficient => {
  if (insufficient && payment.value instanceof HTMLDetailsElement) payment.value.open = true
}, { immediate: true, flush: 'post' })
watch(() => form.value.deadline, () => {
  if (form.value.deliveryDeadline) void formRef.value?.validateField('deliveryDeadline').catch(() => false)
})

async function publish() {
  const editor = formRef.value
  if (!editor || props.busy || props.conflict) return
  if (await editor.validate().catch(() => false) && !insufficientPoints.value) {
    preview.value = true
    return
  }

  await nextTick()
  const root: HTMLElement = editor.$el
  const errors = root.querySelectorAll<HTMLElement>('.el-form-item.is-error, .points-warning')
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
    ref="formRef" :model="form" :rules="rules" :validate-on-rule-change="false"
    :disabled="busy" class="task-editor" :class="{ compact: embedded }" @submit.prevent="publish"
  >
    <div class="task-fields">
      <div class="task-content">
        <el-form-item prop="category" class="category">
          <div class="choices" role="radiogroup" aria-label="任务类型" aria-required="true">
            <label v-for="(label, value) in taskCategories" :key="value">
              <input v-model="form.category" name="task-category" type="radio" class="sr-only" :value="value" :disabled="busy" @change="selectCategory" />
              <component :is="categoryIcons[value]" :size="16" />{{ label }}
            </label>
          </div>
        </el-form-item>
        <EditorText
          v-model:title="form.title" v-model:body="form.description" title-label="任务标题"
          body-label="任务说明" body-field="description" :placeholder="bodyPlaceholder"
          :maxlength="2000" :min-rows="embedded ? 2 : 4"
        />
        <div class="field-heading">
          <h2 class="required-label">验收要求</h2>
          <el-checkbox v-model="form.requiresProof">建议交付时附图</el-checkbox>
        </div>
        <el-form-item prop="completionStandard" class="standard">
          <LimitedInput
            v-model="form.completionStandard" aria-label="验收要求" aria-required="true" type="textarea" resize="none"
            :autosize="{ minRows: 2 }" maxlength="500"
          />
        </el-form-item>

        <component :is="sectionTag" class="form-section">
          <summary v-if="embedded">地点与备注</summary>
          <div class="field-heading">
            <h2>公开地点</h2>
            <el-form-item prop="campus">
              <div class="choices campuses" role="radiogroup" aria-label="所在校区" aria-required="true">
                <label v-for="campus in campusPresets" :key="campus">
                  <input
                    v-model="form.campus" name="task-campus" type="radio" class="sr-only" :value="campus" :disabled="busy"
                    @change="formRef?.clearValidate('campus')"
                  />{{ campus }}
                </label>
              </div>
            </el-form-item>
          </div>
          <div class="locations">
            <el-form-item prop="location" label-position="top" :label="form.category === 'ERRAND' ? '取件地点' : '任务地点'">
              <el-input v-model="form.location" aria-required="true" maxlength="120" :prefix-icon="MapPin" />
            </el-form-item>
            <ArrowRight :size="17" aria-hidden="true" />
            <el-form-item prop="deliveryLocation" label-position="top" label="交付地点">
              <el-input v-model="form.deliveryLocation" :prefix-icon="Flag" maxlength="120" />
            </el-form-item>
          </div>
          <div class="hint-control">
            <button type="button" :aria-expanded="showHint" @click="showHint = !showHint">
              <LockKeyhole :size="16" />{{ showHint || form.routeHint ? '给接单人的备注' : '添加备注' }}
              <ChevronDown :size="16" />
            </button>
            <span>接单后可见</span>
          </div>
          <LimitedInput
            v-if="showHint" v-model="form.routeHint" type="textarea" aria-label="给接单人的备注" resize="none"
            :autosize="{ minRows: 2 }" maxlength="300"
          />
        </component>
      </div>

      <div class="task-settings">
        <component :is="sectionTag" class="form-section">
          <summary v-if="embedded">接单方式与时间</summary>
          <div class="field-heading">
            <h2>接单方式</h2>
            <HelpTip label="接单方式" text="直接接单时，谁先接单就由谁完成。由你选人时，选定一位申请人后任务才开始。" />
          </div>
          <el-segmented v-model="form.matchingMode" :options="matchingOptions" block aria-label="接单方式" />
          <div class="field-heading timetable">
            <h2>招募与交付</h2>
            <span>北京时间</span>
          </div>
          <el-form-item prop="deadline" class="time-input">
            <span class="required-label">招募截止</span>
            <el-date-picker
              v-model="form.deadline" type="datetime" format="YYYY/MM/DD HH:mm"
              value-format="YYYY-MM-DDTHH:mm:ss" aria-label="招募截止，必填"
            />
          </el-form-item>
          <div class="deadline-presets">
            <button
              v-for="preset in deadlinePresets" :key="preset.hours" type="button"
              :disabled="busy" @click="setDeadlineHours(preset.hours)"
            >{{ preset.label }}</button>
          </div>
          <el-form-item prop="deliveryDeadline" class="time-input">
            <span class="required-label">交付截止<HelpTip label="交付截止时间" text="须晚于招募截止，最迟为发布后 30 天。" /></span>
            <el-date-picker
              v-model="form.deliveryDeadline" type="datetime" format="YYYY/MM/DD HH:mm"
              value-format="YYYY-MM-DDTHH:mm:ss" aria-label="交付截止，必填"
              :disabled-date="disableDeliveryDate"
            />
          </el-form-item>
        </component>

        <component :is="sectionTag" ref="payment" class="form-section payment">
          <summary v-if="embedded">任务报酬<span v-if="insufficientPoints" class="points-warning"> · 可用积分不足</span></summary>
          <div v-if="!embedded" class="field-heading">
            <h2>任务报酬</h2>
            <span v-if="original">报酬已锁定</span>
            <span v-else-if="form.rewardType === 'ONLINE' && availablePoints !== undefined">可用 {{ availablePoints }} 积分</span>
          </div>
          <div v-if="original && form.rewardType" class="locked-reward">
            <strong v-if="form.rewardType === 'ONLINE'">¥{{ form.rewardAmount }}</strong>
            <span><LockKeyhole :size="16" />{{ rewardTypes[form.rewardType] }}</span>
          </div>
          <template v-else>
            <el-form-item prop="rewardType">
              <el-segmented
                v-model="form.rewardType" :options="rewardOptions" block aria-label="报酬方式"
                @change="changeReward"
              />
            </el-form-item>
            <el-form-item v-if="form.rewardType === 'ONLINE'" prop="rewardAmount" class="amount" label-position="top" label="报酬金额">
              <el-input-number
                v-model="form.rewardAmount" aria-label="报酬金额（元），必填" :precision="0"
                :controls="false" :min="1" :max="2147483647"
              >
                <template #prefix>¥</template>
                <template #suffix>站内积分支付</template>
              </el-input-number>
            </el-form-item>
            <span v-if="embedded && form.rewardType === 'ONLINE' && availablePoints !== undefined">可用 {{ availablePoints }} 积分</span>
          </template>
          <ActionWarning v-if="insufficientPoints" class="points-warning" role="status">{{ pointsEffect }}</ActionWarning>
          <p v-else-if="pointsEffect" role="status">{{ pointsEffect }}</p>
          <template v-if="form.rewardType">
            <button
              v-if="form.rewardType !== 'OFFLINE'" type="button" class="extra-control"
              :aria-expanded="showExtra" @click="showExtra = !showExtra"
            >
              <component :is="showExtra ? ChevronDown : Plus" :size="16" />补充说明
            </button>
            <el-form-item
              v-if="form.rewardType === 'OFFLINE' || showExtra" prop="rewardDescription" class="reward-note"
              label-position="top" :label="form.rewardType === 'OFFLINE' ? '线下报酬和支付方式' : undefined"
            >
              <LimitedInput
                v-model="form.rewardDescription" maxlength="200" type="textarea" resize="none" :autosize="{ minRows: 2 }"
                :aria-required="form.rewardType === 'OFFLINE'" :aria-label="form.rewardType === 'OFFLINE' ? undefined : '补充说明'"
              />
            </el-form-item>
          </template>
        </component>
      </div>
    </div>

    <footer class="editor-footer">
      <div v-if="!embedded && !original" class="editor-footer__tools">
        <router-link :to="{ name: 'task-drafts' }"><FolderOpen :size="17" />草稿箱</router-link>
      </div>
      <el-button v-if="!original" :disabled="busy || conflict" @click="emit('save', toDraftRequest(form))">保存草稿</el-button>
      <el-button type="primary" native-type="submit" :loading="busy" :disabled="insufficientPoints || conflict">
        {{ original ? '核对修改' : '核对并发布' }}
      </el-button>
    </footer>
  </el-form>

  <el-dialog v-model="preview" :title="original ? '核对修改' : '核对任务'" width="min(550px, 94vw)" append-to-body align-center>
    <div class="task-summary">
      <strong>{{ form.title }}</strong>
      <p>{{ form.description }}</p>
      <p><span>验收要求</span> {{ form.completionStandard }}{{ form.requiresProof ? '（建议附图）' : '' }}</p>
      <p><span>公开地点</span> {{ form.campus }} · {{ [form.location, form.deliveryLocation].filter(Boolean).join(' → ') }}</p>
      <p v-if="form.routeHint" class="task-note"><LockKeyhole :size="15" /> <span>给接单人的备注</span> {{ form.routeHint }}</p>
      <div class="timing">
        <span v-if="form.matchingMode">{{ publisherModes[form.matchingMode] }}</span>
        <span>招募截止 {{ formatRecordTime(form.deadline) }}</span>
        <span>交付截止 {{ formatRecordTime(form.deliveryDeadline) }}</span>
      </div>
      <p v-if="form.rewardType === 'ONLINE'">报酬 ¥{{ form.rewardAmount }}<template v-if="pointsEffect">，{{ pointsEffect }}</template></p>
      <p v-else-if="form.rewardType">{{ rewardTypes[form.rewardType] }}</p>
      <p v-if="form.rewardDescription">{{ form.rewardDescription }}</p>
    </div>
    <template #footer>
      <div class="actions">
        <ActionWarning>{{ original ? '保存后可能需要重新审核。' : '发布后不能更改报酬方式和金额。' }}</ActionWarning>
        <div class="actions">
          <el-button @click="preview = false">继续修改</el-button>
          <el-button type="primary" :loading="busy" :disabled="insufficientPoints || conflict" @click="confirmPublish">
            {{ original ? '确认保存修改' : '确认发布任务' }}
          </el-button>
        </div>
      </div>
    </template>
  </el-dialog>
</template>
<style scoped>
.task-fields {
  display: grid;
  grid-template-columns: minmax(0, 1.56fr) minmax(330px, 1fr);
  column-gap: var(--editor-pad);
  padding: 26px var(--editor-pad);
}
.task-settings { padding-left: var(--editor-pad); border-left: 1px solid var(--color-divider); }
.task-editor { --el-component-size: 38px; }
.task-editor :deep(.el-form-item) { margin: 0; }
.task-editor :deep(.el-form-item.is-error) { margin-bottom: 20px; }
.task-editor :deep(.el-form-item__error) { line-height: 1.4; white-space: normal; }
.task-editor :deep(.writing--body) { margin: 14px 0 8px; }
.task-editor :deep(.writing--title) { margin-top: 18px; }
.standard :deep(.el-textarea__inner), .form-section :deep(.el-textarea__inner) { padding: 10px 12px; }
.task-editor :deep(.el-input__prefix) { color: var(--color-text-muted); }

.choices { display: flex; flex-wrap: wrap; gap: 8px; }
.choices label {
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 6px;
  padding: 0 14px;
  min-height: 34px;
  border: 1px solid var(--color-border);
  border-radius: 99px;
  color: var(--color-text-secondary);
  cursor: pointer;
  line-height: 1.4;
}
.choices label:hover { border-color: var(--color-brand-border); color: var(--color-brand); }
.choices label:has(:checked) {
  background: var(--color-brand-soft);
  color: var(--color-brand);
  border-color: var(--color-brand-border);
  font-weight: 600;
}
.choices label:has(:focus-visible) { outline: 2px solid var(--color-brand); outline-offset: 2px; }
.field-heading {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  margin-bottom: 12px;
  gap: 4px;
}
h2 { font-size: var(--font-size-base); line-height: 1.5; margin: 0; }
.field-heading > :is(.el-checkbox, .el-form-item, span) { margin-left: auto; }
.field-heading > span, .hint-control span, .payment > :is(span, p) {
  color: var(--color-text-muted);
  font-size: var(--font-size-sm);
}
.field-heading .el-checkbox { height: 26px; color: var(--color-text-secondary); }
.form-section + .form-section, .timetable, .task-content .form-section {
  margin-top: clamp(22px, 3dvh, 28px);
}
.campuses { gap: 2px; }
.campuses label { padding: 0 10px; min-height: 30px; border-radius: var(--radius-control); border: 0; }
.locations {
  display: grid;
  grid-template-columns: 1fr auto 1fr;
  align-items: start;
  gap: 10px;
  color: var(--color-text-muted);
}
.task-editor :deep(.el-form-item__label) { line-height: 20px; margin-bottom: 5px; }
.locations > svg { margin-top: 35px; }
.hint-control, .locked-reward, .locked-reward span { display: flex; align-items: center; gap: 6px; color: var(--color-text-secondary); }
.hint-control { margin-top: 12px; flex-wrap: wrap; gap: 4px 14px; }
.hint-control button, .extra-control, .deadline-presets button {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  background: transparent;
  padding: 5px 0;
  border: 0;
  font-size: 14px;
  color: inherit;
}
.hint-control button:hover, .extra-control { color: var(--color-brand); }
.hint-control button[aria-expanded="true"] svg:last-child { transform: rotate(180deg); }
.hint-control + .el-textarea { margin-top: 6px; }

.el-segmented {
  --el-segmented-bg-color: var(--color-surface-subtle);
  --el-segmented-color: var(--color-text-secondary);
  --el-segmented-item-selected-bg-color: var(--color-surface);
  --el-segmented-item-selected-color: var(--color-brand);
  --el-segmented-padding: 3px;
  width: 100%;
  min-height: 38px;
  overflow: hidden;
  border-radius: var(--radius-control);
}
.el-segmented :deep(.el-segmented__item-selected) { box-shadow: 0 1px 4px rgb(35 31 62 / 14%); }
.el-segmented :deep(.is-selected) { font-weight: 600; }
.time-input :deep(.el-form-item__content) { flex-wrap: nowrap; gap: 6px; }
.time-input :deep(.el-form-item__content > span) { flex: 0 0 82px; color: var(--color-text-secondary); }
.time-input :deep(.el-date-editor) { width: auto; flex: 1; }
.deadline-presets { display: flex; justify-content: space-between; gap: 4px; margin: 8px 0 12px; }
.deadline-presets button {
  padding: 4px 6px;
  font-size: var(--font-size-sm);
  color: var(--color-text-secondary);
  background: var(--color-surface-subtle);
  border-radius: var(--radius-sm);
}
.deadline-presets button:hover { background: var(--color-brand-soft); color: var(--color-brand); }
.payment .amount, .payment .reward-note { margin-top: 12px; }
.amount .el-input-number { width: 100%; }
.amount :deep(.el-input__inner), .amount :deep(.el-input__prefix) {
  text-align: left;
  color: var(--color-brand);
  font-weight: 700;
  font-size: var(--font-size-lg);
}
.amount :deep(.el-input__prefix) { padding-right: 5px; }
.amount :deep(.el-input__inner::placeholder) { font-size: 14px; font-weight: 400; }
.amount :deep(.el-input__suffix) { color: var(--color-text-muted); font-size: var(--font-size-sm); }
.payment > p, .payment > .points-warning { margin: 8px 0 0; }
.payment[open] summary .points-warning { display: none; }
.payment .points-warning { color: var(--color-warning-text); }
.extra-control { margin-top: 8px; }
.locked-reward { justify-content: space-between; font-size: 14px; }
.locked-reward strong { color: var(--color-brand); font-size: var(--font-size-2xl); }

.task-summary { display: grid; gap: 12px; overflow-wrap: anywhere; white-space: pre-wrap; line-height: 1.7; }
.task-summary p span { margin-right: 8px; }
.task-summary p { margin: 0; }
.task-summary strong { color: var(--color-text); }
.task-summary > strong:first-child { font-size: var(--font-size-lg); }
.task-note, .timing { padding: 10px 12px; border-radius: var(--radius-control); background: var(--color-surface-subtle); }
.task-note { background: var(--color-brand-soft); }
.task-note svg { vertical-align: middle; }
.timing { display: flex; flex-wrap: wrap; gap: 6px 18px; }

.compact { display: flex; flex: 1 0 auto; flex-direction: column; --editor-title-size: 19px; --editor-pad: 0px; }
.compact .task-fields { display: block; padding: 0; }
.compact .task-settings { padding: 0; border: 0; }
.compact .form-section { margin: 0; padding: 0; border-top: 1px solid var(--color-divider); }
.compact .task-content .form-section { margin-top: 10px; border-top: 0; }
.compact .form-section[open] { padding-bottom: 14px; }
.compact summary { padding: 12px 0; cursor: pointer; color: var(--color-text-secondary); font-weight: 600; font-size: 14px; }
.compact summary:hover { color: var(--color-brand); }
.compact .editor-footer {
  position: sticky;
  z-index: 2;
  bottom: 0;
  margin-top: auto;
  padding-block: 12px;
  background: var(--color-surface);
}
@media (min-width: 901px) and (max-height: 800px) {
  .task-fields { padding-block: 18px; }
  .task-editor :deep(.writing--title) { margin-top: 14px; }
  .task-editor :deep(.writing--body) { margin: 10px 0 4px; }
  .field-heading { margin-bottom: 9px; }
  .editor-footer { padding-block: 10px; }
}
@media (max-width: 900px) {
  .task-fields { display: block; padding-block: 20px; }
  .task-settings { margin-top: 20px; padding: 20px 0 0; border: 0; border-top: 1px solid var(--color-divider); }
  .compact .task-settings { margin: 0; }
  .compact .editor-footer { position: static; }
  .deadline-presets { justify-content: flex-start; gap: 8px; }
}
@media (max-width: 520px) {
  .category .choices { width: 100%; gap: 5px; }
  .category label { padding: 0 4px; gap: 4px; flex: 1; font-size: var(--font-size-sm); }
  .campuses label { padding-inline: 8px; }
  .locations { grid-template-columns: 1fr; }
  .locations > svg { display: none; }
  .deadline-presets { justify-content: space-between; gap: 2px; }
  .time-input :deep(.el-form-item__content > span) { flex-basis: 78px; }
}
@media (max-width: 370px) {
  .category label svg { display: none; }
  .campuses label { padding-inline: 6px; }
  .deadline-presets button { padding-inline: 4px; }
}
</style>
