<script setup lang="ts">
import { toasts } from '@/utils/toast'
</script>

<template>
  <div class="toast-host" role="status" aria-live="polite">
    <TransitionGroup name="toast">
      <div v-for="item in toasts" :key="item.id" class="toast" :class="`toast--${item.type}`">
        {{ item.text }}
      </div>
    </TransitionGroup>
  </div>
</template>
