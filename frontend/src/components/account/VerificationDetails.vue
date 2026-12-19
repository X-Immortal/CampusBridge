<script setup lang="ts">
import { computed, ref } from 'vue'
import { ChevronDown, Eye, EyeOff, Image } from '@lucide/vue'
import type { Schema } from '@/api/types'
import { formatDateTime } from '@/composables/presentation'
import BusinessImage from '@/components/shared/BusinessImage.vue'

const props = defineProps<{ verification: Schema<'VerificationDetail'> }>()
const revealed = ref(false)
const showEvidence = ref(false)
const studentNumber = computed(() => {
  const number = props.verification.studentNumber ?? ''
  return revealed.value ? number : number.slice(-4).padStart(number.length, '•')
})
</script>

<template>
  <section class="verification-details">
    <div v-if="verification.status !== 'REJECTED'" class="campus-card">
      <div class="school">
        <h2>{{ verification.school }}</h2>
        <p v-if="verification.department">{{ verification.department }}</p>
        <dl>
          <dt>姓名</dt><dd>{{ verification.realName }}</dd>
          <dt>学号</dt>
          <dd class="tabular">
            <span>{{ studentNumber }}</span>
            <button
              v-if="verification.studentNumber"
              type="button"
              :aria-label="revealed ? '隐藏完整学号' : '显示完整学号'"
              :aria-pressed="revealed"
              @click="revealed = !revealed"
            >
              <EyeOff v-if="revealed" :size="16" aria-hidden="true" />
              <Eye v-else :size="16" aria-hidden="true" />
            </button>
          </dd>
        </dl>
      </div>
      <img src="@/assets/illustrations/campus-card.svg" alt="" width="370" height="222" />
    </div>
    <p v-if="verification.createdAt" class="submitted">
      申请时间 <time class="tabular" :datetime="verification.createdAt">{{ formatDateTime(verification.createdAt) }}</time>
    </p>
    <template v-if="verification.evidenceUrl">
      <button type="button" class="toggle-proof" :aria-expanded="showEvidence" @click="showEvidence = !showEvidence">
        <Image :size="16" aria-hidden="true" />
        {{ showEvidence ? '收起' : '查看' }}证明材料
        <ChevronDown :size="15" aria-hidden="true" />
      </button>
      <BusinessImage v-if="showEvidence" :src="verification.evidenceUrl" class="proof" fit="contain" alt="实名证明材料" />
    </template>
  </section>
</template>

<style scoped>
.verification-details { container-type: inline-size; font-size: var(--font-size-sm); }
.campus-card {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
  padding: 12px clamp(16px, 4cqw, 32px);
  min-height: 190px;
  border-radius: var(--radius-card);
  background: linear-gradient(107deg, #faf7fc 12%, var(--color-brand-soft) 67%, var(--color-gold-bg));
}
.school { min-width: 0; overflow-wrap: anywhere; padding-block: 12px; }
h2 { margin: 0; font-size: var(--font-size-xl); line-height: 1.4; }
p { margin: 3px 0 0; color: var(--color-text-secondary); }
dl { display: grid; grid-template-columns: 50px minmax(0, 1fr); align-items: center; gap: 4px 0; margin: 19px 0 0; }
dt { color: var(--color-text-muted); }
dd { display: flex; align-items: center; gap: 4px; margin: 0; font-weight: 500; line-height: 1.85; }
button {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  background: transparent;
  border: 0;
  padding: 0;
  color: var(--color-text-muted);
}
dd button { flex: none; width: 30px; height: 30px; }
button:hover, button[aria-pressed=true] { color: var(--color-brand); }
img { width: min(46%, 320px); height: auto; flex: none; }
.submitted {
  display: flex;
  flex-wrap: wrap;
  gap: 4px 20px;
  padding-block: 17px;
  margin: 0;
  border-bottom: 1px solid var(--color-divider);
  color: var(--color-text-muted);
}
time { color: var(--color-text-secondary); }
.toggle-proof { gap: 7px; padding-block: 16px; color: var(--color-brand); font-weight: 500; }
.toggle-proof[aria-expanded=true] svg:last-child { transform: rotate(180deg); }
.proof { display: block; width: min(100%, 340px); max-height: 250px; border-radius: var(--radius-control); }
@container (max-width: 520px) {
  .campus-card {
    display: grid;
    grid-template-columns: minmax(0, 1fr) 40%;
    gap: 3px 6px;
    padding-block: 14px;
    min-height: 0;
  }
  .school { display: contents; }
  h2, .school p { overflow-wrap: anywhere; }
  h2 { align-self: end; font-size: 1.14rem; }
  .school p { align-self: start; margin: 0; }
  img { grid-area: 1/2/3/3; width: 100%; }
  dl { grid-column: 1/-1; margin-top: 8px; }
}
</style>
