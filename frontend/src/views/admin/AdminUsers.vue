<script setup lang="ts">
import { onMounted, ref } from 'vue'
import type { AdminUser } from '@/api/types'
import { listAdminUsers, muteUser } from '@/api/admin'
import { ApiError } from '@/api/request'
import { formatMuteUntil, formatTime } from '@/utils/format'
import { toast } from '@/utils/toast'
import AppDialog from '@/components/AppDialog.vue'
import AppPager from '@/components/AppPager.vue'
import EmptyState from '@/components/EmptyState.vue'
import LoadingBlock from '@/components/LoadingBlock.vue'

const keyword = ref('')
const page = ref(1)
const size = ref(10)
const total = ref(0)
const users = ref<AdminUser[]>([])
const loading = ref(false)

const muteOpen = ref(false)
const muteTarget = ref<AdminUser | null>(null)
const muteHours = ref(24)
const muteSaving = ref(false)

const durationOptions = [
  { value: 1, label: '1 小时' },
  { value: 24, label: '1 天' },
  { value: 72, label: '3 天' },
  { value: 168, label: '7 天' },
  { value: 0, label: '永久' },
]

onMounted(load)

async function load(): Promise<void> {
  loading.value = true
  try {
    const result = await listAdminUsers({
      keyword: keyword.value.trim() || undefined,
      page: page.value,
      size: size.value,
    })
    users.value = result.list
    total.value = result.total
  } catch {
    /* 错误提示由 request 拦截器统一处理 */
  } finally {
    loading.value = false
  }
}

function search(): void {
  page.value = 1
  void load()
}

function changePage(next: number): void {
  page.value = next
  void load()
}

function changeSize(next: number): void {
  size.value = next
  page.value = 1
  void load()
}

function mutedNow(user: AdminUser): boolean {
  if (!user.muted) return false
  if (!user.muteUntil) return true
  return new Date(user.muteUntil).getTime() > Date.now()
}

function openMute(user: AdminUser): void {
  muteTarget.value = user
  muteHours.value = 24
  muteOpen.value = true
}

async function confirmMute(): Promise<void> {
  const target = muteTarget.value
  if (!target) return
  muteSaving.value = true
  try {
    const payload = muteHours.value > 0 ? { muted: true, hours: muteHours.value } : { muted: true }
    await muteUser(target.id, payload)
    muteOpen.value = false
    toast(`已禁言 ${target.nickname}`, 'success')
    await load()
  } catch (err) {
    if (err instanceof ApiError && err.code === 40001) toast(err.message, 'error')
  } finally {
    muteSaving.value = false
  }
}

async function unmute(user: AdminUser): Promise<void> {
  try {
    await muteUser(user.id, { muted: false })
    toast(`已解除 ${user.nickname} 的禁言`, 'success')
    await load()
  } catch (err) {
    if (err instanceof ApiError && err.code === 40001) toast(err.message, 'error')
  }
}
</script>

<template>
  <section class="admin-page">
    <header class="admin-page__head">
      <div>
        <h1 class="page-title">用户管理</h1>
        <p class="muted">按用户名或昵称搜索，禁言期间用户不能发帖、评论与回复</p>
      </div>
      <form class="admin-page__search" @submit.prevent="search">
        <input v-model="keyword" class="input" type="search" placeholder="搜索用户名 / 昵称" />
        <button type="submit" class="btn btn--primary">搜索</button>
      </form>
    </header>

    <div class="admin-page__panel card">
      <LoadingBlock v-if="loading && users.length === 0" :rows="5" />
      <EmptyState
        v-else-if="!loading && users.length === 0"
        title="没有匹配的用户"
        description="换个关键字再试试"
      />
      <table v-else class="table">
        <thead>
          <tr>
            <th>用户名</th>
            <th>昵称</th>
            <th>角色</th>
            <th>状态</th>
            <th>注册时间</th>
            <th>操作</th>
          </tr>
        </thead>
        <tbody>
          <tr v-for="user in users" :key="user.id">
            <td>@{{ user.username }}</td>
            <td>{{ user.nickname }}</td>
            <td>
              <span class="badge" :class="user.role === 'ADMIN' ? 'badge--admin' : 'badge--user'">
                {{ user.role === 'ADMIN' ? '管理员' : '普通用户' }}
              </span>
            </td>
            <td>
              <template v-if="mutedNow(user)">
                <span class="badge badge--danger">禁言中</span>
                <span class="admin-page__until">
                  {{ user.muteUntil ? `至 ${formatMuteUntil(user.muteUntil)}` : '永久' }}
                </span>
              </template>
              <span v-else class="badge badge--ok">正常</span>
            </td>
            <td class="muted">{{ formatTime(user.createdAt) }}</td>
            <td>
              <button
                v-if="mutedNow(user)"
                type="button"
                class="link-btn"
                @click="unmute(user)"
              >
                解除禁言
              </button>
              <button
                v-else-if="user.role !== 'ADMIN'"
                type="button"
                class="link-btn link-btn--danger"
                @click="openMute(user)"
              >
                禁言
              </button>
              <span v-else class="muted">—</span>
            </td>
          </tr>
        </tbody>
      </table>
    </div>

    <AppPager
      v-if="total > size"
      :page="page"
      :size="size"
      :total="total"
      @update:page="changePage"
      @update:size="changeSize"
    />

    <AppDialog v-model:open="muteOpen" title="禁言用户" width="440px">
      <p v-if="muteTarget" class="admin-page__mute-intro">
        即将禁言 <strong>{{ muteTarget.nickname }}</strong>
        （@{{ muteTarget.username }}），期间不能发帖、评论与回复。
      </p>
      <div class="field">
        <label class="field__label" for="mute-duration">禁言时长</label>
        <select id="mute-duration" v-model.number="muteHours" class="select">
          <option v-for="option in durationOptions" :key="option.value" :value="option.value">
            {{ option.label }}
          </option>
        </select>
      </div>

      <template #footer>
        <button type="button" class="btn" :disabled="muteSaving" @click="muteOpen = false">
          取消
        </button>
        <button type="button" class="btn btn--danger" :disabled="muteSaving" @click="confirmMute">
          {{ muteSaving ? '处理中…' : '确认禁言' }}
        </button>
      </template>
    </AppDialog>
  </section>
</template>

<style scoped>
.admin-page {
  display: flex;
  flex-direction: column;
  gap: var(--sp-4);
}

.admin-page__head {
  display: flex;
  flex-wrap: wrap;
  align-items: flex-end;
  justify-content: space-between;
  gap: var(--sp-3);
}

.admin-page__panel {
  overflow: hidden;
}

.admin-page__search {
  display: flex;
  gap: var(--sp-2);
  width: min(100%, 340px);
}

.admin-page__until {
  margin-left: var(--sp-2);
  color: var(--c-text-3);
  font-size: var(--fs-xs);
}

.admin-page__mute-intro {
  margin-bottom: var(--sp-4);
  color: var(--c-text-2);
  font-size: var(--fs-sm);
}
</style>
