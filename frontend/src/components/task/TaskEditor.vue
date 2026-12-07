<script setup lang="ts">
import { computed, ref } from 'vue'
import type { FormInstance, FormRules } from 'element-plus'
import type { Schema } from '@/api/types'
import { matchingModes, rewardTypes, taskCategories } from '@/constants/task'
import { deadlineInFuture } from '@/composables/task/taskState'
import { defaultMatchingMode, toCreateTaskRequest, toDraftRequest } from '@/composables/task/taskForm'

type Draft = Schema<'SaveTaskDraftRequest'>

const form = defineModel<Draft>({ required: true })
defineProps<{ busy?: boolean }>()
const emit = defineEmits<{
  save: [body: Draft]
  publish: [body: Schema<'CreateTaskRequest'>]
}>()
const formRef = ref<FormInstance>()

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
  rewardAmount: form.value.rewardType === 'POINTS'
    ? [{ required: true, type: 'integer', min: 1, max: 2_147_483_647, message: '请输入正整数积分' }]
    : [],
  rewardDescription: form.value.rewardType === 'OFFLINE' ? [requiredText('请填写线下报酬说明')] : []
}))

function selectCategory(category: Draft['category']) {
  form.value.matchingMode = defaultMatchingMode(category)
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
    @submit.prevent="publish"
  >
    <el-form-item prop="category" label="任务品类">
      <el-select v-model="form.category" clearable @change="selectCategory">
        <el-option v-for="(label, value) in taskCategories" :key="value" :label="label" :value="value" />
      </el-select>
    </el-form-item>
    <el-form-item prop="matchingMode" label="接单模式">
      <el-select v-model="form.matchingMode" clearable placeholder="沿用品类默认模式">
        <el-option v-for="(label, value) in matchingModes" :key="value" :label="label" :value="value" />
      </el-select>
    </el-form-item>
    <el-form-item prop="title" label="任务标题">
      <el-input v-model="form.title" maxlength="100" show-word-limit />
    </el-form-item>
    <el-form-item prop="description" label="任务说明">
      <el-input v-model="form.description" type="textarea" :rows="4" maxlength="2000" show-word-limit />
    </el-form-item>
    <el-form-item prop="campus" label="校区">
      <el-input v-model="form.campus" maxlength="50" />
    </el-form-item>
    <el-form-item prop="location" :label="form.category === 'ERRAND' ? '取件地点' : '任务地点'">
      <el-input v-model="form.location" maxlength="120" />
    </el-form-item>
    <el-form-item prop="deliveryLocation" label="送达地点">
      <el-input v-model="form.deliveryLocation" maxlength="120" />
    </el-form-item>
    <el-form-item prop="routeHint" label="路线与交付提示">
      <el-input
        v-model="form.routeHint"
        type="textarea"
        maxlength="300"
        show-word-limit
        placeholder="仅有权查看的任务参与者或经办人员可见"
      />
    </el-form-item>
    <el-form-item prop="deadline" label="招募截止时间（北京时间）">
      <el-date-picker
        v-model="form.deadline"
        type="datetime"
        format="YYYY-MM-DD HH:mm"
        value-format="YYYY-MM-DDTHH:mm:ss"
        placeholder="请选择招募截止时间"
      />
    </el-form-item>
    <el-form-item prop="rewardType" label="报酬方式">
      <el-radio-group v-model="form.rewardType">
        <el-radio v-for="(label, value) in rewardTypes" :key="value" :value="value">{{ label }}</el-radio>
      </el-radio-group>
    </el-form-item>
    <el-form-item v-if="form.rewardType === 'POINTS'" prop="rewardAmount" label="托管积分">
      <el-input-number v-model="form.rewardAmount" :min="1" :max="2147483647" :precision="0" controls-position="right" />
    </el-form-item>
    <el-form-item prop="rewardDescription" label="报酬说明">
      <el-input v-model="form.rewardDescription" maxlength="200" show-word-limit />
    </el-form-item>
    <el-form-item prop="completionStandard" label="交付标准">
      <el-input v-model="form.completionStandard" type="textarea" maxlength="500" show-word-limit />
    </el-form-item>
    <el-form-item prop="requiresProof" label="图片凭证">
      <el-checkbox v-model="form.requiresProof">交付时建议附带图片</el-checkbox>
    </el-form-item>
    <div class="actions">
      <el-button type="primary" native-type="submit" :loading="busy">发布任务</el-button>
      <el-button :disabled="busy" @click="emit('save', toDraftRequest(form))">保存草稿</el-button>
    </div>
  </el-form>
</template>
