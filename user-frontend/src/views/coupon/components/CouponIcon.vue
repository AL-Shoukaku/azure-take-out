<template>
  <span class="coupon-icon" :class="{ used, inactive }" aria-hidden="true">
    <img :src="type === 1 ? voucher : discount" alt="" />
    <svg v-if="used" viewBox="0 0 24 24" fill="none">
      <circle cx="12" cy="12" r="11" fill="#fff" stroke="currentColor" stroke-width="2" />
      <path d="m6 12 4 4 8-8" stroke="currentColor" stroke-width="3" stroke-linecap="round" />
    </svg>
  </span>
</template>

<script setup lang="ts">
import voucher from '@/assets/images/icons/voucher.svg'
import discount from '@/assets/images/icons/discount.svg'

defineProps<{ type: 1 | 2; used?: boolean; inactive?: boolean }>()
</script>

<style scoped>
.coupon-icon {
  position: relative;
  display: inline-flex;
  flex-shrink: 0;
  width: 76px;
  height: 76px;
}
img {
  width: 100%;
  height: 100%;
}
.used img {
  filter: saturate(0.4);
}
.inactive img {
  filter: grayscale(1);
  opacity: 0.65;
}
svg {
  position: absolute;
  bottom: 4%;
  right: 4%;
  width: 35%;
  color: #32966c;
}
@media (max-width: 600px) {
  .coupon-icon {
    width: 64px;
    height: 64px;
  }
}
</style>
