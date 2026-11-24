<template>
  <div class="not-found">
    <div class="container">
      <span class="eyebrow">404</span>
      <h1>这一页没有被收录。</h1>
      <p>链接可能已经失效，或者新闻已被管理员下线。</p>
      <router-link to="/" class="hero-cta">回到首页 <el-icon><ArrowRight /></el-icon></router-link>
    </div>
  </div>
</template>

<script setup>
import { ArrowRight } from '@element-plus/icons-vue'
</script>

<style scoped>
.not-found {
  display: flex;
  align-items: center;
  min-height: 70vh;
  padding: 60px 0;
}
.not-found h1 {
  margin: 18px 0 12px;
  font-family: var(--serif);
  font-size: clamp(34px, 6vw, 64px);
  line-height: 1.25;
}
.not-found p {
  color: var(--muted);
  font-size: 14px;
}
</style>
