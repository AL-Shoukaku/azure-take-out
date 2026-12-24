<template>
  <div class="order-entry-page">
    <div class="page-heading">
      <h1>我的订单</h1>
      <p>外卖与优惠券订单，都在这里。</p>
    </div>
    <div class="entry-grid">
      <RouterLink class="entry-card" to="/orders/takeout">
        <img class="entry-icon" src="@/assets/images/entry/takeout-order.webp" alt="" />
        <div class="entry-text">
          <h2>外卖订单</h2>
          <p>点餐记录、支付与配送进度</p>
        </div>
      </RouterLink>
      <RouterLink class="entry-card" to="/orders/coupons">
        <img class="entry-icon" src="@/assets/images/entry/coupon-order.webp" alt="" />
        <div class="entry-text">
          <h2>优惠券订单</h2>
          <p>购券记录、支付与退款状态</p>
        </div>
      </RouterLink>
    </div>
  </div>
</template>
<script setup lang="ts">
import { RouterLink } from 'vue-router'
</script>
<style scoped>
.order-entry-page {
  display: flex;
  flex-direction: column;
  min-height: calc(100dvh - 208px);
}
.page-heading {
  margin-bottom: 28px;
}
h1 {
  margin: 0;
  font-size: 28px;
  font-weight: 600;
  line-height: 1.4;
}
.page-heading p {
  margin: 10px 0 0;
  color: #8491a6;
  font-size: 14px;
}
.entry-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 32px;
  width: min(100%, 1200px);
  margin: auto;
}
.entry-card {
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 24px;
  min-width: 0;
  min-height: clamp(320px, 48dvh, 520px);
  padding: 48px 40px;
  border: 1px solid #e2e9f4;
  border-radius: 20px;
  color: inherit;
  background: #fff;
  text-align: center;
  text-decoration: none;
  transition:
    border-color 150ms,
    box-shadow 150ms;
}
.entry-card:hover {
  border-color: #bfd2fb;
  box-shadow: 0 10px 28px rgb(40 71 117 / 7%);
}
.entry-card:focus-visible {
  outline: 2px solid var(--user-primary);
  outline-offset: 3px;
}
.entry-icon {
  width: clamp(156px, 22dvh, 224px);
  max-width: 100%;
  aspect-ratio: 1;
  object-fit: contain;
  flex-shrink: 0;
  transition: transform 150ms;
}
.entry-card:hover .entry-icon {
  transform: translateY(-4px);
}
.entry-text {
  min-width: 0;
}
h2 {
  margin: 0;
  font-size: 26px;
  font-weight: 600;
  line-height: 1.5;
}
.entry-text p {
  margin: 12px 0 0;
  color: #8491a6;
  font-size: 15px;
  line-height: 1.6;
}
@media (max-width: 700px) {
  .entry-grid {
    grid-template-columns: 1fr;
    gap: 16px;
  }
  .entry-card {
    gap: 12px;
    min-height: 220px;
    padding: 24px;
  }
  .entry-icon {
    width: 116px;
  }
  h2 {
    font-size: 20px;
  }
}
</style>
