<template>
  <nav class="nav-links" aria-label="任务工作台">
    <router-link :to="{ name: 'my-tasks' }">我的任务</router-link>
    <router-link :to="{ name: 'task-drafts' }">草稿箱</router-link>
    <router-link :to="{ name: 'task-applications' }">我的申请</router-link>
    <router-link :to="{ name: 'my-fulfillments' }">我的履约</router-link>
  </nav>
</template>
