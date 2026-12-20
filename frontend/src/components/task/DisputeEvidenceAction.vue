<script setup lang="ts">
import { ref } from 'vue'
import { addEvidence, addEvidenceImages } from '@/api/task'
import { useAction } from '@/composables/useRequest'
import TextAndImagesDialog from './TextAndImagesDialog.vue'

const props = defineProps<{ disputeId: number }>()
const emit = defineEmits<{ updated: [] }>()
const { busy, run } = useAction()
const dialog = ref(false)

async function submit(note: string, files: File[]) {
  const id = props.disputeId
  const request = () => files.length ? addEvidenceImages(id, files, note || undefined) : addEvidence(id, { note })
  if (await run(request, '举证已提交')) {
    dialog.value = false
    emit('updated')
  }
}
</script>

<template>
  <el-button type="primary" :disabled="busy" @click="dialog = true">补充材料</el-button>
  <TextAndImagesDialog v-model="dialog" title="补充争议证据" submit-label="提交证据" label="举证说明" :limit="300"
    optional-text-with-images :busy="busy" @submit="submit" />
</template>
