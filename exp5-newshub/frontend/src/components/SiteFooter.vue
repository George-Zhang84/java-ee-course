<template>
  <footer class="site-footer">
    <div class="container footer-main">
      <div class="footer-brand">
        <div class="brand">
          <span class="brand-mark">NH</span>
          <span class="brand-text">
            <strong>NewsHub</strong>
            <small>重庆大学 · 新闻聚合</small>
          </span>
        </div>
        <p class="footer-desc">
          基于网络爬虫的校园新闻聚合平台。以多线程流水线抓取重庆大学公开新闻，
          做结构化解析、图片本地化与编辑化展示。
        </p>
      </div>
      <div class="footer-col">
        <h4>浏览</h4>
        <router-link to="/">首页</router-link>
        <router-link v-for="cat in categories.slice(0, 4)" :key="cat.code" :to="`/category/${cat.code}`">
          {{ cat.name }}
        </router-link>
        <router-link to="/hot">热榜</router-link>
        <router-link to="/crawl-status">抓取动态</router-link>
      </div>
      <div class="footer-col">
        <h4>数据与声明</h4>
        <a href="https://www.cqu.edu.cn/zdxw.htm" target="_blank" rel="noopener">重庆大学新闻网 · 原文</a>
        <p>仅抓取公开新闻页面，遵循来源站点的限速与访问策略。</p>
        <p>新闻版权归重庆大学及原作者所有。</p>
      </div>
    </div>
    <div class="container footer-bottom">
      <span>© {{ year }} NewsHub · 校园新闻聚合</span>
      <span>Vue 3 · Spring Boot 3 · MySQL · Jsoup</span>
    </div>
  </footer>
</template>

<script setup>
import { onMounted, ref } from 'vue'
import { categoryApi } from '@/api'

const year = new Date().getFullYear()
const categories = ref([])

onMounted(async () => {
  try {
    categories.value = await categoryApi.list()
  } catch {
    // 页脚分类加载失败不影响主内容
  }
})
</script>
