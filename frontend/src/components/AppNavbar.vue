<script setup lang="ts">
import { ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { useUserStore } from '@/stores/user'
import { toast } from '@/utils/toast'

const route = useRoute()
const router = useRouter()
const userStore = useUserStore()

const menuOpen = ref(false)
const userMenuOpen = ref(false)
const keyword = ref(typeof route.query.keyword === 'string' ? route.query.keyword : '')

watch(
  () => route.fullPath,
  () => {
    menuOpen.value = false
    userMenuOpen.value = false
  },
)

function submitSearch(): void {
  const value = keyword.value.trim()
  router.push({ name: 'search', query: value ? { keyword: value } : {} })
}

async function handleLogout(): Promise<void> {
  userMenuOpen.value = false
  await userStore.logoutAction()
  toast('已退出登录', 'success')
  if (route.meta.requiresAuth || route.meta.requiresAdmin) {
    router.replace({ name: 'home' })
  }
}
</script>

<template>
  <header class="navbar">
    <div class="navbar__inner">
      <RouterLink class="navbar__brand" :to="{ name: 'home' }">
        Tag<span class="navbar__brand-accent">Forum</span>
      </RouterLink>

      <button
        type="button"
        class="navbar__toggle"
        :aria-expanded="menuOpen"
        aria-label="展开导航"
        @click="menuOpen = !menuOpen"
      >
        <span class="navbar__toggle-bar" />
        <span class="navbar__toggle-bar" />
        <span class="navbar__toggle-bar" />
      </button>

      <nav class="navbar__nav" :class="{ 'navbar__nav--open': menuOpen }">
        <RouterLink class="navbar__link" :to="{ name: 'home' }">首页</RouterLink>
        <RouterLink class="navbar__link" :to="{ name: 'search' }">检索</RouterLink>
        <RouterLink class="navbar__link" :to="{ name: 'editor' }">发帖</RouterLink>
        <RouterLink
          v-if="userStore.isAdmin"
          class="navbar__link"
          :to="{ name: 'admin-sections' }"
        >
          管理后台
        </RouterLink>
      </nav>

      <form class="navbar__search" role="search" @submit.prevent="submitSearch">
        <input
          v-model="keyword"
          class="input navbar__search-input"
          type="search"
          placeholder="搜索标题或正文"
          aria-label="搜索帖子"
        />
        <button type="submit" class="btn btn--sm">搜索</button>
      </form>

      <div class="navbar__user">
        <template v-if="userStore.isLoggedIn">
          <button
            type="button"
            class="navbar__user-btn"
            :aria-expanded="userMenuOpen"
            @click.stop="userMenuOpen = !userMenuOpen"
          >
            <span class="navbar__avatar">{{ userStore.displayName.slice(0, 1) || 'U' }}</span>
            <span class="navbar__nickname">{{ userStore.displayName }}</span>
          </button>

          <div v-if="userMenuOpen" class="navbar__overlay" @click="userMenuOpen = false" />
          <div v-if="userMenuOpen" class="navbar__menu">
            <RouterLink class="navbar__menu-item" :to="{ name: 'profile' }">个人资料</RouterLink>
            <RouterLink
              v-if="userStore.isAdmin"
              class="navbar__menu-item"
              :to="{ name: 'admin-sections' }"
            >
              管理后台
            </RouterLink>
            <button
              type="button"
              class="navbar__menu-item navbar__menu-item--danger"
              @click="handleLogout"
            >
              退出登录
            </button>
          </div>
        </template>
        <template v-else>
          <RouterLink class="btn btn--sm" :to="{ name: 'login' }">登录</RouterLink>
          <RouterLink class="btn btn--sm btn--primary" :to="{ name: 'register' }">注册</RouterLink>
        </template>
      </div>
    </div>
  </header>
</template>

<style scoped>
.navbar {
  position: sticky;
  top: 0;
  z-index: 30;
  border-bottom: 1px solid var(--c-border);
  background: rgba(255, 255, 255, 0.92);
  backdrop-filter: blur(8px);
}

.navbar__inner {
  display: flex;
  align-items: center;
  gap: var(--sp-4);
  width: min(100%, var(--w-content));
  height: var(--h-navbar);
  margin: 0 auto;
  padding: 0 var(--sp-4);
}

.navbar__brand {
  flex: none;
  color: var(--c-text-1);
  font-size: var(--fs-lg);
  font-weight: 800;
  letter-spacing: -0.01em;
}

.navbar__brand-accent {
  color: var(--c-primary);
}

.navbar__nav {
  display: flex;
  align-items: center;
  gap: var(--sp-1);
}

.navbar__link {
  padding: var(--sp-2) var(--sp-3);
  border-radius: var(--r-md);
  color: var(--c-text-2);
  font-size: var(--fs-sm);
  transition: background var(--transition), color var(--transition);
}

.navbar__link:hover {
  background: var(--c-surface-soft);
  color: var(--c-text-1);
}

.navbar__link.router-link-exact-active,
.navbar__link.router-link-active {
  color: var(--c-primary);
  font-weight: 600;
}

.navbar__search {
  display: flex;
  flex: 1;
  gap: var(--sp-2);
  max-width: 320px;
  margin-left: auto;
}

.navbar__search-input {
  height: 32px;
  padding: 0 var(--sp-3);
  font-size: var(--fs-sm);
}

.navbar__user {
  position: relative;
  display: flex;
  flex: none;
  align-items: center;
  gap: var(--sp-2);
}

.navbar__user-btn {
  display: flex;
  align-items: center;
  gap: var(--sp-2);
  padding: var(--sp-1) var(--sp-2);
  border: 1px solid transparent;
  border-radius: var(--r-full);
  background: transparent;
  transition: background var(--transition), border-color var(--transition);
}

.navbar__user-btn:hover {
  border-color: var(--c-border);
  background: var(--c-surface-soft);
}

.navbar__avatar {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 28px;
  height: 28px;
  border-radius: 50%;
  background: var(--c-primary-soft);
  color: var(--c-primary);
  font-size: var(--fs-sm);
  font-weight: 600;
}

.navbar__nickname {
  max-width: 96px;
  overflow: hidden;
  font-size: var(--fs-sm);
  text-overflow: ellipsis;
  white-space: nowrap;
}

.navbar__overlay {
  position: fixed;
  inset: 0;
  z-index: 20;
}

.navbar__menu {
  position: absolute;
  top: calc(100% + var(--sp-2));
  right: 0;
  z-index: 21;
  display: flex;
  flex-direction: column;
  min-width: 140px;
  padding: var(--sp-1);
  border: 1px solid var(--c-border);
  border-radius: var(--r-md);
  background: var(--c-surface);
  box-shadow: var(--shadow-md);
}

.navbar__menu-item {
  padding: var(--sp-2) var(--sp-3);
  border: 0;
  border-radius: var(--r-sm);
  background: transparent;
  color: var(--c-text-1);
  font-size: var(--fs-sm);
  text-align: left;
}

.navbar__menu-item:hover {
  background: var(--c-surface-soft);
  color: var(--c-text-1);
}

.navbar__menu-item--danger {
  color: var(--c-danger);
}

.navbar__menu-item--danger:hover {
  background: var(--c-danger-soft);
  color: var(--c-danger);
}

.navbar__toggle {
  display: none;
  flex-direction: column;
  gap: 4px;
  padding: var(--sp-2);
  border: 0;
  border-radius: var(--r-sm);
  background: transparent;
}

.navbar__toggle-bar {
  display: block;
  width: 18px;
  height: 2px;
  border-radius: 2px;
  background: var(--c-text-2);
}

@media (max-width: 960px) {
  .navbar__search {
    display: none;
  }
}

@media (max-width: 768px) {
  .navbar__inner {
    gap: var(--sp-2);
    padding: 0 var(--sp-3);
  }

  .navbar__toggle {
    display: flex;
  }

  .navbar__nav {
    position: absolute;
    top: var(--h-navbar);
    right: 0;
    left: 0;
    display: none;
    flex-direction: column;
    align-items: stretch;
    gap: 0;
    padding: var(--sp-2);
    border-bottom: 1px solid var(--c-border);
    background: var(--c-surface);
    box-shadow: var(--shadow-md);
  }

  .navbar__nav--open {
    display: flex;
  }

  .navbar__link {
    padding: var(--sp-3);
  }

  .navbar__nickname {
    display: none;
  }
}
</style>
