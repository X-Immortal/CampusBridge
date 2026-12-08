<template>
  <section class="page-article not-found-wrap">
    <div class="paper-surface not-found-card">
      <el-result icon="warning" title="找不到这个页面" sub-title="链接可能已失效或内容已被移除。">
        <template #extra>
          <router-link to="/">
            <el-button type="primary">返回首页</el-button>
          </router-link>
        </template>
      </el-result>
    </div>
  </section>
</template>

<style scoped>
.not-found-wrap {
  padding-top: 32px;
}

.not-found-card {
  padding: 20px;
}
</style>
