<script setup lang="ts">
import { reactive, ref, watch } from 'vue'
import type { FormInstance } from 'element-plus'
import { getMyProfile, updateMyProfile, uploadAvatar } from '@/api/account'
import type { Schema } from '@/api/types'
import { useInboxStore } from '@/stores/inbox'
import UserAvatar from '@/components/shared/UserAvatar.vue'
import ImagePicker from '@/components/shared/ImagePicker.vue'
import LoadState from '@/components/shared/LoadState.vue'
import { useAction, useRequest } from '@/composables/useRequest'
import { nicknameRules } from '@/constants/validation'

const inbox = useInboxStore()
const form = ref<FormInstance>()
const files = ref<File[]>([])
const picker = ref<InstanceType<typeof ImagePicker>>()
const campusPresets = ['仙林', '鼓楼', '浦口', '苏州']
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
  await run(async () => {
    profile.value = await updateMyProfile(values)
    void inbox.refreshProfile()
  }, '个人资料已保存')
}

async function saveAvatar() {
  const file = files.value[0]
  if (!file) return
  if (await run(async () => {
    await uploadAvatar(file)
    await reload()
    void inbox.refreshProfile()
  }, '头像已更新')) picker.value?.clear()
}
</script>

<template>
  <LoadState :loading="loading" :error="error" @retry="reload">
    <div class="stack form-panel">
      <div class="avatar-row">
        <UserAvatar :src="profile?.avatarUrl" :name="values.nickname || profile?.nickname" size="lg" preview />
        <div class="avatar-row__controls">
          <strong>个人头像</strong>
          <span class="muted">支持 PNG、JPEG、WebP 格式，单张不超过 5 MB</span>
          <div class="actions">
            <ImagePicker ref="picker" v-model="files" />
            <el-button v-if="files.length" type="primary" size="small" :loading="busy" @click="saveAvatar">确认上传头像</el-button>
          </div>
        </div>
      </div>

      <el-form ref="form" :model="values" label-position="top" @submit.prevent="saveProfile">
        <el-form-item label="昵称" prop="nickname" :rules="[{ required: true, message: '请输入昵称' }, ...nicknameRules]">
          <el-input v-model.trim="values.nickname" maxlength="20" show-word-limit />
        </el-form-item>
        <el-form-item label="个人简介" prop="bio">
          <el-input v-model="values.bio" type="textarea" :rows="3" maxlength="500" show-word-limit placeholder="简单介绍一下自己（请勿留下联系方式）" />
        </el-form-item>
        <div class="profile-grid">
          <el-form-item label="常驻校区" prop="campus">
            <div class="stack stack--sm" style="width: 100%">
              <div class="actions">
                <button
                  v-for="preset in campusPresets"
                  :key="preset"
                  type="button"
                  class="filter-chip"
                  :class="{ 'is-active': values.campus === preset }"
                  @click="values.campus = preset"
                >
                  {{ preset }}
                </button>
              </div>
              <el-input v-model.trim="values.campus" maxlength="100" placeholder="选择或填写校区" />
            </div>
          </el-form-item>
          <el-form-item label="所属院系" prop="college">
            <el-input v-model.trim="values.college" maxlength="100" placeholder="例如：计算机学院 / 文学院" />
          </el-form-item>
        </div>
        <el-form-item label="兴趣标签" prop="interestTags" :rules="[{ type: 'array', defaultField: { type: 'string', max: 30 }, message: '每个标签最多 30 字' }]">
          <el-select v-model="values.interestTags" multiple filterable allow-create default-first-option :multiple-limit="20" placeholder="输入标签后按回车添加" style="width: 100%" />
        </el-form-item>
        <el-form-item label="技能标签" prop="skillTags" :rules="[{ type: 'array', defaultField: { type: 'string', max: 30 }, message: '每个标签最多 30 字' }]">
          <el-select v-model="values.skillTags" multiple filterable allow-create default-first-option :multiple-limit="20" placeholder="输入标签后按回车添加" style="width: 100%" />
        </el-form-item>
        <el-button type="primary" native-type="submit" :loading="busy">保存个人资料</el-button>
      </el-form>
    </div>
  </LoadState>
</template>

<style scoped>
.avatar-row {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 16px;
  padding: 16px;
  background: var(--color-surface-subtle);
  border: 1px solid var(--color-border-soft);
  border-radius: var(--radius-control);
}

.avatar-row__controls {
  display: grid;
  gap: 6px;
}

.profile-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 0 16px;
}

@media (max-width: 640px) {
  .profile-grid {
    grid-template-columns: 1fr;
  }
}
</style>
