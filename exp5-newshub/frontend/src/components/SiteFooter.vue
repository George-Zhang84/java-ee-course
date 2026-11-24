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
          做结构化解析、图片本地化与编辑化展示，为课程实验提供一个可观测、可扩展的工程样本。
        </p>
      </div>
      <div class="footer-col">
        <h4>浏览</h4>
        <router-link to="/">首页</router-link>
        <router-link to="/category/focus">焦点新闻</router-link>
        <router-link to="/category/comprehensive">综合新闻</router-link>
        <router-link to="/category/media">媒体重大</router-link>
        <router-link to="/hot">热榜</router-link>
        <router-link to="/crawl-status">抓取动态</router-link>
      </div>
      <div class="footer-col">
        <h4>数据与声明</h4>
        <a href="https://www.cqu.edu.cn/zdxw.htm" target="_blank" rel="noopener">重庆大学新闻网 · 原文</a>
        <p>仅抓取公开新闻页面，遵守单域名 QPS ≤ 1 的礼貌抓取策略。</p>
        <p>新闻版权归重庆大学及原作者所有；本项目仅用于《Java 企业级应用》课程实验。</p>
      </div>
    </div>
    <div class="container footer-bottom">
      <span>© {{ year }} NewsHub · Java EE Course Project</span>
      <span>Vue 3 · Spring Boot 3 · MySQL · Jsoup</span>
    </div>
  </footer>
</template>

<script setup>
const year = new Date().getFullYear()
</script>
