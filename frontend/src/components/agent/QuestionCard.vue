<script setup lang="ts">
import { computed, reactive } from 'vue'
import type { AgentSchema } from '@/api/agent'

const props = defineProps<{ card: AgentSchema<'QuestionCard'>; status: AgentSchema<'QuestionStatus'>; disabled: boolean }>()
defineEmits<{ answer: [value: AgentSchema<'Answer'>] }>()
const fields = reactive(props.card.questions.map(() => ({ selected: [] as string[], text: '', single: '' })))
const answer = computed(() => {
  const entries = props.card.questions.map((question, index) => {
    const { selected, text, single } = fields[index]
    const value = question.multiple ? [...new Set([...selected, text.trim()].filter(Boolean))] : text.trim() || single
    return [question.id, value] as const
  })
  return Object.fromEntries(entries.filter(([, value]) => value.length))
})
</script>

<template>
  <section class="question">
    <strong>{{ status === 'answered' ? '已答复' : status === 'cancelled' ? '已取消' : card.mode === 'sync' ? '请先答复' : '可以稍后回答' }}</strong>
    <div v-for="(question, i) in card.questions" :key="question.id">
      <p>{{ question.prompt }}</p>
      <template v-if="status === 'pending'">
        <el-checkbox-group v-if="question.multiple && question.options?.length" v-model="fields[i].selected" :aria-label="question.prompt" :disabled="disabled">
          <el-checkbox v-for="value in question.options" :key="value" :value="value">{{ value }}</el-checkbox>
        </el-checkbox-group>
        <el-radio-group v-else-if="question.options?.length" v-model="fields[i].single" :aria-label="question.prompt" :disabled="disabled" @change="fields[i].text = ''">
          <el-radio v-for="value in question.options" :key="value" :value="value">{{ value }}</el-radio>
        </el-radio-group>
        <el-input v-if="question.allowFreeText !== false" v-model="fields[i].text" :disabled="disabled" :aria-label="question.prompt"
          placeholder="填写答复" maxlength="8000" @input="fields[i].single = ''" />
      </template>
    </div>
    <el-button v-if="status === 'pending'" type="primary" :disabled="disabled || !Object.keys(answer).length" @click="$emit('answer', answer)">提交答复</el-button>
  </section>
</template>

<style scoped>
.question { padding: 16px; border: var(--card-border); border-radius: var(--radius-card); }
strong { color: var(--color-brand); font-size: var(--font-size-sm); }
p { margin: 12px 0 4px; }
.el-button { margin-top: 14px; }
.el-radio, .el-checkbox { height: auto; min-height: 32px; white-space: normal; }
</style>
