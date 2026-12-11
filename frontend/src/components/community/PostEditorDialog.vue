<script setup lang="ts">
import { computed, reactive, ref, watch } from 'vue'
import type { FormInstance, FormRules } from 'element-plus'
import { X } from '@lucide/vue'
import { createPost, updatePost } from '@/api/community'
import type { Schema } from '@/api/types'
import { useUnsavedChanges } from '@/composables/useUnsavedChanges'
import { useAction } from '@/composables/useRequest'
import { usePostTopics } from '@/composables/postTopics'
import BusinessImage from '@/components/shared/BusinessImage.vue'
import PostTagInput from './PostTagInput.vue'
import ImagePicker from '@/components/shared/ImagePicker.vue'

const props = defineProps<{
  post?: Schema<'PostView'>
  existingImages?: Schema<'FileView'>[]
  suggestions?: string[]
}>()
const emit = defineEmits<{ saved: [post: Schema<'PostView'>] }>()
const open = defineModel<boolean>({ required: true })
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
const snapshot = () => JSON.stringify(data)
const { confirmDiscard } = useUnsavedChanges(() => open.value && (snapshot() !== initial.value || imagesChanged.value), () => open.value && busy.value)
async function close(done?: () => void) {
  if (await confirmDiscard()) { open.value = false; done?.() }
}

watch(open, visible => {
  if (!visible) return
  if (!props.suggestions) void loadTopics()
  Object.assign(data, { title: props.post?.title ?? '', content: props.post?.content ?? '', tags: [...(props.post?.tags ?? [])] })
  initial.value = snapshot()
  keptImages.value = [...(props.existingImages ?? [])]
  files.value = []
  picker.value?.clear()
  form.value?.clearValidate()
}, { immediate: true })

function removeExisting(id?: number) {
  if (!id) return
  keptImages.value = keptImages.value.filter(img => img.id !== id)
}

async function save() {
  if (tagInput.value && !tagInput.value.commit()) return
  if (!await form.value?.validate().catch(() => false)) return
  const baseBody = { title: data.title.trim(), content: data.content.trim(), tags: data.tags }
  await run(async () => {
    let post: Schema<'PostView'>
    if (props.post?.id) {
      const updateBody: Schema<'UpdatePostRequest'> = imagesChanged.value
        ? { ...baseBody, keepFileIds: keptImages.value.map(img => img.id).filter((id): id is number => Boolean(id)) }
        : baseBody
      post = await updatePost(props.post.id, updateBody, files.value)
    } else {
      post = await createPost(baseBody, files.value)
    }
    open.value = false
    emit('saved', post)
  }, props.post?.id ? '帖子已更新' : '帖子已发布')
}
</script>

<template>
  <el-dialog v-model="open" append-to-body :title="post ? '编辑帖子' : '发布帖子'" width="min(94vw, 660px)" :close-on-click-modal="false" :close-on-press-escape="!busy" :show-close="!busy" :before-close="close">
    <el-form ref="form" :model="data" :rules="rules" :disabled="busy" label-position="top" @submit.prevent="save">
      <el-form-item label="标题" prop="title"><el-input v-model="data.title" maxlength="100" show-word-limit /></el-form-item>
      <el-form-item label="正文" prop="content"><el-input v-model="data.content" type="textarea" :autosize="{ minRows: 8, maxRows: 16 }" maxlength="5000" show-word-limit /></el-form-item>
      <el-form-item label="话题标签（选填）">
        <PostTagInput v-if="open" ref="tagInput" v-model="data.tags" :suggestions="suggestions ?? topics" />
      </el-form-item>

      <el-form-item v-if="post && keptImages.length" label="已有图片（点击右上角可移除）">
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

      <div class="actions">
        <el-button type="primary" native-type="submit" :loading="busy">{{ post ? '保存修改' : '发布' }}</el-button>
        <el-button :disabled="busy" @click="close()">取消</el-button>
      </div>
    </el-form>
  </el-dialog>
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
