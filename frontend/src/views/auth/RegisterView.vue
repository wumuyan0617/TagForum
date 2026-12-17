<script setup lang="ts">
import { reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ApiError } from '@/api/request'
import { useUserStore } from '@/stores/user'
import { passwordError, usernameError } from '@/utils/accountRules'
import { toast } from '@/utils/toast'

const router = useRouter()
const userStore = useUserStore()

const form = reactive({
  username: '',
  nickname: '',
  password: '',
  confirmPassword: '',
})
const error = ref('')
const loading = ref(false)
const showPassword = ref(false)

function validate(): string {
  const username = form.username.trim()
  const invalidUsername = usernameError(username)
  if (invalidUsername) return invalidUsername
  if (!form.nickname.trim()) return '请填写昵称'
  if (form.nickname.trim().length > 32) return '昵称最多 32 个字符'
  const invalidPassword = passwordError(form.password)
  if (invalidPassword) return invalidPassword
  if (form.password !== form.confirmPassword) return '两次输入的密码不一致'
  return ''
}

async function submit(): Promise<void> {
  error.value = validate()
  if (error.value) return

  loading.value = true
  try {
    await userStore.registerAction({
      username: form.username.trim(),
      nickname: form.nickname.trim(),
      password: form.password,
    })
    toast('注册成功，已自动登录', 'success')
    await router.replace({ name: 'home' })
  } catch (err) {
    error.value = err instanceof ApiError ? err.message : '注册失败，请稍后再试'
  } finally {
    loading.value = false
  }
}
</script>

<template>
  <div class="auth">
    <section class="auth__card card">
      <header class="auth__head">
        <h1 class="auth__title">注册新账号</h1>
        <p class="muted">注册后即可发帖、评论与点赞</p>
      </header>

      <form class="auth__form" @submit.prevent="submit">
        <div class="field">
          <label class="field__label" for="register-username">用户名</label>
          <input
            id="register-username"
            v-model="form.username"
            class="input"
            type="text"
            autocomplete="username"
            placeholder="3-32 位字母、数字或下划线"
          />
          <span class="field__hint">登录用，注册后不可修改</span>
        </div>

        <div class="field">
          <label class="field__label" for="register-nickname">昵称</label>
          <input
            id="register-nickname"
            v-model="form.nickname"
            class="input"
            type="text"
            placeholder="展示给其他用户的名字"
          />
        </div>

        <div class="field">
          <label class="field__label" for="register-password">密码</label>
          <div class="auth__password">
            <input
              id="register-password"
              v-model="form.password"
              class="input"
              :type="showPassword ? 'text' : 'password'"
              autocomplete="new-password"
              placeholder="8-32 位"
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

        <div class="field">
          <label class="field__label" for="register-confirm">确认密码</label>
          <input
            id="register-confirm"
            v-model="form.confirmPassword"
            class="input"
            :type="showPassword ? 'text' : 'password'"
            autocomplete="new-password"
            placeholder="再输入一次密码"
          />
        </div>

        <p v-if="error" class="alert alert--danger">{{ error }}</p>

        <button type="submit" class="btn btn--primary btn--block" :disabled="loading">
          {{ loading ? '注册中…' : '注册并登录' }}
        </button>
      </form>

      <p class="auth__switch">
        已经有账号？
        <RouterLink :to="{ name: 'login' }">去登录</RouterLink>
      </p>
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
  width: min(100%, 440px);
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
</style>
