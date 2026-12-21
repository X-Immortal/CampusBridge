<script setup lang="ts">
const duration = defineModel<'temporary' | 'permanent'>({ required: true })
const days = defineModel<number>('days')
</script>

<template>
  <el-form-item label="封禁时长" required>
    <el-radio-group v-model="duration">
      <el-radio-button value="temporary">限时封禁</el-radio-button>
      <el-radio-button value="permanent">永久封禁</el-radio-button>
    </el-radio-group>
  </el-form-item>
  <el-form-item v-if="duration === 'temporary'" label="封禁天数" required>
    <el-input-number v-model="days" :min="1" :max="3650" controls-position="right" style="width: 100%" />
  </el-form-item>
</template>
