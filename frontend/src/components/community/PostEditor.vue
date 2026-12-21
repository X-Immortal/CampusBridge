<script setup lang="ts">
import { announceChange } from '@/composables/tabChanges'
import EditorText from '@/components/shared/EditorText.vue'
import { computed, reactive, ref, watch } from 'vue'
import type { FormInstance, FormRules } from 'element-plus'
import { Hash, Image } from '@lucide/vue'
import { createPost, updatePost } from '@/api/community'
import type { Schema } from '@/api/types'
import { useAction } from '@/composables/useRequest'
import { usePostTopics } from '@/composables/postTopics'
import { maxPostImages, maxPostTags } from '@/constants/community'
import PostTagInput from './PostTagInput.vue'
import PostImages from './PostImages.vue'

/** 帖子表单：标题、正文、话题与配图。发布页与编辑页共用同一份字段、校验与提交。 */
const props = defineProps<{
  post?: Schema<'PostView'>
  existingImages?: Schema<'FileView'>[]
  suggestions?: string[]
}>()
const emit = defineEmits<{ saved: [post: Schema<'PostView'>] }>()

const form = ref<FormInstance>()
const picker = ref<InstanceType<typeof PostImages>>()
const showTopics = ref(false)
const topicButton = ref<HTMLButtonElement>()
watch(showTopics, open => {
  if (!open) topicButton.value?.focus({ preventScroll: true })
}, { flush: 'post' })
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

const imageCount = computed(() => keptImages.value.length + files.value.length)
const imagesChanged = computed(() => {
  const initialIds = (props.existingImages ?? []).map(img => img.id).filter((id): id is number => Boolean(id))
  const currentIds = keptImages.value.map(img => img.id).filter((id): id is number => Boolean(id))
  return files.value.length > 0
    || initialIds.length !== currentIds.length
    || initialIds.some((id, idx) => id !== currentIds[idx])
})

const initial = ref('')
const snapshot = () => JSON.stringify({ data, kept: keptImages.value.map(img => img.id) })
const isDirty = () => Boolean(tagInput.value?.pending) || snapshot() !== initial.value || files.value.length > 0

function fill() {
  Object.assign(data, {
    title: props.post?.title ?? '',
    content: props.post?.content ?? '',
    tags: [...(props.post?.tags ?? [])]
  })
  keptImages.value = [...(props.existingImages ?? [])]
  files.value = []
  form.value?.clearValidate()
  initial.value = snapshot()
}

watch(() => [props.post?.id, props.post?.title, props.existingImages?.length], fill, { immediate: true })

async function save(): Promise<Schema<'PostView'> | undefined> {
  if (tagInput.value && !tagInput.value.commit()) {
    showTopics.value = true
    return undefined
  }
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
      if (saved.id) announceChange({ kind: 'post', postId: saved.id, action: props.post?.id ? 'edited' : 'created' })
      files.value = []
      initial.value = snapshot()
    }
  })
  if (saved) emit('saved', saved)
  return saved
}

if (!props.suggestions) void loadTopics()

defineExpose({ busy, isDirty })
</script>

<template>
  <el-form ref="form" :model="data" :rules="rules" :disabled="busy" scroll-to-error @submit.prevent="save">
    <div class="post-writing">
      <EditorText
        v-model:title="data.title" v-model:body="data.content" title-label="帖子标题" body-label="正文"
        body-field="content" placeholder="帖子正文" :min-rows="7" :maxlength="5000"
      />
      <PostImages ref="picker" v-model:files="files" v-model:kept="keptImages" :disabled="busy" />
    </div>
    <footer class="editor-footer">
      <div class="editor-footer__tools">
        <button type="button" :disabled="busy || imageCount >= maxPostImages" @click="picker?.choose()">
          <Image :size="17" />图片<span v-if="imageCount">{{ imageCount }}/{{ maxPostImages }}</span>
        </button>
        <button ref="topicButton" type="button" :disabled="busy" :aria-expanded="showTopics" @click="showTopics = !showTopics">
          <Hash :size="17" />话题<span v-if="data.tags.length">{{ data.tags.length }}/{{ maxPostTags }}</span>
        </button>
      </div>
      <el-button type="primary" native-type="submit" :loading="busy">{{ post ? '保存修改' : '发布' }}</el-button>
    </footer>
    <PostTagInput
      ref="tagInput" :key="post?.id" v-model="data.tags" v-model:open="showTopics"
      :suggestions="suggestions ?? topics" :disabled="busy"
    />
  </el-form>
</template>

<style scoped>
.post-writing { --editor-title-size: clamp(21px, 3vw, 25px); padding: 26px var(--editor-pad) 22px; }
.editor-footer__tools span { color: var(--color-text-muted); font-size: var(--font-size-sm); }
.editor-footer__tools button[aria-expanded="true"] { color: var(--color-brand); }
.editor-footer__tools button:disabled { color: var(--color-text-muted); }
@media (max-width: 380px) {
  .editor-footer__tools { gap: 10px; }
  .editor-footer__tools button { gap: 3px; }
}
</style>
