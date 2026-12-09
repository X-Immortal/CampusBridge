<script setup lang="ts">
import { computed, ref } from 'vue'
import type { FormInstance, FormRules } from 'element-plus'
import type { Schema } from '@/api/types'
import { matchingModes, rewardTypes, taskCategories } from '@/constants/task'
import { deadlineInFuture } from '@/composables/task/taskState'
import { defaultMatchingMode, toCreateTaskRequest, toDraftRequest } from '@/composables/task/taskForm'

type Draft = Schema<'SaveTaskDraftRequest'>

const form = defineModel<Draft>({ required: true })
const props = defineProps<{ busy?: boolean; availablePoints?: number }>()
const emit = defineEmits<{
  save: [body: Draft]
  publish: [body: Schema<'CreateTaskRequest'>]
}>()
const formRef = ref<FormInstance>()

const defaultCampuses = ['仙林', '鼓楼', '浦口', '苏州']
const campusOptions = computed(() => {
  const current = form.value.campus?.trim()
  if (current && !defaultCampuses.includes(current)) return [...defaultCampuses, current]
  return defaultCampuses
})

const insufficientPoints = computed(() => (
  form.value.rewardType === 'ONLINE'
  && props.availablePoints !== undefined
  && (form.value.rewardAmount ?? 0) > props.availablePoints
))

const requiredText = (message: string) => ({ required: true, type: 'string' as const, whitespace: true, message })
const rules = computed<FormRules<Draft>>(() => ({
  category: [{ required: true, message: '请选择任务品类' }],
  title: [requiredText('请填写标题')],
  description: [requiredText('请填写任务说明')],
  campus: [requiredText('请填写校区')],
  location: [requiredText('请填写地点')],
  completionStandard: [requiredText('请填写交付标准')],
  deadline: [{
    required: true,
    validator: (_rule, value: string, callback) => {
      callback(deadlineInFuture(value) ? undefined : new Error('请选择未来的招募截止时间'))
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

async function publish() {
  if (!await formRef.value?.validate().catch(() => false)) return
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
    @submit.prevent="publish"
  >
    <fieldset class="form-group">
      <legend class="form-group__title">基本信息</legend>
      <div class="form-row-2">
        <el-form-item prop="category" label="任务品类">
          <el-select v-model="form.category" clearable placeholder="选择任务品类" style="width: 100%" @change="selectCategory">
            <el-option v-for="(label, value) in taskCategories" :key="value" :label="label" :value="value" />
          </el-select>
        </el-form-item>
        <el-form-item prop="matchingMode" label="如何确定接单者">
          <el-select v-model="form.matchingMode" clearable placeholder="选择接单方式" style="width: 100%">
            <el-option v-for="(label, value) in matchingModes" :key="value" :label="label" :value="value" />
          </el-select>
        </el-form-item>
      </div>
      <el-form-item prop="title" label="任务标题">
        <el-input v-model="form.title" maxlength="100" show-word-limit placeholder="一句话说明需要帮忙的事情，例如：仙林菜鸟驿站代取快递至 9 栋" />
      </el-form-item>
      <el-form-item prop="description" label="任务说明">
        <el-input v-model="form.description" type="textarea" :rows="4" maxlength="2000" show-word-limit placeholder="说明具体需求和时间要求；请使用站内沟通，不填写联系方式" />
      </el-form-item>
    </fieldset>

    <fieldset class="form-group">
      <legend class="form-group__title">地点与招募时限</legend>
      <el-form-item prop="campus" label="所在校区">
        <div class="campus-presets" role="radiogroup" aria-label="所在校区">
          <button
            v-for="preset in campusOptions"
            :key="preset"
            type="button"
            role="radio"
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
          <el-input v-model="form.deliveryLocation" maxlength="120" placeholder="跑腿任务建议填写具体楼栋" />
        </el-form-item>
      </div>

      <el-form-item prop="deadline" label="招募截止时间（北京时间）">
        <div class="deadline-field">
          <el-date-picker
            v-model="form.deadline"
            type="datetime"
            format="YYYY-MM-DD HH:mm"
            value-format="YYYY-MM-DDTHH:mm:ss"
            placeholder="请选择招募截止时间"
          />
          <div class="deadline-presets">
            <button type="button" class="filter-chip" @click="setDeadlineHours(3)">3 小时后</button>
            <button type="button" class="filter-chip" @click="setDeadlineHours(12)">12 小时后</button>
            <button type="button" class="filter-chip" @click="setDeadlineHours(24)">明天此时</button>
            <button type="button" class="filter-chip" @click="setDeadlineHours(72)">3 天后</button>
          </div>
        </div>
      </el-form-item>

      <el-form-item prop="routeHint" label="路线与交付提示（私密，选填）">
        <el-input
          v-model="form.routeHint"
          type="textarea"
          :rows="2"
          maxlength="300"
          show-word-limit
          placeholder="取件码、门牌等；接单后向对方显示"
        />
      </el-form-item>
    </fieldset>

    <fieldset class="form-group">
      <legend class="form-group__title">报酬与验收标准</legend>
      <el-form-item prop="rewardType" label="报酬方式">
        <el-radio-group v-model="form.rewardType">
          <el-radio-button v-for="(label, value) in rewardTypes" :key="value" :value="value">{{ label }}</el-radio-button>
        </el-radio-group>
      </el-form-item>

      <div v-if="form.rewardType === 'ONLINE'" class="points-row">
        <el-form-item prop="rewardAmount" label="线上报酬金额（元）">
          <div>
            <el-input-number v-model="form.rewardAmount" :min="1" :max="2147483647" :precision="0" controls-position="right" />

          </div>
        </el-form-item>
        <div class="payment-channel">
          <span>支付方式</span><strong>站内积分</strong>
          <span class="tabular">需 {{ form.rewardAmount ?? '—' }} 积分 · 可用 {{ availablePoints ?? '—' }}</span>
          <span class="muted">1 积分 = ¥1，发布时托管，验收后结算。</span>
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
        <el-input
          v-model="form.rewardDescription"
          maxlength="200"
          show-word-limit
          :placeholder="form.rewardType === 'OFFLINE' ? '例如：请喝一杯奶茶 / 现场面议' : '可选填额外致谢或说明'"
        />
      </el-form-item>

      <el-form-item prop="completionStandard" label="交付验收标准">
        <el-input
          v-model="form.completionStandard"
          type="textarea"
          :rows="3"
          maxlength="500"
          show-word-limit
          placeholder="明确怎样算完成任务，减少双方沟通误差"
        />
      </el-form-item>

      <el-form-item prop="requiresProof">
        <el-checkbox v-model="form.requiresProof">交付时建议接单者附带完成图片凭证</el-checkbox>
      </el-form-item>
    </fieldset>

    <div class="editor-footer">
      <span class="publish-consequence">发布后不能修改内容</span>
      <el-button :disabled="busy" @click="emit('save', toDraftRequest(form))">保存到草稿箱</el-button>
      <el-button type="primary" native-type="submit" :loading="busy" :disabled="insufficientPoints">确认发布任务</el-button>
    </div>
  </el-form>
</template>

<style scoped>
.payment-channel { display: flex; flex-wrap: wrap; gap: 8px 16px; align-items: center; padding: 14px 16px; background: var(--color-surface-subtle); border-radius: var(--radius-control); margin-bottom: 12px; }
.publish-consequence { margin-right: auto; align-self: center; color: var(--color-text-secondary); }

.reward-hint { margin: 6px 0 0; color: var(--color-text-secondary); line-height: 1.55; }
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

.form-group + .form-group {
  padding-top: 20px;

}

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

.campus-field,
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

@media (max-width: 640px) {
  .form-row-2 {
    grid-template-columns: 1fr;
  }
}
</style>
