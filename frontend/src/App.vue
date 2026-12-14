<script setup lang="ts">
import AppNavbar from '@/components/AppNavbar.vue'
import ToastHost from '@/components/ToastHost.vue'
</script>

<template>
  <AppNavbar />
  <main class="app-main">
    <RouterView />
  </main>
  <ToastHost />
</template>
