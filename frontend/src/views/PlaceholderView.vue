<script setup lang="ts">
import { computed } from 'vue'
import { useRoute } from 'vue-router'

/**
 * 内容线（模块②③）页面的占位：路由与导航已由 B 搭好，
 * D 把 @/views/... 里对应的真实页面补上后，在 router/index.ts 替换 component 即可。
 */
const route = useRoute()

const title = computed(() => route.meta.placeholderTitle ?? '页面建设中')
const owner = computed(() => route.meta.placeholderOwner ?? '待分配')
const notes = computed(() => route.meta.placeholderNotes ?? '')
const path = computed(() => route.fullPath)
</script>

<template>
  <section class="placeholder card">
    <span class="badge badge--admin">占位页</span>
    <h1 class="placeholder__title">{{ title }}</h1>
    <p class="placeholder__owner">负责：{{ owner }}</p>
    <p v-if="notes" class="placeholder__notes">{{ notes }}</p>
    <p class="placeholder__path">当前路径：<code>{{ path }}</code></p>

    <div class="placeholder__links">
      <RouterLink class="btn btn--sm btn--primary" :to="{ name: 'post-detail', params: { id: 1 } }">
        看帖子详情 + 评论区演示
      </RouterLink>
      <RouterLink class="btn btn--sm" :to="{ name: 'login' }">登录 / 注册</RouterLink>
      <RouterLink class="btn btn--sm" :to="{ name: 'admin-sections' }">
        管理后台（需管理员）
      </RouterLink>
    </div>

    <p class="muted placeholder__hint">
      B 已交付脚手架、Navbar、PostCard、Pager、TagSelector、CommentSection 等公共组件，D 直接复用即可。
    </p>
  </section>
</template>

<style scoped>
.placeholder {
  display: flex;
  flex-direction: column;
  align-items: flex-start;
  gap: var(--sp-3);
  max-width: 720px;
  margin: var(--sp-6) auto;
  padding: var(--sp-8) var(--sp-6);
}

.placeholder__title {
  font-size: var(--fs-xl);
  font-weight: 800;
}

.placeholder__owner {
  color: var(--c-text-2);
  font-size: var(--fs-sm);
}

.placeholder__notes {
  color: var(--c-text-2);
  font-size: var(--fs-sm);
}

.placeholder__path {
  color: var(--c-text-3);
  font-size: var(--fs-xs);
}

.placeholder__path code {
  padding: 1px 4px;
  border-radius: var(--r-sm);
  background: var(--c-surface-soft);
}

.placeholder__links {
  display: flex;
  flex-wrap: wrap;
  gap: var(--sp-2);
  margin-top: var(--sp-2);
}

.placeholder__hint {
  margin-top: var(--sp-2);
}
</style>
