<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { searchPosts } from '@/api/search'
import { getSections } from '@/api/section'
import { getHotTags } from '@/api/tag'
import type { PostListItem, PostSort, SectionInfo, TagBrief } from '@/api/types'
import PostCard from '@/components/PostCard.vue'
import AppPager from '@/components/AppPager.vue'
import EmptyState from '@/components/EmptyState.vue'
import LoadingBlock from '@/components/LoadingBlock.vue'

/**
 * 检索结果页（模块③，成员 D）：关键字 / 标签 / 分区 / 排序，全部走 GET /api/search。
 * 筛选状态同步到 URL query，检索页可分享、可前进后退（导航栏搜索框即跳本页）。
 */
const route = useRoute()
const router = useRouter()

const sections = ref<SectionInfo[]>([])
const hotTags = ref<TagBrief[]>([])
const posts = ref<PostListItem[]>([])
const total = ref(0)
const loading = ref(true)

const keywordInput = ref('')

const routeKeyword = computed(() => String(route.query.keyword ?? ''))
const routeSectionId = computed(() => Number(route.query.sectionId ?? 0))
const routeTagId = computed(() => Number(route.query.tagId ?? 0))
const routeSort = computed<PostSort>(
  () => (route.query.sort === 'hot' ? 'hot' : 'new'),
)
const routePage = computed(() => Math.max(1, Number(route.query.page ?? 1)))

const hasFilter = computed(
  () => Boolean(routeKeyword.value) || routeSectionId.value > 0 || routeTagId.value > 0,
)

function buildQuery(overrides: Record<string, unknown> = {}): Record<string, string | number> {
  const merged = {
    keyword: routeKeyword.value,
    sectionId: routeSectionId.value || undefined,
    tagId: routeTagId.value || undefined,
    sort: routeSort.value,
    page: routePage.value,
    ...overrides,
  }
  const query: Record<string, string | number> = {}
  if (merged.keyword) query.keyword = merged.keyword
  if (merged.sectionId) query.sectionId = merged.sectionId
  if (merged.tagId) query.tagId = merged.tagId
  if (merged.sort !== 'new') query.sort = merged.sort
  if (Number(merged.page) > 1) query.page = merged.page
  return query
}

function applyFilters(overrides: Record<string, unknown> = {}): void {
  void router.replace({ name: 'search', query: buildQuery(overrides) })
}

function submitKeyword(): void {
  const value = keywordInput.value.trim()
  applyFilters({ keyword: value, page: 1 })
}

function clearFilters(): void {
  keywordInput.value = ''
  void router.replace({ name: 'search' })
}

async function load(): Promise<void> {
  loading.value = true
  try {
    const result = await searchPosts({
      keyword: routeKeyword.value || undefined,
      sectionId: routeSectionId.value || undefined,
      tagId: routeTagId.value || undefined,
      sort: routeSort.value,
      page: routePage.value,
      size: 20,
    })
    posts.value = result.list
    total.value = result.total
  } finally {
    loading.value = false
  }
}

watch(
  () => route.fullPath,
  () => {
    keywordInput.value = routeKeyword.value
    void load()
  },
  { immediate: true },
)

void (async () => {
  try {
    const [sectionList, tagList] = await Promise.all([getSections(), getHotTags()])
    sections.value = sectionList
    hotTags.value = tagList
  } catch {
    /* 筛选项加载失败不阻塞检索 */
  }
})()
</script>

<template>
  <div class="search-page stack">
    <header class="search-page__head card">
      <h1 class="page-title">检索帖子</h1>
      <form class="row search-page__bar" @submit.prevent="submitKeyword">
        <input
          v-model="keywordInput"
          class="input"
          type="search"
          placeholder="关键字，匹配标题与正文"
          aria-label="关键字"
        />
        <select
          class="select search-page__filter"
          :value="routeSectionId || ''"
          aria-label="按分区过滤"
          @change="applyFilters({ sectionId: Number(($event.target as HTMLSelectElement).value) || undefined, page: 1 })"
        >
          <option value="">全部分区</option>
          <option v-for="section in sections" :key="section.id" :value="section.id">
            {{ section.name }}
          </option>
        </select>
        <select
          class="select search-page__filter"
          :value="routeTagId || ''"
          aria-label="按标签过滤"
          @change="applyFilters({ tagId: Number(($event.target as HTMLSelectElement).value) || undefined, page: 1 })"
        >
          <option value="">全部标签</option>
          <option v-for="tag in hotTags" :key="tag.id" :value="tag.id">{{ tag.name }}</option>
        </select>
        <select
          class="select search-page__filter"
          :value="routeSort"
          aria-label="排序方式"
          @change="applyFilters({ sort: ($event.target as HTMLSelectElement).value, page: 1 })"
        >
          <option value="new">最新</option>
          <option value="hot">最热</option>
        </select>
        <button type="submit" class="btn btn--primary">检索</button>
      </form>
      <p class="muted search-page__summary">
        <template v-if="hasFilter">
          「{{ routeKeyword || '（无关键字）' }}」共 {{ total }} 条结果
          <button type="button" class="link-btn" @click="clearFilters">清空条件</button>
        </template>
        <template v-else>当前展示全部帖子（按{{ routeSort === 'hot' ? '最热' : '最新' }}排序）</template>
      </p>
    </header>

    <LoadingBlock v-if="loading" :rows="6" />

    <div v-else-if="posts.length" class="stack">
      <PostCard v-for="post in posts" :key="post.id" :post="post" show-section />
      <AppPager
        :page="routePage"
        :size="20"
        :total="total"
        @update:page="applyFilters({ page: $event })"
      />
    </div>

    <EmptyState v-else title="没有匹配的帖子" description="换个关键字，或放宽分区 / 标签条件" />
  </div>
</template>

<style scoped>
.search-page__head {
  padding: var(--sp-5) var(--sp-6);
}

.search-page__bar {
  flex-wrap: wrap;
  margin-top: var(--sp-4);
}

.search-page__filter {
  width: auto;
  min-width: 110px;
}

.search-page__summary {
  margin-top: var(--sp-3);
}

@media (max-width: 640px) {
  .search-page__head {
    padding: var(--sp-4);
  }

  .search-page__filter {
    flex: 1;
  }
}
</style>
