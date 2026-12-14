<script setup lang="ts">
import { computed, onMounted, ref, watch } from 'vue'
import type { AdminCommentRow, PostListItem } from '@/api/types'
import {
  deleteCommentAsAdmin,
  deletePostAsAdmin,
  listAdminComments,
} from '@/api/admin'
import { searchPosts } from '@/api/search'
import { ApiError } from '@/api/request'
import { formatTime } from '@/utils/format'
import { toast } from '@/utils/toast'
import AppPager from '@/components/AppPager.vue'
import ConfirmDialog from '@/components/ConfirmDialog.vue'
import EmptyState from '@/components/EmptyState.vue'
import LoadingBlock from '@/components/LoadingBlock.vue'

type Tab = 'posts' | 'comments'

interface PendingDelete {
  kind: 'post' | 'comment'
  id: number
  label: string
}

const tab = ref<Tab>('posts')
const keyword = ref('')
const page = ref(1)
const size = ref(10)
const total = ref(0)

const posts = ref<PostListItem[]>([])
const comments = ref<AdminCommentRow[]>([])
const loading = ref(false)

const deleteOpen = ref(false)
const pending = ref<PendingDelete | null>(null)
const deleting = ref(false)

const emptyTitle = computed(() =>
  tab.value === 'posts' ? '没有匹配的帖子' : '没有匹配的评论',
)

const deleteMessage = computed(() => {
  const target = pending.value
  if (!target) return ''
  const label = target.label.length > 24 ? `${target.label.slice(0, 24)}…` : target.label
  const kind = target.kind === 'post' ? '帖子' : '评论'
  return `确定删除${kind}「${label}」吗？删除后无法恢复。`
})

onMounted(load)

watch(tab, () => {
  page.value = 1
  keyword.value = ''
  void load()
})

async function load(): Promise<void> {
  loading.value = true
  try {
    if (tab.value === 'posts') {
      const result = await searchPosts({
        keyword: keyword.value.trim() || undefined,
        page: page.value,
        size: size.value,
        sort: 'new',
      })
      posts.value = result.list
      total.value = result.total
    } else {
      const result = await listAdminComments({
        keyword: keyword.value.trim() || undefined,
        page: page.value,
        size: size.value,
      })
      comments.value = result.list
      total.value = result.total
    }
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

function askDeletePost(post: PostListItem): void {
  pending.value = { kind: 'post', id: post.id, label: post.title }
  deleteOpen.value = true
}

function askDeleteComment(row: AdminCommentRow): void {
  pending.value = { kind: 'comment', id: row.id, label: row.content }
  deleteOpen.value = true
}

async function confirmDelete(): Promise<void> {
  const target = pending.value
  if (!target) return
  deleting.value = true
  try {
    if (target.kind === 'post') await deletePostAsAdmin(target.id)
    else await deleteCommentAsAdmin(target.id)
    deleteOpen.value = false
    toast('已删除', 'success')
    await load()
  } catch (err) {
    if (err instanceof ApiError && err.code === 40001) toast(err.message, 'error')
  } finally {
    deleting.value = false
  }
}
</script>

<template>
  <section class="admin-page">
    <header class="admin-page__head">
      <div>
        <h1 class="page-title">内容管理</h1>
        <p class="muted">按关键字定位内容，删除违规帖子或评论</p>
      </div>
    </header>

    <div class="admin-tools">
      <div class="admin-tabs" role="tablist" aria-label="内容类型">
        <button
          type="button"
          role="tab"
          class="admin-tabs__tab"
          :class="{ 'admin-tabs__tab--active': tab === 'posts' }"
          :aria-selected="tab === 'posts'"
          @click="tab = 'posts'"
        >
          帖子
        </button>
        <button
          type="button"
          role="tab"
          class="admin-tabs__tab"
          :class="{ 'admin-tabs__tab--active': tab === 'comments' }"
          :aria-selected="tab === 'comments'"
          @click="tab = 'comments'"
        >
          评论
        </button>
      </div>

      <form class="admin-tools__search" @submit.prevent="search">
        <input
          v-model="keyword"
          class="input"
          type="search"
          :placeholder="tab === 'posts' ? '搜索帖子标题或正文' : '搜索评论内容或帖子标题'"
        />
        <button type="submit" class="btn btn--primary">搜索</button>
      </form>
    </div>

    <p v-if="tab === 'comments'" class="alert alert--warning">
      接口缺口：docs/api-design.md 只定义了“删除违规评论”，没有“评论列表”。本页暂时调用
      <code>GET /api/admin/comments</code>（已在 src/api/admin.ts 标注），需 A 补齐接口后替换。
    </p>

    <div class="admin-page__panel card">
      <LoadingBlock v-if="loading && total === 0" :rows="5" />

      <template v-else-if="tab === 'posts'">
        <EmptyState v-if="!posts.length" :title="emptyTitle" description="换个关键字再试试" />
        <table v-else class="table">
          <thead>
            <tr>
              <th>标题</th>
              <th>作者</th>
              <th>分区</th>
              <th>评论</th>
              <th>发布时间</th>
              <th>操作</th>
            </tr>
          </thead>
          <tbody>
            <tr v-for="post in posts" :key="post.id">
              <td class="admin-page__title">
                <RouterLink :to="{ name: 'post-detail', params: { id: post.id } }">
                  {{ post.title }}
                </RouterLink>
              </td>
              <td>{{ post.author.nickname }}</td>
              <td class="muted">{{ post.sectionName || '—' }}</td>
              <td>{{ post.commentCount }}</td>
              <td class="muted">{{ formatTime(post.createdAt) }}</td>
              <td>
                <button type="button" class="link-btn link-btn--danger" @click="askDeletePost(post)">
                  删除
                </button>
              </td>
            </tr>
          </tbody>
        </table>
      </template>

      <template v-else>
        <EmptyState v-if="!comments.length" :title="emptyTitle" description="换个关键字再试试" />
        <table v-else class="table">
          <thead>
            <tr>
              <th>评论内容</th>
              <th>作者</th>
              <th>所属帖子</th>
              <th>时间</th>
              <th>操作</th>
            </tr>
          </thead>
          <tbody>
            <tr v-for="row in comments" :key="row.id">
              <td class="admin-page__content">{{ row.content }}</td>
              <td>{{ row.author.nickname }}</td>
              <td class="muted">{{ row.postTitle }}</td>
              <td class="muted">{{ formatTime(row.createdAt) }}</td>
              <td>
                <button type="button" class="link-btn link-btn--danger" @click="askDeleteComment(row)">
                  删除
                </button>
              </td>
            </tr>
          </tbody>
        </table>
      </template>
    </div>

    <AppPager
      v-if="total > size"
      :page="page"
      :size="size"
      :total="total"
      @update:page="changePage"
      @update:size="changeSize"
    />

    <ConfirmDialog
      v-model:open="deleteOpen"
      title="删除内容"
      :message="deleteMessage"
      confirm-text="删除"
      danger
      :loading="deleting"
      @confirm="confirmDelete"
    />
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

.admin-page__title {
  max-width: 320px;
}

.admin-page__content {
  max-width: 360px;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.admin-tools {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  justify-content: space-between;
  gap: var(--sp-3);
}

.admin-tabs {
  display: inline-flex;
  padding: 2px;
  border: 1px solid var(--c-border);
  border-radius: var(--r-md);
  background: var(--c-surface);
}

.admin-tabs__tab {
  padding: var(--sp-1) var(--sp-4);
  border: 0;
  border-radius: var(--r-sm);
  background: transparent;
  color: var(--c-text-2);
  font-size: var(--fs-sm);
}

.admin-tabs__tab--active {
  background: var(--c-primary);
  color: #fff;
}

.admin-tools__search {
  display: flex;
  gap: var(--sp-2);
  width: min(100%, 360px);
}
</style>
