<template>
  <div class="empty-state">
    <img :src="image" alt="" width="168" height="168" decoding="async" />
    <h2>{{ title }}</h2>
    <p>{{ description }}</p>
  </div>
</template>

<script setup lang="ts">
defineProps<{ image: string; title: string; description: string }>()
</script>

<style scoped>
.empty-state {
  padding: clamp(32px, 5vw, 52px) 24px;
  border: 1px solid var(--user-border);
  border-radius: 12px;
  background: #fff;
  text-align: center;
}
img {
  display: block;
  width: clamp(128px, 20vw, 168px);
  max-width: 100%;
  height: auto;
  margin: 0 auto 20px;
}
h2 {
  margin: 0;
  font-size: 18px;
  font-weight: 500;
}
p {
  margin: 12px 0 0;
  color: #8491a6;
  font-size: 14px;
  line-height: 1.8;
}
</style>
