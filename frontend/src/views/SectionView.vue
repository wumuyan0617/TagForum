<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { getSections, getSectionPosts } from '@/api/section'
import type { PostListItem, PostSort, SectionInfo } from '@/api/types'
import { useUserStore } from '@/stores/user'
import PostCard from '@/components/PostCard.vue'
import AppPager from '@/components/AppPager.vue'
import EmptyState from '@/components/EmptyState.vue'
import LoadingBlock from '@/components/LoadingBlock.vue'

/**
 * 分区帖子列表（模块②，成员 D）：最新 / 最热排序 + 分页。
 */
const route = useRoute()
const router = useRouter()
const userStore = useUserStore()

const sectionId = computed(() => Number(route.params.id))
const section = ref<SectionInfo | null>(null)
const posts = ref<PostListItem[]>([])
const total = ref(0)
const page = ref(1)
const size = ref(20)
const sort = ref<PostSort>('new')
const loading = ref(true)

async function loadPosts(): Promise<void> {
  loading.value = true
  try {
    const result = await getSectionPosts(sectionId.value, {
      sort: sort.value,
      page: page.value,
      size: size.value,
    })
    posts.value = result.list
    total.value = result.total
  } finally {
    loading.value = false
  }
}

async function loadSection(): Promise<void> {
  try {
    const list = await getSections()
    section.value = list.find((item) => item.id === sectionId.value) ?? null
  } catch {
    section.value = null
  }
}

watch(
  sectionId,
  (id) => {
    if (!Number.isFinite(id)) return
    page.value = 1
    void loadSection()
    void loadPosts()
  },
  { immediate: true },
)

watch([page, size], () => void loadPosts())

function changeSort(next: PostSort): void {
  if (sort.value === next) return
  sort.value = next
  page.value = 1
  void loadPosts()
}

function goEditor(): void {
  if (!userStore.isLoggedIn) {
    void router.push({ name: 'login', query: { redirect: route.fullPath } })
    return
  }
  void router.push({ name: 'editor', query: { sectionId: sectionId.value } })
}
</script>

<template>
  <div class="section-page stack">
    <header class="section-page__head card">
      <div class="row">
        <div>
          <h1 class="page-title">{{ section?.name ?? '分区' }}</h1>
          <p class="muted">{{ section?.description || '本分区暂无简介' }}</p>
        </div>
        <span class="spacer" />
        <button type="button" class="btn btn--primary" @click="goEditor">发帖</button>
      </div>
      <p v-if="userStore.isMuted" class="alert alert--warning section-page__muted">
        你的账号处于禁言中，暂时无法发帖。
      </p>
    </header>

    <nav class="row section-page__sort" aria-label="排序方式">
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
      <PostCard v-for="post in posts" :key="post.id" :post="post" />
      <AppPager v-model:page="page" v-model:size="size" :total="total" />
    </div>

    <EmptyState v-else title="本分区还没有帖子">
      <button type="button" class="btn btn--primary btn--sm" @click="goEditor">发第一帖</button>
    </EmptyState>
  </div>
</template>

<style scoped>
.section-page__head {
  padding: var(--sp-5) var(--sp-6);
}

.section-page__muted {
  margin-top: var(--sp-3);
}

.section-page__sort {
  gap: var(--sp-4);
  font-size: var(--fs-sm);
}
</style>
