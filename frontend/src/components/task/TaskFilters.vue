<script setup lang="ts">
import { reactive } from 'vue'
import type { Query } from '@/api/types'
import { rewardTypes, taskCategories, taskSorts, taskStatuses } from '@/constants/task'

type Filters = Omit<Query<'listMyTasks'>, 'page' | 'size'>
defineProps<{ mine?: boolean }>()
const emit = defineEmits<{ search: [criteria: Filters] }>()

function defaults(): Filters {
  return { keyword: '', campus: '', sortBy: 'CREATED_AT_DESC' }
}

const form = reactive(defaults())

function search() {
  emit('search', { ...form, keyword: form.keyword?.trim() || undefined, campus: form.campus?.trim() || undefined })
}

function reset() {
  Object.assign(form, { category: undefined, rewardType: undefined, status: undefined, requiresProof: undefined }, defaults())
  search()
}
</script>

<template>
  <el-form :model="form" inline label-position="top" @submit.prevent="search">
    <el-form-item label="关键词">
      <el-input v-model="form.keyword" clearable placeholder="搜索任务" />
    </el-form-item>
    <el-form-item label="品类">
      <el-select v-model="form.category" style="width: 130px" clearable>
        <el-option v-for="(label, value) in taskCategories" :key="value" :label="label" :value="value" />
      </el-select>
    </el-form-item>
    <el-form-item label="校区">
      <el-input v-model="form.campus" clearable placeholder="校区名称" />
    </el-form-item>
    <el-form-item label="报酬">
      <el-select v-model="form.rewardType" style="width: 130px" clearable>
        <el-option v-for="(label, value) in rewardTypes" :key="value" :label="label" :value="value" />
      </el-select>
    </el-form-item>
    <el-form-item label="图片凭证">
      <el-select v-model="form.requiresProof" style="width: 130px" clearable>
        <el-option label="建议附图" :value="true" />
        <el-option label="无附图建议" :value="false" />
      </el-select>
    </el-form-item>
    <el-form-item v-if="mine" label="状态">
      <el-select v-model="form.status" style="width: 130px" clearable>
        <el-option v-for="(label, value) in taskStatuses" :key="value" :label="label" :value="value" />
      </el-select>
    </el-form-item>
    <el-form-item label="排序">
      <el-select v-model="form.sortBy" style="width: 155px">
        <el-option v-for="(label, value) in taskSorts" :key="value" :label="label" :value="value" />
      </el-select>
    </el-form-item>
    <div class="actions">
      <el-button type="primary" native-type="submit">查询</el-button>
      <el-button @click="reset">重置</el-button>
    </div>
  </el-form>
</template>
