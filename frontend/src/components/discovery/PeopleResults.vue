<script setup lang="ts">
import { computed } from 'vue'
import { BadgeCheck, ChevronRight } from '@lucide/vue'
import type { Result } from '@/api/types'
import { relatedPeople } from '@/composables/discovery'
import { useDiscoverySearch } from '@/stores/discoverySearch'
import UserAvatar from '@/components/shared/UserAvatar.vue'
import ChatStartButton from '@/components/chat/ChatStartButton.vue'

const props = defineProps<{ results: Result<'searchUsers'>; hasContent: boolean }>()
const search = useDiscoverySearch()
const people = computed(() => props.results.items ?? [])
const preview = computed(() => search.view === 'latest')
const shown = computed(() => preview.value
  ? relatedPeople(people.value, search.keyword, props.hasContent)
  : people.value)
</script>

<template>
  <section v-if="people.length" class="people" aria-label="匹配的同学">
    <button v-if="!shown.length" class="people__more" type="button" @click="search.chooseView('people')">
      <span class="people__faces" aria-hidden="true">
        <UserAvatar v-for="user in people.slice(0, 3)" :key="user.userId" size="sm" :src="user.avatarUrl" :name="user.nickname" />
      </span>
      {{ results.total }} 位同学的昵称含「{{ search.keyword }}」
      <ChevronRight :size="15" />
    </button>
    <template v-else>
      <header>
        <h2>{{ preview ? '相关同学' : '同学 · ' + results.total }}</h2>
        <router-link v-if="preview && (results.total ?? 0) > shown.length" class="action-link"
          :to="{ name: 'home', query: { q: search.keyword, view: 'people' } }">
          查看全部 {{ results.total }} 位 <ChevronRight :size="14" />
        </router-link>
      </header>
      <article v-for="person in shown" :key="person.userId" class="person">
        <router-link v-if="person.userId" :to="{ name: 'user-profile', params: { userId: person.userId } }">
          <UserAvatar :name="person.nickname" :src="person.avatarUrl" />
          <div class="person__identity">
            <strong>{{ person.nickname }}</strong>
            <span v-if="person.verified" class="person__verified"><BadgeCheck :size="14" />已实名</span>
            <span v-if="person.campus" class="muted person__campus">{{ person.campus }}校区</span>
          </div>
        </router-link>
        <ChatStartButton :peer-id="person.userId" size="small" />
      </article>
    </template>
  </section>
</template>

<style scoped>
.people { margin: 0 var(--feed-inset) 12px; border-bottom: 1px solid var(--color-border-soft); }
header, .person, .person a, .person__identity, .people__more, .person__verified {
  display: flex;
  align-items: center;
  gap: 10px;
}
header, .person { justify-content: space-between; }
h2 { margin: 0; font-size: var(--font-size-base); }
.person { padding: 14px 0; }
.person + .person { border-top: 1px solid var(--color-border-soft); }
.person a, .person__identity { min-width: 0; }
.person__identity { flex-wrap: wrap; gap: 2px 7px; overflow-wrap: anywhere; }
.person__verified { gap: 3px; font-size: var(--font-size-xs); color: var(--color-success-text); }
.person__campus { flex-basis: 100%; font-size: var(--font-size-xs); }
.person a:hover, .people__more:hover { color: var(--color-brand); }
.people__more {
  width: 100%;
  padding: 4px 0 12px;
  border: 0;
  color: var(--color-text-secondary);
  background: transparent;
  font-size: var(--font-size-sm);
  text-align: left;
  overflow-wrap: anywhere;
}
.people__faces { display: flex; padding-left: 6px; }
.people__faces .user-avatar { margin-left: -6px; border: 2px solid var(--color-surface); }
.people__more svg { margin-left: auto; flex-shrink: 0; }
</style>
