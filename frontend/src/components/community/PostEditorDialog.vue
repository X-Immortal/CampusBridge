<script setup lang="ts">
import { reactive, ref, watch } from 'vue'
import type { FormInstance, FormRules } from 'element-plus'
import { createPost, updatePost } from '@/api/community'
import type { Schema } from '@/api/types'
import { useAction } from '@/composables/useRequest'
import { usePostTopics } from '@/composables/postTopics'
import PostTagInput from './PostTagInput.vue'
import ImagePicker from '@/components/shared/ImagePicker.vue'

const props = defineProps<{ post?: Schema<'PostView'>; suggestions?: string[] }>()
const emit = defineEmits<{ saved: [post: Schema<'PostView'>] }>()
const open = defineModel<boolean>({ required: true })
const form = ref<FormInstance>()
const picker = ref<InstanceType<typeof ImagePicker>>()
const files = ref<File[]>([])
const tagInput = ref<InstanceType<typeof PostTagInput>>()
const { topics, loadTopics } = usePostTopics()
const data = reactive<Schema<'UpdatePostRequest'>>({ title: '', content: '', tags: [] })
const rules: FormRules<typeof data> = {
  title: [{ required: true, whitespace: true, max: 100, message: '请填写标题，最多 100 字' }],
  content: [{ required: true, whitespace: true, max: 5000, message: '请填写正文，最多 5000 字' }]
}
const { busy, run } = useAction()

watch(open, visible => {
  if (!visible) return
  if (!props.suggestions) void loadTopics()
  Object.assign(data, { title: props.post?.title ?? '', content: props.post?.content ?? '', tags: [...(props.post?.tags ?? [])] })
  files.value = []
  picker.value?.clear()
  form.value?.clearValidate()
})

async function save() {
  if (tagInput.value && !tagInput.value.commit()) return
  if (!await form.value?.validate().catch(() => false)) return
  const body = { title: data.title.trim(), content: data.content.trim(), tags: data.tags }
  await run(async () => {
    const post = props.post?.id
      ? await updatePost(props.post.id, body)
      : await createPost(body, files.value)
    open.value = false
    emit('saved', post)
  })
}
</script>

<template>
  <el-dialog v-model="open" append-to-body :title="post ? '编辑帖子' : '发布帖子'" width="min(94vw, 640px)" :close-on-click-modal="!busy">
    <el-form ref="form" :model="data" :rules="rules" label-position="top" @submit.prevent="save">
      <el-form-item label="标题" prop="title"><el-input v-model="data.title" maxlength="100" show-word-limit /></el-form-item>
      <el-form-item label="正文" prop="content"><el-input v-model="data.content" type="textarea" :rows="6" maxlength="5000" show-word-limit /></el-form-item>
      <el-form-item label="话题标签（选填）">
        <PostTagInput v-if="open" ref="tagInput" v-model="data.tags" :suggestions="suggestions ?? topics" />
      </el-form-item>
      <el-form-item v-if="!post" label="图片">
        <ImagePicker ref="picker" v-model="files" :limit="9" />
      </el-form-item>
      <div class="actions">
        <el-button type="primary" native-type="submit" :loading="busy">{{ post ? '保存' : '发布' }}</el-button>
        <el-button :disabled="busy" @click="open = false">取消</el-button>
      </div>
    </el-form>
  </el-dialog>
</template>
