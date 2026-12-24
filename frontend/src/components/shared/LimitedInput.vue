<script setup lang="ts">
import { computed, ref } from 'vue'

const props = defineProps<{ maxlength: string | number, countGraphemes?: (value: string) => number }>()
const value = defineModel<string | null>()
const focused = ref(false)
const length = computed(() => props.countGraphemes?.(value.value ?? '') ?? value.value?.length ?? 0)
</script>

<template>
  <el-input
    v-model="value"
    :maxlength="maxlength"
    :count-graphemes="countGraphemes"
    :show-word-limit="focused || length >= Number(maxlength) * 0.9"
    @focus="focused = true"
    @blur="focused = false"
  />
</template>
