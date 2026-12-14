<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import type { PostDetail } from '@/api/types'
import { deleteOwnPost, getPost } from '@/api/post'
import { ApiError } from '@/api/request'
import { useUserStore } from '@/stores/user'
import { formatTime } from '@/utils/format'
import { toast } from '@/utils/toast'
import CommentSection from '@/components/CommentSection.vue'
import ConfirmDialog from '@/components/ConfirmDialog.vue'
import EmptyState from '@/components/EmptyState.vue'
import LoadingBlock from '@/components/LoadingBlock.vue'

/**
 * 帖子详情页：正文与作者操作（编辑/删除自己的帖）归成员 D（模块②）；
 * 评论区由 B 的 CommentSection 提供。
 */
const route = useRoute()
const router = useRouter()
const userStore = useUserStore()

const postId = computed(() => Number(route.params.id))
const post = ref<PostDetail | null>(null)
const loading = ref(false)
const notFound = ref(false)
const commentCount = ref(0)
const deleteOpen = ref(false)
const deleting = ref(false)

const isAuthor = computed(
  () => Boolean(userStore.user && post.value && post.value.author.id === userStore.user.id),
)

async function load(): Promise<void> {
  loading.value = true
  notFound.value = false
  post.value = null
  try {
    const detail = await getPost(postId.value)
    post.value = detail
    commentCount.value = detail.commentCount
  } catch (error) {
    if (error instanceof ApiError && error.code === 40401) notFound.value = true
  } finally {
    loading.value = false
  }
}

async function confirmDelete(): Promise<void> {
  if (!post.value || deleting.value) return
  deleting.value = true
  try {
    await deleteOwnPost(post.value.id)
    toast('帖子已删除', 'success')
    void router.replace({ name: 'home' })
  } catch {
    /* 40301 等已由 request.ts 统一提示 */
  } finally {
    deleting.value = false
    deleteOpen.value = false
  }
}

watch(
  postId,
  () => {
    if (Number.isFinite(postId.value)) void load()
  },
  { immediate: true },
)
</script>

<template>
  <div class="post-detail">
    <LoadingBlock v-if="loading" :rows="6" />

    <EmptyState
      v-else-if="notFound"
      title="帖子不存在或已被删除"
      description="可能被作者或管理员删除"
    >
      <RouterLink class="btn btn--primary btn--sm" :to="{ name: 'home' }">返回首页</RouterLink>
    </EmptyState>

    <template v-else-if="post">
      <article class="post-detail__body card">
        <header class="post-detail__head">
          <h1 class="post-detail__title">{{ post.title }}</h1>
          <p class="post-detail__meta">
            <span class="post-detail__author">{{ post.author.nickname }}</span>
            <span class="post-detail__dot">·</span>
            <span>{{ formatTime(post.createdAt) }}</span>
            <span class="post-detail__dot">·</span>
            <span>{{ post.viewCount }} 次浏览</span>
            <span class="post-detail__dot">·</span>
            <span>{{ commentCount }} 条评论</span>
            <RouterLink
              v-if="post.sectionName"
              class="post-detail__section"
              :to="{ name: 'section', params: { id: post.sectionId } }"
            >
              {{ post.sectionName }}
            </RouterLink>
          </p>
          <ul v-if="post.tags.length" class="post-detail__tags">
            <li v-for="tag in post.tags" :key="tag.id">
              <RouterLink class="tag" :to="{ name: 'tag', params: { id: tag.id } }">
                {{ tag.name }}
              </RouterLink>
            </li>
          </ul>
        </header>

        <div class="post-detail__content">{{ post.content }}</div>

        <footer v-if="isAuthor" class="row post-detail__author-actions">
          <RouterLink
            class="btn btn--sm"
            :to="{ name: 'editor', params: { id: post.id } }"
          >
            编辑
          </RouterLink>
          <button type="button" class="btn btn--sm btn--danger" @click="deleteOpen = true">
            删除
          </button>
          <span class="muted">仅你本人可见此操作</span>
        </footer>
      </article>

      <ConfirmDialog
        v-model:open="deleteOpen"
        title="删除帖子"
        message="删除后帖子与全部楼层将不可恢复，确认删除？"
        confirm-text="删除"
        danger
        :loading="deleting"
        @confirm="confirmDelete"
      />

      <CommentSection :post-id="post.id" @count-change="commentCount = $event" />
    </template>
  </div>
</template>

<style scoped>
.post-detail {
  display: flex;
  flex-direction: column;
  gap: var(--sp-4);
}

.post-detail__body {
  padding: var(--sp-6);
}

.post-detail__title {
  font-size: var(--fs-xl);
  font-weight: 800;
  line-height: 1.4;
}

.post-detail__meta {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: var(--sp-2);
  margin-top: var(--sp-3);
  color: var(--c-text-3);
  font-size: var(--fs-xs);
}

.post-detail__author {
  color: var(--c-text-2);
  font-weight: 600;
}

.post-detail__dot {
  color: var(--c-border-strong);
}

.post-detail__section {
  padding: 1px 8px;
  border-radius: var(--r-full);
  background: var(--c-surface-soft);
  color: var(--c-text-2);
}

.post-detail__tags {
  display: flex;
  flex-wrap: wrap;
  gap: var(--sp-2);
  margin-top: var(--sp-3);
}

.post-detail__content {
  margin-top: var(--sp-5);
  padding-top: var(--sp-5);
  border-top: 1px solid var(--c-border);
  font-size: var(--fs-base);
  line-height: 1.85;
  overflow-wrap: anywhere;
  white-space: pre-wrap;
}

.post-detail__author-actions {
  margin-top: var(--sp-5);
  padding-top: var(--sp-4);
  border-top: 1px dashed var(--c-border);
}

@media (max-width: 640px) {
  .post-detail__body {
    padding: var(--sp-4);
  }

  .post-detail__title {
    font-size: var(--fs-lg);
  }
}
</style>
