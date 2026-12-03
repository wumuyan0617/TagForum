<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { useRoute } from 'vue-router'
import type { PostDetail } from '@/api/types'
import { getPost } from '@/api/post'
import { ApiError } from '@/api/request'
import { formatTime } from '@/utils/format'
import CommentSection from '@/components/CommentSection.vue'
import EmptyState from '@/components/EmptyState.vue'
import LoadingBlock from '@/components/LoadingBlock.vue'

/** 帖子详情的“最小集成页”：正文渲染归 D，B 只在这里挂评论区 */
const route = useRoute()

const postId = computed(() => Number(route.params.id))
const post = ref<PostDetail | null>(null)
const loading = ref(false)
const notFound = ref(false)
const commentCount = ref(0)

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
      </article>

      <p class="alert alert--info post-detail__note">
        正文与标签渲染由 D 负责（模块②）；本页只保留评论区集成示例，D 替换正文区域时保留
        <code>&lt;CommentSection :post-id="post.id" /&gt;</code> 即可。
      </p>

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

.post-detail__note {
  font-size: var(--fs-xs);
}

.post-detail__note code {
  padding: 1px 4px;
  border-radius: var(--r-sm);
  background: rgba(37, 99, 235, 0.08);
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
