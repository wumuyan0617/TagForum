<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ApiError } from '@/api/request'
import { useUserStore } from '@/stores/user'
import { formatMuteUntil } from '@/utils/format'
import { passwordError as validatePassword } from '@/utils/accountRules'
import { toast } from '@/utils/toast'

const router = useRouter()
const userStore = useUserStore()

const nickname = ref('')
const nicknameSaving = ref(false)
const nicknameError = ref('')

const passwordForm = reactive({ oldPassword: '', newPassword: '', confirmPassword: '' })
const passwordSaving = ref(false)
const passwordError = ref('')

const roleLabel = computed(() => (userStore.isAdmin ? '管理员' : '普通用户'))

onMounted(async () => {
  await userStore.ensureLoaded()
  nickname.value = userStore.user?.nickname ?? ''
})

async function saveNickname(): Promise<void> {
  nicknameError.value = ''
  const value = nickname.value.trim()
  if (!value) {
    nicknameError.value = '昵称不能为空'
    return
  }
  if (value.length > 32) {
    nicknameError.value = '昵称最多 32 个字符'
    return
  }
  nicknameSaving.value = true
  try {
    await userStore.updateProfile({ nickname: value })
    toast('昵称已更新', 'success')
  } catch (error) {
    nicknameError.value = error instanceof ApiError ? error.message : '保存失败，请稍后再试'
  } finally {
    nicknameSaving.value = false
  }
}

async function savePassword(): Promise<void> {
  passwordError.value = ''
  if (!passwordForm.oldPassword) {
    passwordError.value = '请输入原密码'
    return
  }
  passwordError.value = validatePassword(passwordForm.newPassword)
  if (passwordError.value) return
  if (passwordForm.newPassword !== passwordForm.confirmPassword) {
    passwordError.value = '两次输入的新密码不一致'
    return
  }
  passwordSaving.value = true
  try {
    await userStore.changePassword(passwordForm.oldPassword, passwordForm.newPassword)
    passwordForm.oldPassword = ''
    passwordForm.newPassword = ''
    passwordForm.confirmPassword = ''
    toast('密码已修改', 'success')
  } catch (error) {
    passwordError.value = error instanceof ApiError ? error.message : '修改失败，请稍后再试'
  } finally {
    passwordSaving.value = false
  }
}

async function handleLogout(): Promise<void> {
  await userStore.logoutAction()
  toast('已退出登录', 'success')
  await router.replace({ name: 'home' })
}
</script>

<template>
  <div class="profile stack">
    <section class="profile__hero card">
      <div class="profile__avatar">{{ userStore.displayName.slice(0, 1) }}</div>
      <div class="profile__identity">
        <h1 class="profile__name">{{ userStore.user?.nickname }}</h1>
        <p class="profile__meta">
          <span class="badge" :class="userStore.isAdmin ? 'badge--admin' : 'badge--user'">
            {{ roleLabel }}
          </span>
          <span class="muted">@{{ userStore.user?.username }}</span>
        </p>
      </div>
      <div class="spacer" />
      <button type="button" class="btn" @click="handleLogout">退出登录</button>
    </section>

    <div
      v-if="userStore.isMuted"
      class="alert alert--warning"
      role="status"
    >
      账号处于禁言状态（截止：{{ formatMuteUntil(userStore.user?.muteUntil) }}），
      期间可以浏览，但不能发帖、评论、回复。
    </div>

    <section class="profile__panel card">
      <h2 class="profile__panel-title">基本资料</h2>
      <form class="profile__form" @submit.prevent="saveNickname">
        <div class="field">
          <label class="field__label" for="profile-nickname">昵称</label>
          <input
            id="profile-nickname"
            v-model="nickname"
            class="input"
            type="text"
            maxlength="32"
          />
          <span class="field__hint">其他用户看到的名字，可随时修改</span>
        </div>
        <p v-if="nicknameError" class="field__error">{{ nicknameError }}</p>
        <div class="profile__actions">
          <button type="submit" class="btn btn--primary" :disabled="nicknameSaving">
            {{ nicknameSaving ? '保存中…' : '保存昵称' }}
          </button>
        </div>
      </form>
    </section>

    <section class="profile__panel card">
      <h2 class="profile__panel-title">修改密码</h2>
      <form class="profile__form" @submit.prevent="savePassword">
        <div class="field">
          <label class="field__label" for="profile-old-password">原密码</label>
          <input
            id="profile-old-password"
            v-model="passwordForm.oldPassword"
            class="input"
            type="password"
            autocomplete="current-password"
          />
        </div>
        <div class="field">
          <label class="field__label" for="profile-new-password">新密码</label>
          <input
            id="profile-new-password"
            v-model="passwordForm.newPassword"
            class="input"
            type="password"
            autocomplete="new-password"
            placeholder="8-32 位"
          />
        </div>
        <div class="field">
          <label class="field__label" for="profile-confirm-password">确认新密码</label>
          <input
            id="profile-confirm-password"
            v-model="passwordForm.confirmPassword"
            class="input"
            type="password"
            autocomplete="new-password"
          />
        </div>
        <p v-if="passwordError" class="field__error">{{ passwordError }}</p>
        <div class="profile__actions">
          <button type="submit" class="btn btn--primary" :disabled="passwordSaving">
            {{ passwordSaving ? '提交中…' : '修改密码' }}
          </button>
        </div>
      </form>
    </section>
  </div>
</template>

<style scoped>
.profile {
  max-width: 720px;
  margin: 0 auto;
}

.profile__hero {
  display: flex;
  align-items: center;
  gap: var(--sp-4);
  padding: var(--sp-5) var(--sp-6);
}

.profile__avatar {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 56px;
  height: 56px;
  border-radius: 50%;
  background: var(--c-primary-soft);
  color: var(--c-primary);
  font-size: var(--fs-lg);
  font-weight: 700;
}

.profile__name {
  font-size: var(--fs-lg);
  font-weight: 700;
}

.profile__meta {
  display: flex;
  align-items: center;
  gap: var(--sp-2);
  margin-top: var(--sp-1);
}

.profile__panel {
  padding: var(--sp-5) var(--sp-6);
}

.profile__panel-title {
  margin-bottom: var(--sp-4);
  font-size: var(--fs-base);
  font-weight: 700;
}

.profile__actions {
  display: flex;
  justify-content: flex-end;
}

@media (max-width: 640px) {
  .profile__hero {
    flex-wrap: wrap;
  }
}
</style>
