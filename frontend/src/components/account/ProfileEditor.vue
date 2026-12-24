<script setup lang="ts">
import { storeToRefs } from 'pinia'
import LimitedInput from '@/components/shared/LimitedInput.vue'
import { campusPresets } from '@/constants/campus'
import { useFilePreviews } from '@/composables/useFilePreviews'
import { useUnsavedChanges } from '@/composables/useUnsavedChanges'
import { computed, reactive, ref, watch } from 'vue'
import { ElMessageBox, type FormInstance } from 'element-plus'
import { mergeProfile, profileFields } from '@/composables/profileForm'
import { notify } from '@/composables/notify'
import { useProfileStore } from '@/stores/profile'
import UserAvatar from '@/components/shared/UserAvatar.vue'
import ImagePicker from '@/components/shared/ImagePicker.vue'
import LoadState from '@/components/shared/LoadState.vue'
import { useAction } from '@/composables/useRequest'
import { countCodePoints, nicknameRules } from '@/constants/validation'

const account = useProfileStore()
const { profile, loading, error } = storeToRefs(account)
const form = ref<FormInstance>()
const files = ref<File[]>([])
const previews = useFilePreviews(files)
const values = reactive(profileFields())
const { busy, run } = useAction()
const base = ref(profileFields())
const edited = computed(() => JSON.stringify(values) !== JSON.stringify(base.value))
useUnsavedChanges(() => edited.value || files.value.length > 0, () => busy.value)

watch(profile, current => {
  if (!current) return
  const merged = mergeProfile(base.value, values, current)
  base.value = merged.base
  Object.assign(values, merged.values)
}, { immediate: true })

async function saveProfile() {
  if (files.value.length || !(await form.value?.validate().catch(() => false))) return
  await run(async () => {
    let result = await account.save(base.value, values)
    while (result?.conflicts.length) {
      const overwrite = await ElMessageBox.confirm(
        `${result.conflicts.join('、')}已在别处修改。要用本页填写的内容覆盖吗？`, '个人资料有更新',
        { confirmButtonText: '使用本页内容', cancelButtonText: '继续编辑', type: 'warning' }
      ).then(() => true, () => false)
      if (!overwrite) return
      result = await account.save(profileFields(result.current), result.values)
    }
    if (!result) return
    base.value = profileFields(result.current)
    Object.assign(values, profileFields(result.current))
    notify('success', '个人资料已保存')
  })
}

async function saveAvatar() {
  const file = files.value[0]
  if (file && await run(() => account.saveAvatar(file), '头像已更新')) files.value = []
}
</script>

<template>
  <LoadState skeleton="form" :loading="loading && !profile" :error="!profile ? error : undefined" @retry="account.reload">
    <div class="profile-editor">
      <div class="avatar-row">
        <UserAvatar :src="previews[0] || profile?.avatarUrl" :name="values.nickname || profile?.nickname" size="lg" preview />
        <ImagePicker v-if="!files.length" v-model="files" :disabled="busy">更换头像</ImagePicker>
        <template v-else>
          <el-button type="primary" :loading="busy" @click="saveAvatar">确认更换头像</el-button>
          <el-button text :disabled="busy" @click="files = []">取消</el-button>
        </template>
      </div>

      <el-form ref="form" :model="values" :disabled="busy" label-position="top" @submit.prevent="saveProfile">
        <div class="profile-grid">
          <el-form-item label="昵称" prop="nickname" :rules="[{ required: true, message: '请输入昵称' }, ...nicknameRules]">
            <LimitedInput v-model.trim="values.nickname" aria-required="true" maxlength="20" :count-graphemes="countCodePoints" />
          </el-form-item>
          <el-form-item label="所属院系" prop="college">
            <el-input v-model.trim="values.college" maxlength="100" />
          </el-form-item>
        </div>

        <el-form-item label="常驻校区" prop="campus">
          <div class="campus-choices" role="radiogroup" aria-label="常驻校区">
            <button
              v-for="option in campusPresets"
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
          <LimitedInput
            v-model="values.bio"
            type="textarea"
            :autosize="{ minRows: 2, maxRows: 6 }"
            maxlength="500"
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
          <el-button type="primary" native-type="submit" :disabled="!!files.length" :loading="busy && !files.length">保存个人资料</el-button>
        </div>
      </el-form>
    </div>
  </LoadState>
</template>

<style scoped>
.profile-editor {
  display: grid;
  gap: 16px;
  min-width: 0;
}

.avatar-row {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 14px;
}

.avatar-row .el-button + .el-button { margin-left: 0; }
.profile-grid :deep(.el-tag) {
  --el-tag-bg-color: var(--color-brand-soft);
  --el-tag-text-color: var(--color-brand);
  --el-tag-border-color: transparent;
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
