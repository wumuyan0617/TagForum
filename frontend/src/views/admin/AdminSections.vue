<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import type { SectionInfo } from '@/api/types'
import {
  createSection,
  deleteSection,
  updateSection,
} from '@/api/admin'
import { getSections } from '@/api/section'
import { ApiError } from '@/api/request'
import { toast } from '@/utils/toast'
import AppDialog from '@/components/AppDialog.vue'
import ConfirmDialog from '@/components/ConfirmDialog.vue'
import EmptyState from '@/components/EmptyState.vue'
import LoadingBlock from '@/components/LoadingBlock.vue'

const sections = ref<SectionInfo[]>([])
const loading = ref(false)
const error = ref('')

const dialogOpen = ref(false)
const editingId = ref<number | null>(null)
const form = reactive({ name: '', description: '', sortOrder: 0 })
const formError = ref('')
const saving = ref(false)

const deleteOpen = ref(false)
const deleteTarget = ref<SectionInfo | null>(null)
const deleting = ref(false)

const dialogTitle = computed(() => (editingId.value === null ? '新建分区' : '编辑分区'))
const deleteMessage = computed(() => {
  const target = deleteTarget.value
  if (!target) return ''
  return `确定删除分区「${target.name}」吗？该分区下的 ${target.postCount} 篇帖子也会一并删除，且无法恢复。`
})

onMounted(load)

async function load(): Promise<void> {
  loading.value = true
  error.value = ''
  try {
    sections.value = await getSections()
  } catch (err) {
    error.value = err instanceof ApiError ? err.message : '分区加载失败'
  } finally {
    loading.value = false
  }
}

function openCreate(): void {
  editingId.value = null
  form.name = ''
  form.description = ''
  form.sortOrder = (sections.value.at(-1)?.sortOrder ?? 0) + 1
  formError.value = ''
  dialogOpen.value = true
}

function openEdit(section: SectionInfo): void {
  editingId.value = section.id
  form.name = section.name
  form.description = section.description
  form.sortOrder = section.sortOrder
  formError.value = ''
  dialogOpen.value = true
}

async function save(): Promise<void> {
  formError.value = ''
  const name = form.name.trim()
  if (!name) {
    formError.value = '分区名称不能为空'
    return
  }
  if (name.length > 32) {
    formError.value = '分区名称最多 32 个字符'
    return
  }
  if (form.description.length > 200) {
    formError.value = '分区简介最多 200 个字符'
    return
  }

  saving.value = true
  try {
    const payload = {
      name,
      description: form.description.trim(),
      sortOrder: Number(form.sortOrder) || 0,
    }
    if (editingId.value === null) {
      await createSection(payload)
      toast('分区已创建', 'success')
    } else {
      await updateSection(editingId.value, payload)
      toast('分区已更新', 'success')
    }
    dialogOpen.value = false
    await load()
  } catch (err) {
    formError.value = err instanceof ApiError ? err.message : '保存失败，请稍后再试'
  } finally {
    saving.value = false
  }
}

function askDelete(section: SectionInfo): void {
  deleteTarget.value = section
  deleteOpen.value = true
}

async function confirmDelete(): Promise<void> {
  const target = deleteTarget.value
  if (!target) return
  deleting.value = true
  try {
    await deleteSection(target.id)
    deleteOpen.value = false
    deleteTarget.value = null
    toast('分区已删除', 'success')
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
        <h1 class="page-title">分区管理</h1>
        <p class="muted">分区展示在首页；删除分区会连同其下帖子一起删除（策略待 A 确认）</p>
      </div>
      <button type="button" class="btn btn--primary" @click="openCreate">新建分区</button>
    </header>

    <p v-if="error" class="alert alert--danger">{{ error }}</p>

    <div class="admin-page__panel card">
      <LoadingBlock v-if="loading && sections.length === 0" :rows="4" />
      <EmptyState
        v-else-if="!loading && sections.length === 0"
        title="还没有分区"
        description="先创建一个分区，帖子才有地方发"
      >
        <button type="button" class="btn btn--primary btn--sm" @click="openCreate">新建分区</button>
      </EmptyState>
      <table v-else class="table">
        <thead>
          <tr>
            <th>排序</th>
            <th>名称</th>
            <th>简介</th>
            <th>帖子数</th>
            <th>操作</th>
          </tr>
        </thead>
        <tbody>
          <tr v-for="section in sections" :key="section.id">
            <td>{{ section.sortOrder }}</td>
            <td><strong>{{ section.name }}</strong></td>
            <td class="muted">{{ section.description || '—' }}</td>
            <td>{{ section.postCount }}</td>
            <td>
              <div class="row">
                <button type="button" class="link-btn" @click="openEdit(section)">编辑</button>
                <button type="button" class="link-btn link-btn--danger" @click="askDelete(section)">
                  删除
                </button>
              </div>
            </td>
          </tr>
        </tbody>
      </table>
    </div>

    <AppDialog v-model:open="dialogOpen" :title="dialogTitle" width="480px">
      <form @submit.prevent="save">
        <div class="field">
          <label class="field__label" for="section-name">分区名称</label>
          <input id="section-name" v-model="form.name" class="input" maxlength="32" placeholder="如：技术" />
        </div>
        <div class="field">
          <label class="field__label" for="section-desc">简介</label>
          <textarea
            id="section-desc"
            v-model="form.description"
            class="textarea"
            maxlength="200"
            placeholder="一句话说明这个分区聊什么"
          />
        </div>
        <div class="field">
          <label class="field__label" for="section-order">排序</label>
          <input id="section-order" v-model.number="form.sortOrder" class="input" type="number" min="0" />
          <span class="field__hint">数字越小越靠前</span>
        </div>
        <p v-if="formError" class="field__error">{{ formError }}</p>
      </form>

      <template #footer>
        <button type="button" class="btn" :disabled="saving" @click="dialogOpen = false">取消</button>
        <button type="button" class="btn btn--primary" :disabled="saving" @click="save">
          {{ saving ? '保存中…' : '保存' }}
        </button>
      </template>
    </AppDialog>

    <ConfirmDialog
      v-model:open="deleteOpen"
      title="删除分区"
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

.admin-page__panel .table th:first-child,
.admin-page__panel .table td:first-child {
  width: 72px;
}
</style>
