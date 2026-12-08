<script setup lang="ts">
import retro from '@/assets/brand/retro.svg'
import modern from '@/assets/brand/modern.svg'
import { useUiStyle } from '@/composables/theme'

const { style } = useUiStyle()
</script>

<template>
  <img :src="style === 'retro' ? retro : modern" width="36" height="36" alt="" />
</template>
