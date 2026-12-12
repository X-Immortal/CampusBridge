<script setup lang="ts">
import { useUnsavedChanges } from '@/composables/useUnsavedChanges'
import { computed, reactive, ref, watch } from 'vue'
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
const avatarUrl = ref<string>()
const picker = ref<InstanceType<typeof ImagePicker>>()
const defaultCampuses = ['仙林', '鼓楼', '浦口', '苏州']
const values = reactive<Schema<'UpdateUserProfileRequest'>>({ nickname: '', bio: '', campus: '', college: '', interestTags: [], skillTags: [] })
const { data: profile, loading, error, load } = useRequest<Schema<'UserProfileView'>>()
const { busy, run } = useAction()
const reload = () => load(getMyProfile)
void reload()

const campusOptions = computed(() => {
  const current = values.campus?.trim()
  if (current && !defaultCampuses.includes(current)) return [...defaultCampuses, current]
  return defaultCampuses
})

const clean = ref('')
useUnsavedChanges(() => !!clean.value && (JSON.stringify(values) !== clean.value || files.value.length > 0), () => busy.value)

watch(profile, (current) => {
  if (!current) return
  avatarUrl.value = current.avatarUrl
  Object.assign(values, {
    nickname: current.nickname ?? '',
    bio: current.bio ?? '',
    campus: current.campus ?? '',
    college: current.college ?? '',
    interestTags: current.interestTags ?? [],
    skillTags: current.skillTags ?? []
  })
  clean.value = JSON.stringify(values)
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
    const updated = await getMyProfile()
    avatarUrl.value = updated.avatarUrl
    void inbox.refreshProfile()
  }, '头像已更新')) picker.value?.clear()
}
</script>

<template>
  <LoadState :loading="loading" :error="error" @retry="reload">
    <div class="profile-editor">
      <div class="avatar-row">
        <div class="avatar-row__identity">
          <UserAvatar :src="avatarUrl" :name="values.nickname || profile?.nickname" size="lg" preview />
          <strong>个人头像</strong>
        </div>
        <div class="actions">
          <ImagePicker ref="picker" v-model="files" :disabled="busy" />
          <el-button v-if="files.length" type="primary" size="small" :loading="busy" @click="saveAvatar">确认上传</el-button>
        </div>
      </div>

      <p class="muted">昵称和简介会公开展示，请通过站内私信联系，勿填写联系方式。</p>
      <el-form ref="form" :model="values" :disabled="busy" label-position="top" @submit.prevent="saveProfile">
        <div class="profile-grid">
          <el-form-item label="昵称" prop="nickname" :rules="[{ required: true, message: '请输入昵称' }, ...nicknameRules]">
            <el-input v-model.trim="values.nickname" maxlength="20" show-word-limit />
          </el-form-item>
          <el-form-item label="所属院系" prop="college">
            <el-input v-model.trim="values.college" maxlength="100" placeholder="例如：软件学院" />
          </el-form-item>
        </div>

        <el-form-item label="常驻校区" prop="campus">
          <div class="campus-choices" role="radiogroup" aria-label="常驻校区">
            <button
              v-for="option in campusOptions"
              :key="option"
              type="button"
              role="radio"
              class="campus-choice"
              :class="{ 'is-active': values.campus === option }"
              :aria-checked="values.campus === option"
              @click="values.campus = option"
            >
              {{ option }}
            </button>
          </div>
        </el-form-item>

        <el-form-item label="个人简介" prop="bio">
          <el-input
            v-model="values.bio"
            type="textarea"
            :rows="3"
            maxlength="500"
            show-word-limit
            placeholder="介绍一下自己或常出没的校园地点"
          />
        </el-form-item>

        <div class="profile-grid">
          <el-form-item label="兴趣标签" prop="interestTags" :rules="[{ type: 'array', defaultField: { type: 'string', max: 30 }, message: '每个标签最多 30 字' }]">
            <el-select v-model="values.interestTags" multiple filterable allow-create default-first-option :multiple-limit="20" placeholder="输入后按回车添加" style="width: 100%" />
          </el-form-item>
          <el-form-item label="技能标签" prop="skillTags" :rules="[{ type: 'array', defaultField: { type: 'string', max: 30 }, message: '每个标签最多 30 字' }]">
            <el-select v-model="values.skillTags" multiple filterable allow-create default-first-option :multiple-limit="20" placeholder="输入后按回车添加" style="width: 100%" />
          </el-form-item>
        </div>

        <div class="profile-submit">
          <el-button type="primary" native-type="submit" :loading="busy">保存个人资料</el-button>
        </div>
      </el-form>
    </div>
  </LoadState>
</template>

<style scoped>
.profile-editor {
  display: grid;
  gap: 20px;
}

.avatar-row {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  justify-content: space-between;
  gap: 14px 20px;
  padding: 14px 18px;
  background: var(--color-surface-subtle);
  border: 1px solid var(--color-border-soft);
  border-radius: var(--radius-control);
}

.avatar-row__identity {
  display: flex;
  align-items: center;
  gap: 14px;
}

.avatar-row__identity strong {
  font-size: var(--font-size-base);
  color: var(--color-text);
}

.profile-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 0 18px;
}

.campus-choices {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
}

.campus-choice {
  height: 34px;
  padding: 0 16px;
  border: 1px solid var(--color-border);
  border-radius: var(--radius-control);
  background: var(--color-surface);
  color: var(--color-text-secondary);
  font-size: var(--font-size-sm);
  font-weight: 500;
  transition: background-color var(--transition-fast), color var(--transition-fast), border-color var(--transition-fast);
}

.campus-choice:hover {
  border-color: var(--color-brand-border);
  color: var(--color-brand);
}

.campus-choice.is-active {
  background: var(--color-brand-soft);
  border-color: var(--color-brand-border);
  color: var(--color-brand);
  font-weight: 700;
}

.profile-submit {
  display: flex;
  justify-content: flex-end;
  padding-top: 14px;
  border-top: 1px solid var(--color-border-soft);
}

@media (max-width: 640px) {
  .profile-grid {
    grid-template-columns: 1fr;
  }
}
</style>
