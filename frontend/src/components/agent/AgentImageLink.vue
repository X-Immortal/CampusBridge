<script setup lang="ts">
import { ref } from 'vue'
import BusinessImage from '@/components/shared/BusinessImage.vue'

defineProps<{ src: string; label: string }>()
const preview = ref(false)
</script>

<template>
  <el-button link type="primary" @click="preview = true">{{ label }}</el-button>
  <el-dialog v-if="preview" v-model="preview" title="原图" append-to-body align-center width="min(94vw, 640px)">
    <BusinessImage :src="src" :alt="label" fit="contain" class="original" />
  </el-dialog>
</template>

<style scoped>
.original { width: 100%; max-height: 70dvh; }
</style>
