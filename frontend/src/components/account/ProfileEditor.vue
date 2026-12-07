<script setup lang="ts">
import { reactive, ref, watch } from 'vue'
import type { FormInstance } from 'element-plus'
import { getMyProfile, updateMyProfile, uploadAvatar } from '@/api/account'
import type { Schema } from '@/api/types'
import BusinessImage from '@/components/shared/BusinessImage.vue'
import ImagePicker from '@/components/shared/ImagePicker.vue'
import LoadState from '@/components/shared/LoadState.vue'
import { useAction, useRequest } from '@/composables/useRequest'
import { nicknameRules } from '@/constants/validation'

const form = ref<FormInstance>()
const files = ref<File[]>([])
const picker = ref<InstanceType<typeof ImagePicker>>()
const values = reactive<Schema<'UpdateUserProfileRequest'>>({ nickname: '', bio: '', campus: '', college: '', interestTags: [], skillTags: [] })
const { data: profile, loading, error, load } = useRequest<Schema<'UserProfileView'>>()
const { busy, run } = useAction()
const reload = () => load(getMyProfile)
void reload()

watch(profile, (current) => {
  if (!current) return
  Object.assign(values, {
    nickname: current.nickname ?? '',
    bio: current.bio ?? '',
    campus: current.campus ?? '',
    college: current.college ?? '',
    interestTags: current.interestTags ?? [],
    skillTags: current.skillTags ?? []
  })
})

async function saveProfile() {
  if (!(await form.value?.validate().catch(() => false))) return
  await run(async () => { profile.value = await updateMyProfile(values) }, '资料已保存')
}

async function saveAvatar() {
  const file = files.value[0]
  if (!file) return
  if (await run(async () => {
    await uploadAvatar(file)
    await reload()
  }, '头像已更新')) picker.value?.clear()
}
</script>

<template>
  <LoadState :loading="loading" :error="error" @retry="reload">
    <div class="stack form-panel">
      <div class="actions">
        <BusinessImage v-if="profile?.avatarUrl" :src="profile.avatarUrl" alt="当前头像" class="business-thumbnail" />
        <ImagePicker ref="picker" v-model="files" />
        <el-button v-if="files.length" type="primary" :loading="busy" @click="saveAvatar">上传头像</el-button>
      </div>
      <el-form ref="form" :model="values" label-position="top" @submit.prevent="saveProfile">
        <el-form-item label="昵称" prop="nickname" :rules="[{ required: true, message: '请输入昵称' }, ...nicknameRules]">
          <el-input v-model.trim="values.nickname" maxlength="20" />
        </el-form-item>
        <el-form-item label="简介" prop="bio">
          <el-input v-model="values.bio" type="textarea" maxlength="500" show-word-limit />
        </el-form-item>
        <el-form-item label="校区" prop="campus"><el-input v-model.trim="values.campus" maxlength="100" /></el-form-item>
        <el-form-item label="院系" prop="college"><el-input v-model.trim="values.college" maxlength="100" /></el-form-item>
        <el-form-item label="兴趣标签" prop="interestTags" :rules="[{ type: 'array', defaultField: { type: 'string', max: 30 }, message: '每个标签最多 30 字' }]">
          <el-select v-model="values.interestTags" multiple filterable allow-create default-first-option :multiple-limit="20" placeholder="输入标签后按回车" />
        </el-form-item>
        <el-form-item label="技能标签" prop="skillTags" :rules="[{ type: 'array', defaultField: { type: 'string', max: 30 }, message: '每个标签最多 30 字' }]">
          <el-select v-model="values.skillTags" multiple filterable allow-create default-first-option :multiple-limit="20" placeholder="输入标签后按回车" />
        </el-form-item>
        <el-button type="primary" native-type="submit" :loading="busy">保存资料</el-button>
      </el-form>
    </div>
  </LoadState>
</template>
