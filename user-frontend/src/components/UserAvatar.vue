<template>
  <ElAvatar :src="src || undefined" :size="size" :alt="alt" class="user-avatar">
    <img class="avatar-fallback" src="@/assets/images/brand/avatar-default.webp" alt="" />
  </ElAvatar>
</template>

<script setup lang="ts">
import { ElAvatar } from 'element-plus'

withDefaults(defineProps<{ src?: string | null; size?: number; alt?: string }>(), {
  src: null,
  size: 40,
  alt: '用户头像',
})
</script>

<style scoped>
.user-avatar {
  flex-shrink: 0;
  background: #edf3ff;
}

.avatar-fallback {
  width: 100%;
  height: 100%;
  object-fit: contain;
}
</style>
