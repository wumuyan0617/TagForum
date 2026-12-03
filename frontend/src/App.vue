<script setup lang="ts">
import AppNavbar from '@/components/AppNavbar.vue'
import ToastHost from '@/components/ToastHost.vue'
</script>

<template>
  <AppNavbar />
  <main class="app-main">
    <RouterView />
  </main>
  <footer class="app-footer">
    <span>TagForum · 课程项目 MVP</span>
    <span class="muted">前端 B 部分：账号 / 评论 / 管理后台 / 公共组件</span>
  </footer>
  <ToastHost />
</template>

<style scoped>
.app-footer {
  display: flex;
  flex-wrap: wrap;
  justify-content: center;
  gap: var(--sp-3);
  padding: var(--sp-6) var(--sp-4) var(--sp-8);
  border-top: 1px solid var(--c-border);
  color: var(--c-text-3);
  font-size: var(--fs-xs);
}
</style>
