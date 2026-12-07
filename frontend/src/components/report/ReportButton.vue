<script setup lang="ts">
import { ref, reactive } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import type { FormInstance, FormRules } from 'element-plus'
import { submitReport } from '@/api/report'
import type { Schema } from '@/api/types'
import { useAction } from '@/composables/useRequest'
import { useSessionStore } from '@/stores/session'

const props = defineProps<{ targetType: Schema<'CreateReport'>['targetType']; targetId?: number }>()
const session = useSessionStore()
const route = useRoute()
const router = useRouter()
const form = ref<FormInstance>()
const visible = ref(false)
const data = reactive({ reason: '', description: '' })
const rules: FormRules<typeof data> = {
  reason: [{ required: true, whitespace: true, max: 100, message: '请填写举报原因，最多 100 字' }],
  description: [{ required: true, whitespace: true, max: 1000, message: '请填写情况说明，最多 1000 字' }]
}
const { busy, run } = useAction()

function open() {
  if (!session.identity) {
    if (router.hasRoute('login')) void router.push({ name: 'login', query: { redirect: route.fullPath } })
    return
  }
  visible.value = true
}

async function submit() {
  if (!props.targetId || !await form.value?.validate().catch(() => false)) return
  await run(async () => {
    await submitReport({
      targetType: props.targetType,
      targetId: props.targetId,
      reason: data.reason.trim(),
      description: data.description.trim()
    })
    visible.value = false
    form.value?.resetFields()
  }, '举报已提交')
}
</script>

<template>
  <el-button v-if="targetId" link @click="open">举报</el-button>
  <el-dialog v-model="visible" append-to-body title="提交举报" width="min(92vw, 540px)" :close-on-click-modal="!busy">
    <el-form ref="form" :model="data" :rules="rules" label-position="top" @submit.prevent="submit">
      <el-form-item prop="reason" label="举报原因">
        <el-input v-model="data.reason" maxlength="100" show-word-limit />
      </el-form-item>
      <el-form-item prop="description" label="情况说明">
        <el-input v-model="data.description" maxlength="1000" type="textarea" :rows="4" show-word-limit />
      </el-form-item>
      <div class="actions">
        <el-button type="primary" native-type="submit" :loading="busy">提交</el-button>
        <el-button :disabled="busy" @click="visible = false">取消</el-button>
      </div>
    </el-form>
  </el-dialog>
</template>
