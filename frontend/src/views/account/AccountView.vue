<script setup lang="ts">
import { computed } from 'vue'
import HelpTip from '@/components/shared/HelpTip.vue'
import { useRoute } from 'vue-router'
import ProfileEditor from '@/components/account/ProfileEditor.vue'
import VerificationPanel from '@/components/account/VerificationPanel.vue'
import SecuritySettings from '@/components/account/SecuritySettings.vue'
import BlockList from '@/components/chat/BlockList.vue'
import MyShell from '@/components/account/MyShell.vue'

const route = useRoute()
const section = computed(() => route.query.section)
</script>

<template>
  <MyShell>
    <VerificationPanel v-if="section === 'verification'" />
    <template v-else-if="section === 'email' || section === 'password' || section === 'security'">
      <h1 class="mine-head__title">账号安全</h1>
      <SecuritySettings />
    </template>
    <BlockList v-else-if="section === 'blocks'">
      <template #heading="{ count }">
        <h1 class="mine-head__title">黑名单 <span v-if="count" class="block-count">{{ count }} 人</span></h1>
      </template>
    </BlockList>
    <template v-else>
      <h1 class="mine-head__title">个人资料 <span class="profile-scope">主页公开</span><HelpTip
        label="资料公开范围" text="这些资料会显示在你的个人主页上。请通过私信交换联系方式。"
      /></h1>
      <ProfileEditor />
    </template>
  </MyShell>
</template>

<style scoped>
.profile-scope, .block-count {
  margin-left: 6px;
  font-size: var(--font-size-sm);
  font-weight: 400;
  color: var(--color-text-muted);
}
</style>
