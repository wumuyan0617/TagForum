<script setup lang="ts">
import { ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import type { CommentItemData, ReplyItem, ReplyPayload } from '@/api/types'
import {
  createComment,
  deleteComment,
  getComments,
  replyToComment,
  toggleCommentLike,
} from '@/api/comment'
import { ApiError } from '@/api/request'
import { useUserStore } from '@/stores/user'
import { toast } from '@/utils/toast'
import AppPager from './AppPager.vue'
import CommentList from './CommentList.vue'
import ConfirmDialog from './ConfirmDialog.vue'
import type { ReplyTarget } from './comment-types'

/**
 * 评论区容器（模块④）：详情页只要给一个 postId，其余交互都在这里。
 * 这样 PostDetail 页面归 D、评论区归 B，互不改同一个文件。
 */
const props = defineProps<{ postId: number }>()

const emit = defineEmits<{ 'count-change': [count: number] }>()

const route = useRoute()
const router = useRouter()
const userStore = useUserStore()

const comments = ref<CommentItemData[]>([])
const loading = ref(false)
const total = ref(0)
const rootTotal = ref(0)
const page = ref(1)
const size = ref(10)

const content = ref('')
const submitting = ref(false)

const replyTarget = ref<ReplyTarget | null>(null)
const replyContent = ref('')
const replySubmitting = ref(false)

const deleteTarget = ref<CommentItemData | ReplyItem | null>(null)
const deleteOpen = ref(false)
const deleting = ref(false)

const highlightId = ref<number | null>(null)

// 快速切页或切换帖子时，只接收最后发出的请求。
let loadId = 0
async function load(): Promise<void> {
  const id = ++loadId
  loading.value = true
  try {
    let result = await getComments(props.postId, { page: page.value, size: size.value })
    if (id !== loadId) return
    // 删除末页最后一层时回到有效页。删除楼中楼不会影响页数。
    const lastPage = Math.max(1, Math.ceil(result.rootTotal / result.size))
    if (result.page > lastPage) {
      result = await getComments(props.postId, { page: lastPage, size: size.value })
      if (id !== loadId) return
    }
    rootTotal.value = result.rootTotal
    comments.value = result.list
    total.value = result.total
    page.value = result.page
    emit('count-change', result.total)
  } catch (error) {
    if (id === loadId && error instanceof ApiError && error.code === 40401) {
      comments.value = []
      total.value = 0
      rootTotal.value = 0
    }
  } finally {
    if (id === loadId) loading.value = false
  }
}

watch(
  () => props.postId,
  () => {
    page.value = 1
    replyTarget.value = null
    void load()
  },
  { immediate: true },
)

function goLogin(): void {
  router.push({ name: 'login', query: { redirect: route.fullPath } })
}

/** 业务错误里 40001 需要就地提示，其余（401/403/500）拦截器已统一提示 */
function reportError(error: unknown): void {
  if (error instanceof ApiError && error.code === 40001) toast(error.message, 'error')
}

function flash(id: number): void {
  highlightId.value = id
  window.setTimeout(() => {
    highlightId.value = null
  }, 2000)
}

async function submit(): Promise<void> {
  if (!userStore.isLoggedIn) {
    goLogin()
    return
  }
  if (userStore.isMuted) {
    toast('账号禁言中，暂不能发表评论', 'error')
    return
  }
  const value = content.value.trim()
  if (!value) {
    toast('评论内容不能为空', 'error')
    return
  }
  if (value.length > 1000) {
    toast('评论最多 1000 字', 'error')
    return
  }

  submitting.value = true
  try {
    const created = await createComment(props.postId, { content: value })
    content.value = ''
    page.value = Math.ceil((rootTotal.value + 1) / size.value)
    await load()
    flash(created.id)
    toast('评论已发布', 'success')
  } catch (error) {
    reportError(error)
  } finally {
    submitting.value = false
  }
}

function startReply(payload: ReplyTarget): void {
  replyTarget.value = payload
  replyContent.value = ''
  flash(payload.target.id)
}

function cancelReply(): void {
  replyTarget.value = null
  replyContent.value = ''
}

async function submitReply(): Promise<void> {
  const target = replyTarget.value
  if (!target) return
  if (!userStore.isLoggedIn) {
    goLogin()
    return
  }
  if (userStore.isMuted) {
    toast('账号禁言中，暂不能回复', 'error')
    return
  }
  const value = replyContent.value.trim()
  if (!value) {
    toast('回复内容不能为空', 'error')
    return
  }
  if (value.length > 1000) {
    toast('回复最多 1000 字', 'error')
    return
  }

  replySubmitting.value = true
  try {
    const payload: ReplyPayload = { content: value }
    if (target.target.id !== target.floorId) {
      payload.replyToCommentId = target.target.id
    }
    const created = await replyToComment(target.floorId, payload)
    replyTarget.value = null
    replyContent.value = ''
    await load()
    flash(created.id)
    toast('回复成功', 'success')
  } catch (error) {
    reportError(error)
  } finally {
    replySubmitting.value = false
  }
}

async function toggleLike(comment: CommentItemData): Promise<void> {
  if (!userStore.isLoggedIn) {
    goLogin()
    return
  }
  try {
    const result = await toggleCommentLike(comment.id)
    comment.liked = result.liked
    comment.likeCount = result.likeCount
  } catch (error) {
    reportError(error)
  }
}

function askDelete(comment: CommentItemData | ReplyItem): void {
  deleteTarget.value = comment
  deleteOpen.value = true
}

async function confirmDelete(): Promise<void> {
  const target = deleteTarget.value
  if (!target) return
  deleting.value = true
  try {
    await deleteComment(target.id)
    deleteOpen.value = false
    deleteTarget.value = null
    await load()
    toast('评论已删除', 'success')
  } catch (error) {
    reportError(error)
  } finally {
    deleting.value = false
  }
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
</script>

<template>
  <section class="comments card">
    <header class="comments__head">
      <h2 class="comments__title">
        评论
        <span class="comments__count">{{ total }}</span>
      </h2>
    </header>

    <div v-if="!userStore.isLoggedIn" class="comments__gate">
      <p class="muted">登录后可以发表评论、回复和点赞。</p>
      <button type="button" class="btn btn--primary btn--sm" @click="goLogin">去登录</button>
    </div>

    <div v-else class="comments__editor">
      <div v-if="userStore.isMuted" class="alert alert--warning">
        账号处于禁言状态，解除后才能发表评论。
      </div>
      <template v-else>
        <textarea
          v-model="content"
          class="textarea comments__textarea"
          maxlength="1000"
          placeholder="说说你的看法…"
        />
        <div class="comments__editor-foot">
          <span class="muted">{{ content.length }}/1000</span>
          <button
            type="button"
            class="btn btn--primary"
            :disabled="submitting"
            @click="submit"
          >
            {{ submitting ? '发布中…' : '发表评论' }}
          </button>
        </div>
      </template>
    </div>

    <div v-if="replyTarget" class="comments__reply">
      <div class="comments__reply-head">
        <span>回复 <strong>{{ replyTarget.target.author.nickname }}</strong></span>
        <button type="button" class="link-btn" @click="cancelReply">取消</button>
      </div>
      <textarea
        v-model="replyContent"
        class="textarea comments__textarea"
        maxlength="1000"
        placeholder="写下你的回复…"
      />
      <div class="comments__editor-foot">
        <span class="muted">{{ replyContent.length }}/1000</span>
        <button
          type="button"
          class="btn btn--primary btn--sm"
          :disabled="replySubmitting"
          @click="submitReply"
        >
          {{ replySubmitting ? '发送中…' : '发送回复' }}
        </button>
      </div>
    </div>

    <CommentList
      :comments="comments"
      :loading="loading"
      :current-user-id="userStore.user?.id"
      :highlight-id="highlightId"
      @reply="startReply"
      @like="toggleLike"
      @delete="askDelete"
    />

    <div v-if="rootTotal > size" class="comments__pager">
      <AppPager
        :page="page"
        :size="size"
        :total="rootTotal"
        :page-sizes="[5, 10, 20]"
        @update:page="changePage"
        @update:size="changeSize"
      />
    </div>

    <ConfirmDialog
      v-model:open="deleteOpen"
      title="删除评论"
      message="删除后无法恢复，确定要删除这条评论吗？"
      confirm-text="删除"
      danger
      :loading="deleting"
      @confirm="confirmDelete"
    />
  </section>
</template>

<style scoped>
.comments {
  margin-top: var(--sp-5);
  padding-bottom: var(--sp-5);
}

.comments__head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: var(--sp-4) var(--sp-5) var(--sp-3);
  border-bottom: 1px solid var(--c-border);
}

.comments__title {
  display: flex;
  align-items: center;
  gap: var(--sp-2);
  font-size: var(--fs-base);
  font-weight: 700;
}

.comments__count {
  color: var(--c-text-3);
  font-size: var(--fs-sm);
  font-weight: 500;
}

.comments__gate {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  justify-content: space-between;
  gap: var(--sp-3);
  margin: var(--sp-4) var(--sp-5) 0;
  padding: var(--sp-3) var(--sp-4);
  border-radius: var(--r-md);
  background: var(--c-surface-soft);
}

.comments__editor,
.comments__reply {
  display: flex;
  flex-direction: column;
  gap: var(--sp-2);
  margin: var(--sp-4) var(--sp-5) 0;
}

.comments__reply {
  padding: var(--sp-3) var(--sp-4);
  border-radius: var(--r-md);
  background: var(--c-primary-soft);
}

.comments__reply-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  font-size: var(--fs-sm);
}

.comments__textarea {
  min-height: 84px;
}

.comments__editor-foot {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: var(--sp-3);
}

.comments__pager {
  padding: 0 var(--sp-5);
}

@media (max-width: 768px) {
  .comments__head,
  .comments__gate,
  .comments__editor,
  .comments__reply,
  .comments__pager {
    margin-right: 0;
    margin-left: 0;
    padding-right: var(--sp-4);
    padding-left: var(--sp-4);
  }
}
</style>
