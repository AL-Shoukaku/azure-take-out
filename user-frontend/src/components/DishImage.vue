<template>
  <div class="dish-image">
    <img v-if="src && !failed" :src="src" :alt="name" loading="lazy" @error="failed = true" />
    <img
      v-else
      class="dish-image-fallback"
      src="@/assets/images/status/dish-placeholder.webp"
      :alt="`${name}，暂无图片`"
      loading="lazy"
    />
  </div>
</template>
<script setup lang="ts">
import { ref, watch } from 'vue'
const props = defineProps<{ src: string | null; name: string }>()
const failed = ref(false)
watch(
  () => props.src,
  () => {
    failed.value = false
  },
)
</script>
<style scoped>
.dish-image {
  width: 76px;
  height: 76px;
  flex-shrink: 0;
  overflow: hidden;
  border-radius: 9px;
  background: #f1f5fb;
}
img {
  width: 100%;
  height: 100%;
  object-fit: cover;
}
.dish-image-fallback {
  object-fit: contain;
  padding: 10%;
}
@media (max-width: 600px) {
  .dish-image {
    width: 64px;
    height: 64px;
  }
}
</style>
