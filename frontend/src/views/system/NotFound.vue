<template>
  <main class="not-found">
    <section>
      <img src="@/assets/illustrations/lost-boat.svg" alt="" width="320" height="174" />
      <h1>找不到这个页面</h1>
      <p>链接可能已失效，或内容已被移除。</p>
      <router-link to="/" class="el-button el-button--primary">返回发现</router-link>
    </section>
  </main>
</template>

<style scoped>
.not-found {
  min-height: 100svh;
  padding: 20px;
  display: grid;
  place-items: center;
  text-align: center;
}
section {
  width: min(100%, 460px);
  padding: 28px 20px 40px;
  border: var(--sheet-border);
  border-radius: var(--sheet-radius);
  background: var(--sheet-bg);
  box-shadow: var(--sheet-shadow);
}
img { max-width: 100%; height: auto; }
h1 { margin: 8px 0 0; font-size: var(--font-size-xl); }
p { margin: 6px 0 24px; color: var(--color-text-secondary); }
a { min-width: 132px; min-height: 38px; }
</style>
