<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { createPost, getPost, updatePost } from '@/api/post'
import { getSections } from '@/api/section'
import { ApiError } from '@/api/request'
import type { CreatePostPayload, SectionInfo, TagDraft } from '@/api/types'
import { useUserStore } from '@/stores/user'
import { toast } from '@/utils/toast'
import TagSelector from '@/components/TagSelector.vue'
import LoadingBlock from '@/components/LoadingBlock.vue'

/**
 * 发帖 / 编辑页（模块②，成员 D）。路由 /editor/:id?，带 id 即编辑自己的帖。
 * 标签选择复用 B 的 TagSelector；提交拆成 tagIds（已有）+ newTags（新建）。
 */
const route = useRoute()
const router = useRouter()
const userStore = useUserStore()

const postId = computed(() => (route.params.id ? Number(route.params.id) : null))
const isEdit = computed(() => postId.value !== null)

const sections = ref<SectionInfo[]>([])
const sectionId = ref<number>(Number(route.query.sectionId) || 0)
const title = ref('')
const content = ref('')
const tags = ref<TagDraft[]>([])
const loading = ref(true)
const submitting = ref(false)
const errors = ref<{ title?: string; content?: string; tags?: string; section?: string }>({})

const TITLE_MAX = 100
const CONTENT_MAX = 20000

function validate(): boolean {
  const next: typeof errors.value = {}
  if (!sectionId.value) next.section = '请选择分区'
  if (!title.value.trim()) next.title = '标题不能为空'
  else if (title.value.trim().length > TITLE_MAX) next.title = `标题最多 ${TITLE_MAX} 个字符`
  if (!content.value.trim()) next.content = '正文不能为空'
  if (tags.value.length < 1) next.tags = '至少选择或新建 1 个标签'
  else if (tags.value.length > 3) next.tags = '最多 3 个标签'
  errors.value = next
  return Object.keys(next).length === 0
}

async function load(): Promise<void> {
  loading.value = true
  try {
    sections.value = await getSections()
    if (postId.value !== null) {
      const post = await getPost(postId.value)
      if (userStore.user && post.author.id !== userStore.user.id) {
        toast('只能编辑自己发的帖子', 'error')
        void router.replace({ name: 'post-detail', params: { id: post.id } })
        return
      }
      sectionId.value = post.sectionId
      title.value = post.title
      content.value = post.content
      tags.value = post.tags.map((tag) => ({ id: tag.id, name: tag.name }))
    }
  } catch (error) {
    if (error instanceof ApiError && error.code === 40401) {
      toast('帖子不存在或已被删除', 'error')
      void router.replace({ name: 'home' })
    }
  } finally {
    loading.value = false
  }
}

async function submit(): Promise<void> {
  if (submitting.value || !validate()) return
  const payload: CreatePostPayload = {
    sectionId: sectionId.value,
    title: title.value.trim(),
    content: content.value,
    tagIds: tags.value.filter((tag) => tag.id).map((tag) => tag.id as number),
    newTags: tags.value.filter((tag) => !tag.id).map((tag) => tag.name),
  }
  submitting.value = true
  try {
    if (postId.value !== null) {
      const updated = await updatePost(postId.value, payload)
      toast('帖子已更新', 'success')
      void router.replace({ name: 'post-detail', params: { id: updated.id } })
    } else {
      const created = await createPost(payload)
      toast('发布成功', 'success')
      void router.replace({ name: 'post-detail', params: { id: created.id } })
    }
  } catch {
    // 40302 禁言等已由 request.ts 统一提示
  } finally {
    submitting.value = false
  }
}

function cancel(): void {
  if (postId.value !== null) {
    void router.push({ name: 'post-detail', params: { id: postId.value } })
  } else {
    void router.back()
  }
}

onMounted(load)
</script>

<template>
  <div class="editor">
    <LoadingBlock v-if="loading" :rows="6" />

    <form v-else class="editor__form card stack" @submit.prevent="submit">
      <header class="row">
        <h1 class="page-title">{{ isEdit ? '编辑帖子' : '发布新帖' }}</h1>
        <span class="spacer" />
        <span class="muted">标题 {{ title.length }}/{{ TITLE_MAX }} · 一帖 1~3 个标签</span>
      </header>

      <p v-if="userStore.isMuted" class="alert alert--warning">
        账号处于禁言中，发帖会被服务端拒绝（40302），请先联系管理员。
      </p>

      <div class="field">
        <label class="field__label" for="editor-section">分区</label>
        <select id="editor-section" v-model.number="sectionId" class="select">
          <option :value="0" disabled>请选择分区</option>
          <option v-for="section in sections" :key="section.id" :value="section.id">
            {{ section.name }}
          </option>
        </select>
        <span v-if="errors.section" class="field__error">{{ errors.section }}</span>
      </div>

      <div class="field">
        <label class="field__label" for="editor-title">标题</label>
        <input
          id="editor-title"
          v-model="title"
          class="input"
          type="text"
          maxlength="120"
          placeholder="一句话说清帖子主题"
        />
        <span v-if="errors.title" class="field__error">{{ errors.title }}</span>
      </div>

      <div class="field">
        <label class="field__label" for="editor-content">正文</label>
        <textarea
          id="editor-content"
          v-model="content"
          class="textarea editor__textarea"
          :maxlength="CONTENT_MAX"
          placeholder="支持换行纯文本；富媒体不在本期范围"
        ></textarea>
        <span v-if="errors.content" class="field__error">{{ errors.content }}</span>
      </div>

      <div class="field">
        <span class="field__label">标签</span>
        <TagSelector v-model="tags" :max="3" />
        <span v-if="errors.tags" class="field__error">{{ errors.tags }}</span>
      </div>

      <footer class="row editor__actions">
        <button type="button" class="btn" :disabled="submitting" @click="cancel">取消</button>
        <span class="spacer" />
        <button type="submit" class="btn btn--primary" :disabled="submitting">
          {{ submitting ? (isEdit ? '保存中…' : '发布中…') : isEdit ? '保存修改' : '发布帖子' }}
        </button>
      </footer>
    </form>
  </div>
</template>

<style scoped>
.editor__form {
  padding: var(--sp-6);
}

.editor__textarea {
  min-height: 260px;
}

.editor__actions {
  padding-top: var(--sp-2);
}

@media (max-width: 640px) {
  .editor__form {
    padding: var(--sp-4);
  }
}
</style>
