<script setup lang="ts">
import { useRouter } from 'vue-router'
import { ArrowRight, CalendarCheck, Plus, ShieldCheck, Sparkles } from '@lucide/vue'
import { checkIn } from '@/api/account'
import { useSessionStore } from '@/stores/session'
import { useAction } from '@/composables/useRequest'
import RecommendationsPanel from '@/components/discovery/RecommendationsPanel.vue'
import ContentFeed from '@/components/discovery/ContentFeed.vue'

const router = useRouter()
const session = useSessionStore()
const { busy, run } = useAction()

async function quickCheckIn() {
  await run(() => checkIn(), '签到成功，已获得 5 积分')
}
</script>

<template>
  <div class="discovery-page stack stack--lg">
    <section class="campus-banner">
      <div class="campus-banner__copy">
        <h1 class="campus-banner__title">校园互助，让每一次委托都有回应</h1>
        <p class="campus-banner__desc">
          实名核验同学身份，托管积分保障履约，跑腿代办、学习辅导与校园交流一站直达。
        </p>
      </div>
      <div class="campus-banner__actions">
        <router-link v-if="router.hasRoute('task-publish')" :to="{ name: 'task-publish' }">
          <el-button type="primary">
            <Plus :size="15" class="btn-icon" aria-hidden="true" />
            发布互助任务
          </el-button>
        </router-link>
        <router-link v-if="router.hasRoute('tasks')" :to="{ name: 'tasks' }">
          <el-button>浏览任务大厅</el-button>
        </router-link>
      </div>
    </section>

    <div class="discovery-layout">
      <section class="discovery-main">
        <ContentFeed />
      </section>

      <aside class="discovery-rail" aria-label="快捷入口与精选榜单">
        <el-card v-if="session.identity" class="member-card">
          <div v-if="!session.identity.verified" class="verify-prompt">
            <div class="verify-prompt__head">
              <ShieldCheck :size="18" class="verify-prompt__icon" aria-hidden="true" />
              <strong>完成校园实名认证</strong>
            </div>
            <p class="verify-prompt__desc">通过核验后解锁发布任务与接单权限，首次认证即赠 100 初始积分。</p>
            <router-link :to="{ name: 'account', query: { section: 'verification' } }" class="full-width">
              <el-button type="primary" size="small" class="full-width">前往实名认证</el-button>
            </router-link>
          </div>
          <div v-else class="checkin-box">
            <div class="checkin-box__head">
              <Sparkles :size="16" class="checkin-box__icon" aria-hidden="true" />
              <strong>每日校园签到</strong>
            </div>
            <p class="checkin-box__desc">每日首次签到领取 5 积分，可用于发布积分托管任务。</p>
            <div class="checkin-box__actions">
              <el-button type="primary" size="small" :loading="busy" @click="quickCheckIn">
                <CalendarCheck :size="14" class="btn-icon" aria-hidden="true" />
                立即签到 +5
              </el-button>
              <router-link v-if="router.hasRoute('points')" :to="{ name: 'points' }" class="action-link">
                积分明细
                <ArrowRight :size="13" aria-hidden="true" />
              </router-link>
            </div>
          </div>
        </el-card>

        <el-card v-else class="guest-card">
          <strong class="guest-card__title">加入同校互助网络</strong>
          <p class="guest-card__desc">登录后即可发帖交流、私聊沟通，实名认证后可发布或承接校园任务。</p>
          <div class="guest-card__actions">
            <router-link v-if="router.hasRoute('login')" :to="{ name: 'login' }" class="full-width">
              <el-button type="primary" size="small" class="full-width">登录账号</el-button>
            </router-link>
            <router-link v-if="router.hasRoute('register')" :to="{ name: 'register' }" class="full-width">
              <el-button size="small" class="full-width">注册新账号</el-button>
            </router-link>
          </div>
        </el-card>

        <RecommendationsPanel />
      </aside>
    </div>
  </div>
</template>

<style scoped>
.campus-banner {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  justify-content: space-between;
  gap: 16px 24px;
  padding: 22px 24px;
  background: linear-gradient(125deg, var(--color-surface) 0%, #fcf8fd 65%, var(--color-brand-soft) 100%);
  border: var(--card-border);
  border-radius: var(--radius-card);
  box-shadow: var(--shadow-card);
}

.campus-banner__copy {
  display: grid;
  gap: 6px;
  max-width: 60ch;
}

.campus-banner__title {
  margin: 0;
  font-size: var(--font-size-xl);
  font-weight: 700;
  letter-spacing: -0.02em;
  color: var(--color-text);
  line-height: 1.3;
}

.campus-banner__desc {
  margin: 0;
  font-size: var(--font-size-sm);
  color: var(--color-text-secondary);
}

.campus-banner__actions {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 10px;
}

.btn-icon {
  margin-right: 4px;
}

.discovery-layout {
  display: grid;
  grid-template-columns: minmax(0, 1fr) 316px;
  gap: 20px;
  align-items: start;
}

.discovery-main {
  min-width: 0;
}

.discovery-rail {
  position: sticky;
  top: calc(var(--header-height) + 20px);
  display: grid;
  gap: 16px;
}

.verify-prompt,
.checkin-box,
.guest-card {
  display: grid;
  gap: 10px;
}

.verify-prompt__head,
.checkin-box__head {
  display: flex;
  align-items: center;
  gap: 7px;
  font-size: var(--font-size-base);
  color: var(--color-text);
}

.verify-prompt__icon {
  color: var(--color-brand);
}

.checkin-box__icon {
  color: var(--color-gold);
}

.verify-prompt__desc,
.checkin-box__desc,
.guest-card__desc {
  margin: 0;
  font-size: var(--font-size-xs);
  line-height: 1.6;
  color: var(--color-text-secondary);
}

.checkin-box__actions {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
  padding-top: 2px;
}

.guest-card__title {
  font-size: var(--font-size-base);
  color: var(--color-text);
}

.guest-card__actions {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 8px;
}

.full-width {
  width: 100%;
}

@media (max-width: 920px) {
  .discovery-layout {
    grid-template-columns: 1fr;
  }

  .discovery-rail {
    position: static;
  }
}
</style>
