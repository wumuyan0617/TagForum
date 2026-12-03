<script setup lang="ts">
import { reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ApiError } from '@/api/request'
import { useUserStore } from '@/stores/user'
import { toast } from '@/utils/toast'

const route = useRoute()
const router = useRouter()
const userStore = useUserStore()

const form = reactive({ username: '', password: '' })
const error = ref('')
const loading = ref(false)
const showPassword = ref(false)

/** 仅 Mock 模式展示测试账号，避免演示时到处翻 README */
const mockEnabled = import.meta.env.VITE_USE_MOCK !== 'false'
const demoAccounts = [
  { label: '管理员', username: 'admin', password: 'admin123' },
  { label: '普通用户', username: 'alice', password: 'alice123' },
  { label: '禁言用户', username: 'carol', password: 'carol123' },
]

function fill(account: { username: string; password: string }): void {
  form.username = account.username
  form.password = account.password
  error.value = ''
}

async function submit(): Promise<void> {
  error.value = ''
  if (!form.username.trim() || !form.password) {
    error.value = '请输入用户名和密码'
    return
  }
  loading.value = true
  try {
    await userStore.loginAction(form.username.trim(), form.password)
    toast(`欢迎回来，${userStore.user?.nickname ?? ''}`, 'success')
    const redirect = typeof route.query.redirect === 'string' ? route.query.redirect : '/'
    await router.replace(redirect.startsWith('/') ? redirect : '/')
  } catch (err) {
    error.value = err instanceof ApiError ? err.message : '登录失败，请稍后再试'
  } finally {
    loading.value = false
  }
}
</script>

<template>
  <div class="auth">
    <section class="auth__card card">
      <header class="auth__head">
        <h1 class="auth__title">登录 TagForum</h1>
        <p class="muted">用账号参与讨论，管理员可进入管理后台</p>
      </header>

      <form class="auth__form" @submit.prevent="submit">
        <div class="field">
          <label class="field__label" for="login-username">用户名</label>
          <input
            id="login-username"
            v-model="form.username"
            class="input"
            type="text"
            autocomplete="username"
            placeholder="请输入用户名"
          />
        </div>

        <div class="field">
          <label class="field__label" for="login-password">密码</label>
          <div class="auth__password">
            <input
              id="login-password"
              v-model="form.password"
              class="input"
              :type="showPassword ? 'text' : 'password'"
              autocomplete="current-password"
              placeholder="请输入密码"
            />
            <button
              type="button"
              class="link-btn auth__toggle"
              @click="showPassword = !showPassword"
            >
              {{ showPassword ? '隐藏' : '显示' }}
            </button>
          </div>
        </div>

        <p v-if="error" class="alert alert--danger">{{ error }}</p>

        <button type="submit" class="btn btn--primary btn--block" :disabled="loading">
          {{ loading ? '登录中…' : '登录' }}
        </button>
      </form>

      <p class="auth__switch">
        还没有账号？
        <RouterLink :to="{ name: 'register' }">立即注册</RouterLink>
      </p>

      <div v-if="mockEnabled" class="auth__demo">
        <p class="auth__demo-title">Mock 测试账号（点击填入）</p>
        <div class="auth__demo-list">
          <button
            v-for="account in demoAccounts"
            :key="account.username"
            type="button"
            class="btn btn--sm"
            @click="fill(account)"
          >
            {{ account.label }}：{{ account.username }}
          </button>
        </div>
      </div>
    </section>
  </div>
</template>

<style scoped>
.auth {
  display: flex;
  justify-content: center;
  padding: var(--sp-6) 0 var(--sp-10);
}

.auth__card {
  width: min(100%, 420px);
  padding: var(--sp-8) var(--sp-6) var(--sp-6);
}

.auth__head {
  margin-bottom: var(--sp-6);
  text-align: center;
}

.auth__title {
  margin-bottom: var(--sp-2);
  font-size: var(--fs-xl);
  font-weight: 800;
}

.auth__form .alert {
  margin-bottom: var(--sp-4);
}

.auth__password {
  position: relative;
}

.auth__password .input {
  padding-right: 56px;
}

.auth__toggle {
  position: absolute;
  top: 50%;
  right: var(--sp-3);
  transform: translateY(-50%);
}

.auth__switch {
  margin-top: var(--sp-4);
  color: var(--c-text-2);
  font-size: var(--fs-sm);
  text-align: center;
}

.auth__demo {
  margin-top: var(--sp-5);
  padding-top: var(--sp-4);
  border-top: 1px dashed var(--c-border);
}

.auth__demo-title {
  margin-bottom: var(--sp-2);
  color: var(--c-text-3);
  font-size: var(--fs-xs);
}

.auth__demo-list {
  display: flex;
  flex-wrap: wrap;
  gap: var(--sp-2);
}
</style>
