<script setup lang="ts">
import { useUserStore } from '@/stores/user'

const userStore = useUserStore()

const links = [
  { name: 'admin-sections', label: '分区管理', desc: '新建 / 编辑 / 删除分区' },
  { name: 'admin-content', label: '内容管理', desc: '删除违规帖子与评论' },
  { name: 'admin-users', label: '用户管理', desc: '禁言 / 解禁用户' },
]
</script>

<template>
  <div class="admin">
    <aside class="admin__side card">
      <div class="admin__brand">
        <p class="admin__title">管理后台</p>
        <p class="muted">{{ userStore.displayName }} · 管理员</p>
      </div>

      <nav class="admin__nav">
        <RouterLink
          v-for="link in links"
          :key="link.name"
          class="admin__nav-link"
          :to="{ name: link.name }"
        >
          <span class="admin__nav-label">{{ link.label }}</span>
          <span class="admin__nav-desc">{{ link.desc }}</span>
        </RouterLink>
      </nav>

      <RouterLink class="btn btn--sm admin__back" :to="{ name: 'home' }">返回前台</RouterLink>
    </aside>

    <section class="admin__main">
      <RouterView />
    </section>
  </div>
</template>

<style scoped>
.admin {
  display: grid;
  grid-template-columns: 232px minmax(0, 1fr);
  gap: var(--sp-5);
  align-items: start;
}

.admin__side {
  position: sticky;
  top: calc(var(--h-navbar) + var(--sp-4));
  display: flex;
  flex-direction: column;
  gap: var(--sp-4);
  padding: var(--sp-4);
}

.admin__title {
  font-size: var(--fs-base);
  font-weight: 700;
}

.admin__nav {
  display: flex;
  flex-direction: column;
  gap: var(--sp-1);
}

.admin__nav-link {
  display: flex;
  flex-direction: column;
  gap: 2px;
  padding: var(--sp-2) var(--sp-3);
  border-radius: var(--r-md);
  color: var(--c-text-2);
  transition: background var(--transition), color var(--transition);
}

.admin__nav-link:hover {
  background: var(--c-surface-soft);
  color: var(--c-text-1);
}

.admin__nav-link.router-link-active {
  background: var(--c-primary-soft);
  color: var(--c-primary);
}

.admin__nav-label {
  font-size: var(--fs-sm);
  font-weight: 600;
}

.admin__nav-desc {
  color: var(--c-text-3);
  font-size: var(--fs-xs);
}

.admin__back {
  justify-content: center;
}

.admin__main {
  min-width: 0;
}

@media (max-width: 900px) {
  .admin {
    grid-template-columns: minmax(0, 1fr);
  }

  .admin__side {
    position: static;
  }

  .admin__nav {
    flex-direction: row;
    flex-wrap: wrap;
  }

  .admin__nav-desc {
    display: none;
  }
}
</style>
