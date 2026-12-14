<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { getSections } from '@/api/section'
import { getHotTags } from '@/api/tag'
import { searchPosts } from '@/api/search'
import type { PostListItem, SectionInfo, TagBrief } from '@/api/types'
import PostCard from '@/components/PostCard.vue'
import EmptyState from '@/components/EmptyState.vue'
import LoadingBlock from '@/components/LoadingBlock.vue'

/**
 * 首页（模块②，成员 D）：分区卡片 + 热门标签 + 最新帖子流。
 */
const sections = ref<SectionInfo[]>([])
const hotTags = ref<TagBrief[]>([])
const latestPosts = ref<PostListItem[]>([])
const loading = ref(true)

onMounted(async () => {
  try {
    const [sectionList, tagList, postPage] = await Promise.all([
      getSections(),
      getHotTags(),
      searchPosts({ sort: 'new', page: 1, size: 8 }),
    ])
    sections.value = sectionList
    hotTags.value = tagList
    latestPosts.value = postPage.list
  } finally {
    loading.value = false
  }
})
</script>

<template>
  <div class="home stack">
    <LoadingBlock v-if="loading" :rows="8" />

    <template v-else>
      <section class="home__hero card">
        <h1 class="page-title">TagForum 标签论坛</h1>
        <p class="muted">按分区找到你的圈子，用标签沉淀同一话题的讨论。</p>
      </section>

      <section>
        <h2 class="section-title">分区</h2>
        <ul v-if="sections.length" class="home__sections">
          <li v-for="section in sections" :key="section.id">
            <RouterLink class="home__section card" :to="{ name: 'section', params: { id: section.id } }">
              <span class="home__section-name">{{ section.name }}</span>
              <span class="home__section-desc muted">{{ section.description || '暂无简介' }}</span>
              <span class="home__section-count">{{ section.postCount }} 帖</span>
            </RouterLink>
          </li>
        </ul>
        <EmptyState v-else title="还没有分区" description="等待管理员创建第一个分区" />
      </section>

      <section v-if="hotTags.length">
        <h2 class="section-title">热门标签</h2>
        <ul class="home__tags">
          <li v-for="tag in hotTags" :key="tag.id">
            <RouterLink class="tag home__tag" :to="{ name: 'tag', params: { id: tag.id } }">
              {{ tag.name }}
              <span v-if="tag.postCount" class="home__tag-count">{{ tag.postCount }}</span>
            </RouterLink>
          </li>
        </ul>
      </section>

      <section>
        <div class="row home__feed-head">
          <h2 class="section-title">最新帖子</h2>
          <span class="spacer" />
          <RouterLink class="link-btn" :to="{ name: 'search' }">去检索 →</RouterLink>
        </div>
        <div v-if="latestPosts.length" class="home__posts stack">
          <PostCard v-for="post in latestPosts" :key="post.id" :post="post" show-section />
        </div>
        <EmptyState v-else title="还没有帖子">
          <RouterLink class="btn btn--primary btn--sm" :to="{ name: 'editor' }">发第一帖</RouterLink>
        </EmptyState>
      </section>
    </template>
  </div>
</template>

<style scoped>
.home__hero {
  padding: var(--sp-6);
}

.home__hero .muted {
  margin-top: var(--sp-1);
}

.home__sections {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(220px, 1fr));
  gap: var(--sp-3);
  margin-top: var(--sp-3);
}

.home__section {
  display: flex;
  flex-direction: column;
  gap: var(--sp-2);
  height: 100%;
  padding: var(--sp-4);
  color: var(--c-text-1);
  transition: border-color var(--transition), box-shadow var(--transition), transform var(--transition);
}

.home__section:hover {
  border-color: var(--c-primary);
  box-shadow: var(--shadow-md);
  transform: translateY(-1px);
  color: var(--c-text-1);
}

.home__section-name {
  font-size: var(--fs-base);
  font-weight: 700;
}

.home__section-desc {
  display: -webkit-box;
  overflow: hidden;
  -webkit-box-orient: vertical;
  -webkit-line-clamp: 2;
  min-height: calc(2 * 1.6em);
  font-size: var(--fs-xs);
}

.home__section-count {
  color: var(--c-primary);
  font-size: var(--fs-xs);
  font-weight: 600;
}

.home__tags {
  display: flex;
  flex-wrap: wrap;
  gap: var(--sp-2);
  margin-top: var(--sp-3);
}

.home__tag {
  color: var(--c-primary);
}

.home__tag:hover {
  color: var(--c-primary-dark);
}

.home__tag-count {
  color: var(--c-text-3);
  font-size: 10px;
}

.home__feed-head {
  margin-bottom: var(--sp-1);
}

.home__posts {
  margin-top: var(--sp-3);
}
</style>
