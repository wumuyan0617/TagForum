<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { useRoute } from 'vue-router'
import { getTagPosts } from '@/api/tag'
import type { PostListItem, PostSort } from '@/api/types'
import PostCard from '@/components/PostCard.vue'
import AppPager from '@/components/AppPager.vue'
import EmptyState from '@/components/EmptyState.vue'
import LoadingBlock from '@/components/LoadingBlock.vue'

/**
 * 标签聚合页（模块③，成员 D）：同一标签下的帖子，跨分区展示。
 * 契约没有 GET /api/tags/{id}，标签名从热门标签或结果帖的 tags 里反查，查不到显示 #id。
 */
const route = useRoute()

const tagId = computed(() => Number(route.params.id))
const posts = ref<PostListItem[]>([])
const total = ref(0)
const page = ref(1)
const sort = ref<PostSort>('new')
const loading = ref(true)
const tagName = ref('')

const resolvedName = computed(() => tagName.value || `标签 #${tagId.value}`)

async function loadPosts(): Promise<void> {
  loading.value = true
  try {
    const result = await getTagPosts(tagId.value, { sort: sort.value, page: page.value, size: 20 })
    posts.value = result.list
    total.value = result.total
    if (!tagName.value) {
      const hit = result.list.flatMap((post) => post.tags).find((tag) => tag.id === tagId.value)
      if (hit) tagName.value = hit.name
    }
  } finally {
    loading.value = false
  }
}

watch(tagId, () => {
  tagName.value = ''
  page.value = 1
  sort.value = 'new'
})

watch([tagId, page, sort], () => void loadPosts(), { immediate: true })

function changeSort(next: PostSort): void {
  if (sort.value === next) return
  sort.value = next
  page.value = 1
}
</script>

<template>
  <div class="tag-page stack">
    <header class="tag-page__head card">
      <div class="row">
        <h1 class="page-title">
          <span class="tag tag--muted tag-page__name">#{{ resolvedName }}</span>
        </h1>
        <span class="spacer" />
        <span class="muted">共 {{ total }} 帖 · 跨分区聚合</span>
      </div>
    </header>

    <nav class="row tag-page__sort" aria-label="排序方式">
      <button
        type="button"
        class="link-btn"
        :class="{ 'link-btn--active': sort === 'new' }"
        @click="changeSort('new')"
      >
        最新
      </button>
      <button
        type="button"
        class="link-btn"
        :class="{ 'link-btn--active': sort === 'hot' }"
        @click="changeSort('hot')"
      >
        最热
      </button>
    </nav>

    <LoadingBlock v-if="loading" :rows="6" />

    <div v-else-if="posts.length" class="stack">
      <PostCard v-for="post in posts" :key="post.id" :post="post" show-section />
      <AppPager v-model:page="page" :size="20" :total="total" />
    </div>

    <EmptyState v-else title="该标签下还没有帖子" description="去发帖时把这个标签用起来" />
  </div>
</template>

<style scoped>
.tag-page__head {
  padding: var(--sp-5) var(--sp-6);
}

.tag-page__name {
  font-size: var(--fs-base);
  padding: var(--sp-1) var(--sp-3);
}

.tag-page__sort {
  gap: var(--sp-4);
  font-size: var(--fs-sm);
}
</style>
