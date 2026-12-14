<script setup lang="ts">
import { computed } from 'vue'
import { useRoute } from 'vue-router'

const route = useRoute()

const code = computed(() => route.meta.code ?? 404)
const message = computed(() => route.meta.message ?? '页面不存在')
</script>

<template>
  <section class="error-page card">
    <p class="error-page__code">{{ code }}</p>
    <h1 class="error-page__title">{{ message }}</h1>
    <div class="error-page__actions">
      <RouterLink class="btn btn--primary" :to="{ name: 'home' }">返回首页</RouterLink>
      <RouterLink v-if="code === 403" class="btn" :to="{ name: 'login' }">
        换个账号登录
      </RouterLink>
    </div>
  </section>
</template>

<style scoped>
.error-page {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: var(--sp-3);
  max-width: 520px;
  margin: var(--sp-10) auto;
  padding: var(--sp-10) var(--sp-6);
  text-align: center;
}

.error-page__code {
  color: var(--c-border-strong);
  font-size: 64px;
  font-weight: 800;
  line-height: 1;
}

.error-page__title {
  font-size: var(--fs-lg);
  font-weight: 700;
}

.error-page__actions {
  display: flex;
  gap: var(--sp-3);
  margin-top: var(--sp-2);
}
</style>
