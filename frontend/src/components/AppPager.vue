<script setup lang="ts">
import { computed } from 'vue'

const props = withDefaults(
  defineProps<{
    page: number
    size: number
    total: number
    pageSizes?: number[]
  }>(),
  {
    pageSizes: () => [10, 20, 50],
  },
)

const emit = defineEmits<{
  'update:page': [page: number]
  'update:size': [size: number]
}>()

const totalPages = computed(() => Math.max(1, Math.ceil(props.total / Math.max(1, props.size))))

const pages = computed<(number | '...')[]>(() => {
  const last = totalPages.value
  if (last <= 7) {
    return Array.from({ length: last }, (_, index) => index + 1)
  }
  const current = Math.min(Math.max(props.page, 1), last)
  const start = Math.max(2, current - 1)
  const end = Math.min(last - 1, current + 1)
  const values: (number | '...')[] = [1]
  if (start > 2) values.push('...')
  for (let index = start; index <= end; index += 1) values.push(index)
  if (end < last - 1) values.push('...')
  values.push(last)
  return values
})

function go(target: number): void {
  if (target < 1 || target > totalPages.value || target === props.page) return
  emit('update:page', target)
}

function changeSize(event: Event): void {
  const value = Number((event.target as HTMLSelectElement).value)
  if (Number.isFinite(value)) emit('update:size', value)
}
</script>

<template>
  <nav class="pager" aria-label="分页">
    <span class="pager__total">共 {{ total }} 条</span>
    <div class="pager__controls">
      <button type="button" class="btn btn--sm" :disabled="page <= 1" @click="go(page - 1)">
        上一页
      </button>
      <template v-for="(item, index) in pages" :key="`${item}-${index}`">
        <span v-if="item === '...'" class="pager__ellipsis">…</span>
        <button
          v-else
          type="button"
          class="btn btn--sm pager__page"
          :class="{ 'pager__page--active': item === page }"
          :aria-current="item === page ? 'page' : undefined"
          @click="go(item)"
        >
          {{ item }}
        </button>
      </template>
      <button
        type="button"
        class="btn btn--sm"
        :disabled="page >= totalPages"
        @click="go(page + 1)"
      >
        下一页
      </button>
    </div>
    <label class="pager__size">
      每页
      <select class="select pager__select" :value="size" @change="changeSize">
        <option v-for="option in pageSizes" :key="option" :value="option">{{ option }}</option>
      </select>
      条
    </label>
  </nav>
</template>

<style scoped>
.pager {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: var(--sp-3);
  padding-top: var(--sp-4);
  color: var(--c-text-2);
  font-size: var(--fs-xs);
}

.pager__total {
  color: var(--c-text-3);
}

.pager__controls {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: var(--sp-1);
}

.pager__page {
  min-width: 32px;
  padding: 0 var(--sp-2);
}

.pager__page--active,
.pager__page--active:hover {
  border-color: var(--c-primary);
  background: var(--c-primary);
  color: #fff;
}

.pager__ellipsis {
  padding: 0 var(--sp-1);
  color: var(--c-text-3);
}

.pager__size {
  display: inline-flex;
  align-items: center;
  gap: var(--sp-2);
  margin-left: auto;
  color: var(--c-text-3);
}

.pager__select {
  width: auto;
  padding: 2px 6px;
  font-size: var(--fs-xs);
}
</style>
