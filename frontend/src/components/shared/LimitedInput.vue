<script setup lang="ts">
import { ref } from 'vue'

defineProps<{ maxlength: string | number }>()
const value = defineModel<string | null>()
const focused = ref(false)
</script>

<template>
  <el-input
    v-model="value"
    :maxlength="maxlength"
    :show-word-limit="focused || (value?.length ?? 0) >= Number(maxlength) * 0.9"
    @focus="focused = true"
    @blur="focused = false"
  />
</template>
