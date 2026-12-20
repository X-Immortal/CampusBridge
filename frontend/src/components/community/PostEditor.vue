<script setup lang="ts">
import LimitedInput from '@/components/shared/LimitedInput.vue'
import { computed, reactive, ref, watch } from 'vue'
import type { FormInstance, FormRules } from 'element-plus'
import { X } from '@lucide/vue'
import { createPost, updatePost } from '@/api/community'
import type { Schema } from '@/api/types'
import { useAction } from '@/composables/useRequest'
import { usePostTopics } from '@/composables/postTopics'
import BusinessImage from '@/components/shared/BusinessImage.vue'
import PostTagInput from './PostTagInput.vue'
import ImagePicker from '@/components/shared/ImagePicker.vue'

/** 帖子表单：标题、正文、话题与配图。发布页与编辑页共用同一份字段、校验与提交。 */
const props = defineProps<{
  post?: Schema<'PostView'>
  existingImages?: Schema<'FileView'>[]
  suggestions?: string[]
}>()
const emit = defineEmits<{ saved: [post: Schema<'PostView'>] }>()

const form = ref<FormInstance>()
const picker = ref<InstanceType<typeof ImagePicker>>()
const files = ref<File[]>([])
const keptImages = ref<Schema<'FileView'>[]>([])
const tagInput = ref<InstanceType<typeof PostTagInput>>()
const { topics, loadTopics } = usePostTopics()
const data = reactive<Schema<'UpdatePostRequest'>>({ title: '', content: '', tags: [] })
const rules: FormRules<typeof data> = {
  title: [{ required: true, whitespace: true, max: 100, message: '请填写标题，最多 100 字' }],
  content: [{ required: true, whitespace: true, max: 5000, message: '请填写正文，最多 5000 字' }]
}
const { busy, run } = useAction()

const remainingSlots = computed(() => Math.max(0, 9 - keptImages.value.length))
const imagesChanged = computed(() => {
  const initialIds = (props.existingImages ?? []).map(img => img.id).filter((id): id is number => Boolean(id))
  const currentIds = keptImages.value.map(img => img.id).filter((id): id is number => Boolean(id))
  return files.value.length > 0
    || initialIds.length !== currentIds.length
    || initialIds.some((id, idx) => id !== currentIds[idx])
})

const initial = ref('')
const snapshot = () => JSON.stringify({ data, kept: keptImages.value.map(img => img.id) })
const isDirty = () => snapshot() !== initial.value || files.value.length > 0

function fill() {
  Object.assign(data, {
    title: props.post?.title ?? '',
    content: props.post?.content ?? '',
    tags: [...(props.post?.tags ?? [])]
  })
  keptImages.value = [...(props.existingImages ?? [])]
  files.value = []
  picker.value?.clear()
  form.value?.clearValidate()
  initial.value = snapshot()
}

watch(() => [props.post?.id, props.post?.title, props.existingImages?.length], fill, { immediate: true })

function removeExisting(id?: number) {
  if (!id) return
  keptImages.value = keptImages.value.filter(img => img.id !== id)
}

async function save(): Promise<Schema<'PostView'> | undefined> {
  if (tagInput.value && !tagInput.value.commit()) return undefined
  if (!await form.value?.validate().catch(() => false)) return undefined
  const baseBody = { title: data.title.trim(), content: data.content.trim(), tags: data.tags }
  let saved: Schema<'PostView'> | undefined
  await run(async () => {
    if (props.post?.id) {
      const updateBody: Schema<'UpdatePostRequest'> = imagesChanged.value
        ? { ...baseBody, keepFileIds: keptImages.value.map(img => img.id).filter((id): id is number => Boolean(id)) }
        : baseBody
      saved = await updatePost(props.post.id, updateBody, files.value)
    } else {
      saved = await createPost(baseBody, files.value)
    }
    if (saved) {
      files.value = []
      picker.value?.clear()
      initial.value = snapshot()
    }
  })
  if (saved) emit('saved', saved)
  return saved
}

if (!props.suggestions) void loadTopics()

defineExpose({ save, busy, isDirty, snapshot })
</script>

<template>
  <el-form ref="form" :model="data" :rules="rules" :disabled="busy" label-position="top" @submit.prevent="save">
    <p class="muted">请勿留联系方式，可通过私信沟通。</p>
    <el-form-item label="标题" prop="title"><LimitedInput v-model="data.title" maxlength="100" /></el-form-item>
    <el-form-item label="正文" prop="content"><LimitedInput v-model="data.content" type="textarea" :autosize="{ minRows: 10, maxRows: 22 }" maxlength="5000" /></el-form-item>
    <el-form-item label="话题标签（选填）">
      <PostTagInput ref="tagInput" v-model="data.tags" :suggestions="suggestions ?? topics" />
    </el-form-item>

    <el-form-item v-if="post && keptImages.length" label="已有图片">
      <div class="existing-grid">
        <div v-for="img in keptImages" :key="img.id" class="existing-item">
          <BusinessImage :src="img.fileUrl" :alt="img.fileName || '已有图片'" :preview="false" class="existing-item__img" />
          <button
            type="button"
            class="existing-item__remove"
            aria-label="移除该图片"
            @click="removeExisting(img.id)"
          >
            <X :size="12" aria-hidden="true" />
          </button>
        </div>
      </div>
    </el-form-item>

    <el-form-item v-if="!post || remainingSlots > 0" :label="post ? `追加图片（还可上传 ${remainingSlots} 张）` : '图片（最多 9 张）'">
      <ImagePicker ref="picker" v-model="files" :limit="post ? remainingSlots : 9" />
    </el-form-item>

    <slot :busy="busy" />
  </el-form>
</template>

<style scoped>
.existing-grid {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
}

.existing-item {
  position: relative;
  width: 84px;
  height: 84px;
}

.existing-item__img {
  width: 100%;
  height: 100%;
  border-radius: var(--radius-control);
  border: 1px solid var(--color-border-soft);
}

.existing-item__remove {
  position: absolute;
  top: -6px;
  right: -6px;
  width: 20px;
  height: 20px;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  border-radius: 50%;
  border: 1px solid var(--color-border);
  background: var(--color-surface);
  color: var(--color-text-secondary);
  box-shadow: var(--shadow-xs);
}

.existing-item__remove:hover {
  background: var(--color-danger);
  border-color: var(--color-danger);
  color: var(--color-text-on-primary);
}
</style>
