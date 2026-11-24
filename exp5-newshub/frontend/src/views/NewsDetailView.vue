<template>
  <div class="article-page">
    <div class="reading-progress" :style="{ width: `${progress}%` }" />

    <div v-if="loading" class="container" style="padding: 60px 0">
      <div class="article-loading">
        <div class="skeleton-line short" />
        <div class="skeleton-line title" />
        <div class="skeleton-line title small" />
        <div class="skeleton-line" />
        <div class="skeleton-line" />
      </div>
    </div>

    <div v-else-if="detail" class="container">
      <div class="article-header">
        <router-link
          v-if="detail.categoryName"
          :to="`/category/${categoryCode}`"
          class="category"
          :style="{ background: detail.categoryColor || 'var(--red)' }"
        >{{ detail.categoryName }}</router-link>
        <h1 class="article-title">{{ detail.title }}</h1>
        <div class="article-meta">
          <span>{{ formatDate(detail.publishTime) }}</span>
          <span class="dot" />
          <span>{{ detail.origin || detail.sourceName }}</span>
          <span class="dot" />
          <span>{{ formatNumber(detail.viewCount) }} 阅读</span>
          <span class="dot" />
          <span>{{ detail.wordCount || 0 }} 字</span>
        </div>
      </div>

      <div v-if="detail.coverImage" class="article-cover">
        <img :src="detail.coverImage" :alt="detail.title" />
      </div>

      <div class="article-layout">
        <article class="article-body" v-html="safeHtml" />
        <aside class="article-rail">
          <button class="rail-btn" :class="{ active: detail.favorited }" @click="toggleFavorite">
            <el-icon><StarFilled v-if="detail.favorited" /><Star v-else /></el-icon>
            {{ detail.favorited ? '已收藏' : '收藏文章' }}
            <span style="margin-left: auto">{{ detail.favoriteCount || 0 }}</span>
          </button>
          <button class="rail-btn" @click="copyLink">
            <el-icon><Link /></el-icon> 复制链接
          </button>
          <a class="rail-btn" :href="detail.url" target="_blank" rel="noopener">
            <el-icon><TopRight /></el-icon> 查看原文
          </a>
          <button class="rail-btn" @click="toTop">
            <el-icon><Top /></el-icon> 回到顶部
          </button>
          <div class="rail-note">
            本文由 NewsHub 自动抓取并解析，正文已做 XSS 白名单清洗。图片已本地化，原文版权归重庆大学及原作者所有。
          </div>
        </aside>
      </div>

      <div class="article-end">END OF STORY</div>

      <section v-if="related.length" class="related-section">
        <div class="section-head">
          <div>
            <span class="eyebrow">Related</span>
            <h2>继续阅读</h2>
          </div>
          <router-link :to="`/category/${categoryCode}`" class="more">
            更多{{ detail.categoryName }}
            <el-icon><ArrowRight /></el-icon>
          </router-link>
        </div>
        <div class="related-grid">
          <NewsCard v-for="item in related" :key="item.id" :news="item" />
        </div>
      </section>
    </div>

    <div v-else class="container">
      <EmptyState title="新闻不存在或已下线" text="它可能被管理员下线，或者链接有误。">
        <router-link to="/" class="hero-cta" style="margin-top: 22px">返回首页</router-link>
      </EmptyState>
    </div>
  </div>
</template>

<script setup>
import { computed, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import DOMPurify from 'dompurify'
import { ArrowRight, Link, Star, StarFilled, Top, TopRight } from '@element-plus/icons-vue'
import { favoriteApi, newsApi } from '@/api'
import { useUserStore } from '@/stores/user'
import { formatDate, formatNumber } from '@/utils/format'
import NewsCard from '@/components/NewsCard.vue'
import EmptyState from '@/components/EmptyState.vue'

const route = useRoute()
const router = useRouter()
const user = useUserStore()

const loading = ref(true)
const detail = ref(null)
const related = ref([])
const progress = ref(0)
const favoriteBusy = ref(false)

const safeHtml = computed(() => {
  if (!detail.value?.contentHtml) return ''
  const cleaned = DOMPurify.sanitize(detail.value.contentHtml, {
    ADD_ATTR: ['target', 'rel'],
    FORBID_TAGS: ['style', 'script', 'iframe', 'form'],
    FORBID_ATTR: ['style', 'onerror', 'onclick']
  })
  // 封面已在正文上方单独展示，移除正文中重复的第一张图
  if (detail.value.coverImage) {
    const doc = new DOMParser().parseFromString(cleaned, 'text/html')
    const firstImage = doc.querySelector('img')
    if (firstImage && firstImage.getAttribute('src') === detail.value.coverImage) {
      firstImage.remove()
    }
    return doc.body.innerHTML
  }
  return cleaned
})

const categoryCode = computed(() => detail.value?.categoryCode || '')

async function load () {
  loading.value = true
  detail.value = null
  try {
    const data = await newsApi.detail(route.params.id)
    detail.value = data
    if (data.categoryId) {
      related.value = await newsApi.related(data.id, data.categoryId, 3)
    }
  } catch {
    detail.value = null
  } finally {
    loading.value = false
  }
}

async function toggleFavorite () {
  if (!user.isLoggedIn) {
    router.push({ path: '/login', query: { redirect: route.fullPath } })
    return
  }
  if (favoriteBusy.value) return
  favoriteBusy.value = true
  const wasFavorited = detail.value.favorited
  try {
    if (wasFavorited) {
      await favoriteApi.remove(detail.value.id)
      detail.value.favorited = false
      detail.value.favoriteCount = Math.max(0, (detail.value.favoriteCount || 0) - 1)
      ElMessage.success('已取消收藏')
    } else {
      await favoriteApi.add(detail.value.id)
      detail.value.favorited = true
      detail.value.favoriteCount = (detail.value.favoriteCount || 0) + 1
      ElMessage.success('已加入收藏')
    }
  } finally {
    favoriteBusy.value = false
  }
}

async function copyLink () {
  try {
    await navigator.clipboard.writeText(window.location.href)
    ElMessage.success('链接已复制')
  } catch {
    ElMessage.info(window.location.href)
  }
}

function toTop () {
  window.scrollTo({ top: 0, behavior: 'smooth' })
}

function onScroll () {
  const doc = document.documentElement
  const total = doc.scrollHeight - window.innerHeight
  progress.value = total > 0 ? Math.min(100, Math.max(0, (window.scrollY / total) * 100)) : 0
}

watch(() => route.params.id, load)
onMounted(() => {
  load()
  window.addEventListener('scroll', onScroll, { passive: true })
})
onBeforeUnmount(() => window.removeEventListener('scroll', onScroll))
</script>

<style scoped>
.article-loading {
  max-width: 760px;
  margin: 0 auto;
}
.skeleton-line {
  height: 14px;
  margin-bottom: 14px;
  background: var(--paper-deep);
}
.skeleton-line.short { width: 26%; height: 10px; }
.skeleton-line.title { width: 90%; height: 44px; margin: 22px 0 12px; }
.skeleton-line.title.small { width: 64%; height: 44px; }
</style>
