<script setup lang="ts">
withDefaults(
  defineProps<{
    open: boolean
    title?: string
    width?: string
  }>(),
  {
    title: '',
    width: '520px',
  },
)

const emit = defineEmits<{
  'update:open': [value: boolean]
}>()
</script>

<template>
  <Teleport to="body">
    <div v-if="open" class="dialog-mask" @click.self="emit('update:open', false)">
      <div
        class="dialog"
        role="dialog"
        aria-modal="true"
        :aria-label="title"
        :style="{ width: `min(100%, ${width})` }"
      >
        <h3 v-if="title" class="dialog__title">{{ title }}</h3>
        <div class="dialog__body">
          <slot />
        </div>
        <div class="dialog__actions">
          <slot name="footer" />
        </div>
      </div>
    </div>
  </Teleport>
</template>
