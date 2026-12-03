<script setup lang="ts">
import { watch } from 'vue'

const props = withDefaults(
  defineProps<{
    open: boolean
    title?: string
    message?: string
    confirmText?: string
    cancelText?: string
    danger?: boolean
    loading?: boolean
  }>(),
  {
    title: '确认操作',
    message: '',
    confirmText: '确认',
    cancelText: '取消',
    danger: false,
    loading: false,
  },
)

const emit = defineEmits<{
  confirm: []
  'update:open': [value: boolean]
}>()

function close(): void {
  if (props.loading) return
  emit('update:open', false)
}

function onKeydown(event: KeyboardEvent): void {
  if (event.key === 'Escape') close()
}

watch(
  () => props.open,
  (open) => {
    if (open) document.addEventListener('keydown', onKeydown)
    else document.removeEventListener('keydown', onKeydown)
  },
)
</script>

<template>
  <Teleport to="body">
    <div v-if="open" class="dialog-mask" @click.self="close">
      <div class="dialog" role="dialog" aria-modal="true" :aria-label="title">
        <h3 class="dialog__title">{{ title }}</h3>
        <p v-if="message" class="dialog__message">{{ message }}</p>
        <slot />
        <div class="dialog__actions">
          <button type="button" class="btn" :disabled="loading" @click="close">{{ cancelText }}</button>
          <button
            type="button"
            class="btn"
            :class="danger ? 'btn--danger' : 'btn--primary'"
            :disabled="loading"
            @click="emit('confirm')"
          >
            {{ loading ? '处理中…' : confirmText }}
          </button>
        </div>
      </div>
    </div>
  </Teleport>
</template>
