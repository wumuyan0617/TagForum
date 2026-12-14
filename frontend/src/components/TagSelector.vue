<script setup lang="ts">
import { computed, onMounted, ref, watch } from 'vue'
import type { TagBrief, TagDraft } from '@/api/types'
import { getHotTags, searchTags } from '@/api/tag'
import { toast } from '@/utils/toast'

/**
 * 标签选择器（模块②前端零件，归 B 维护，D 通过 props 复用）。
 * 契约说明：候选标签走 GET /api/tags?keyword=（Issue #1 缺口3 已补），
 * 空输入时展示热门标签；接口异常时退化为本地过滤热门列表。
 */
const props = withDefaults(
  defineProps<{
    modelValue: TagDraft[]
    max?: number
  }>(),
  {
    max: 3,
  },
)

const emit = defineEmits<{
  'update:modelValue': [value: TagDraft[]]
}>()

const inputEl = ref<HTMLInputElement | null>(null)
const input = ref('')
const hotTags = ref<TagBrief[]>([])
const pool = ref<TagBrief[]>([])
const loading = ref(false)
const focused = ref(false)
let searchTimer: number | undefined

const selectedNames = computed(() => new Set(props.modelValue.map((tag) => tag.name)))
const keyword = computed(() => input.value.trim().toLowerCase())
const suggestions = computed(() =>
  pool.value
    .filter((tag) => !selectedNames.value.has(tag.name))
    .slice(0, 8),
)
const canCreate = computed(
  () =>
    Boolean(keyword.value) &&
    !selectedNames.value.has(input.value.trim()) &&
    props.modelValue.length < props.max,
)
const showPanel = computed(
  () => focused.value && (suggestions.value.length > 0 || canCreate.value || loading.value),
)

// 输入变化 250ms 后走服务端搜索；空输入回到热门列表
watch(input, () => {
  window.clearTimeout(searchTimer)
  const kw = input.value.trim()
  if (!kw) {
    pool.value = hotTags.value
    return
  }
  searchTimer = window.setTimeout(async () => {
    loading.value = true
    try {
      const found = await searchTags(kw)
      if (input.value.trim() === kw) pool.value = found
    } catch {
      if (input.value.trim() === kw) {
        pool.value = hotTags.value.filter((tag) => tag.name.toLowerCase().includes(kw.toLowerCase()))
      }
    } finally {
      if (input.value.trim() === kw) loading.value = false
    }
  }, 250)
})

onMounted(async () => {
  loading.value = true
  try {
    hotTags.value = await getHotTags()
  } catch {
    hotTags.value = []
  } finally {
    pool.value = hotTags.value
    loading.value = false
  }
})

function focusInput(): void {
  inputEl.value?.focus()
}

function onBlur(): void {
  window.setTimeout(() => {
    focused.value = false
  }, 120)
}

function commit(next: TagDraft[]): void {
  emit('update:modelValue', next.slice(0, props.max))
}

function pickTag(tag: TagBrief): void {
  if (props.modelValue.length >= props.max) {
    toast(`最多选择 ${props.max} 个标签`, 'error')
    return
  }
  if (selectedNames.value.has(tag.name)) {
    input.value = ''
    return
  }
  commit([...props.modelValue, { id: tag.id, name: tag.name }])
  input.value = ''
  focusInput()
}

function addFromInput(): void {
  const name = input.value.trim()
  if (!name) return
  if (props.modelValue.length >= props.max) {
    toast(`最多选择 ${props.max} 个标签`, 'error')
    return
  }
  if (name.length > 20) {
    toast('标签名最多 20 个字符', 'error')
    return
  }
  if (selectedNames.value.has(name)) {
    input.value = ''
    return
  }
  const existing =
    pool.value.find((tag) => tag.name === name) ?? hotTags.value.find((tag) => tag.name === name)
  commit([...props.modelValue, existing ? { id: existing.id, name: existing.name } : { name }])
  input.value = ''
  focusInput()
}

function removeTag(index: number): void {
  const next = props.modelValue.slice()
  next.splice(index, 1)
  commit(next)
}

function onDeleteKey(): void {
  if (input.value || props.modelValue.length === 0) return
  removeTag(props.modelValue.length - 1)
}
</script>

<template>
  <div class="tag-selector">
    <div class="tag-selector__box" @click="focusInput">
      <span v-for="(tag, index) in modelValue" :key="tag.name" class="tag">
        {{ tag.name }}
        <button
          type="button"
          class="tag-selector__remove"
          aria-label="移除标签"
          @click.stop="removeTag(index)"
        >
          ×
        </button>
      </span>
      <input
        ref="inputEl"
        v-model="input"
        class="tag-selector__input"
        type="text"
        :placeholder="modelValue.length >= max ? `最多 ${max} 个标签` : '输入标签名回车新建，或从下方选择'"
        :disabled="modelValue.length >= max"
        @focus="focused = true"
        @blur="onBlur"
        @keydown.enter.prevent="addFromInput"
        @keydown.delete="onDeleteKey"
      />
    </div>

    <p class="tag-selector__meta">
      已选 {{ modelValue.length }}/{{ max }}
      <span class="muted">支持选择已有标签，也可新建</span>
    </p>

    <div v-if="showPanel" class="tag-selector__panel">
      <button
        v-for="tag in suggestions"
        :key="tag.id"
        type="button"
        class="tag tag--pick"
        @mousedown.prevent="pickTag(tag)"
      >
        {{ tag.name }}
        <span v-if="tag.postCount" class="tag-selector__count">{{ tag.postCount }}</span>
      </button>
      <button
        v-if="canCreate"
        type="button"
        class="tag tag--muted"
        @mousedown.prevent="addFromInput"
      >
        + 新建「{{ input.trim() }}」
      </button>
      <span v-if="loading" class="muted">标签加载中…</span>
      <span v-else-if="!suggestions.length && !canCreate" class="muted">
        没有匹配的标签，输入名称即可新建
      </span>
    </div>
  </div>
</template>

<style scoped>
.tag-selector {
  position: relative;
  display: flex;
  flex-direction: column;
  gap: var(--sp-2);
}

.tag-selector__box {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: var(--sp-2);
  min-height: 42px;
  padding: var(--sp-2) var(--sp-3);
  border: 1px solid var(--c-border-strong);
  border-radius: var(--r-md);
  background: var(--c-surface);
  cursor: text;
  transition: border-color var(--transition), box-shadow var(--transition);
}

.tag-selector__box:focus-within {
  border-color: var(--c-primary);
  box-shadow: 0 0 0 3px rgba(37, 99, 235, 0.14);
}

.tag-selector__input {
  flex: 1;
  min-width: 160px;
  border: 0;
  outline: none;
  background: transparent;
  font-size: var(--fs-sm);
}

.tag-selector__input::placeholder {
  color: var(--c-text-3);
}

.tag-selector__remove {
  border: 0;
  padding: 0;
  background: transparent;
  color: inherit;
  font-size: var(--fs-sm);
  line-height: 1;
  opacity: 0.65;
}

.tag-selector__remove:hover {
  opacity: 1;
}

.tag-selector__meta {
  display: flex;
  gap: var(--sp-2);
  color: var(--c-text-3);
  font-size: var(--fs-xs);
}

.tag-selector__panel {
  position: absolute;
  top: calc(100% - 18px);
  right: 0;
  left: 0;
  z-index: 10;
  display: flex;
  flex-wrap: wrap;
  gap: var(--sp-2);
  padding: var(--sp-3);
  border: 1px solid var(--c-border);
  border-radius: var(--r-md);
  background: var(--c-surface);
  box-shadow: var(--shadow-md);
}

.tag--pick {
  cursor: pointer;
  border: 1px solid transparent;
}

.tag--pick:hover {
  border-color: var(--c-primary);
}

.tag-selector__count {
  color: var(--c-text-3);
  font-size: 10px;
}
</style>
