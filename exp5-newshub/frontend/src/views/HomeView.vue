<template>
  <div>
    <section class="home-hero">
      <div class="container">
        <div v-if="loading && !featured" class="hero-grid">
          <div>
            <div class="skeleton-line short" />
            <div class="skeleton-line title" />
            <div class="skeleton-line title small" />
            <div class="skeleton-line" />
            <div class="skeleton-line" />
          </div>
          <div class="hero-image hero-skeleton" />
        </div>

        <template v-else-if="featured">
          <div class="hero-grid">
            <div class="hero-copy">
              <span class="eyebrow">{{ currentCategory?.name || '重庆大学 · 新闻聚合' }}</span>
              <h1 class="hero-title">
                <router-link :to="`/news/${featured.id}`">{{ featured.title }}</router-link>
              </h1>
              <p v-if="featured.summary" class="hero-summary">{{ featured.summary }}</p>
              <div class="hero-meta">
                <span>{{ formatDate(featured.publishTime) }}</span>
                <span class="dot" />
                <span>{{ featured.origin || featured.sourceName }}</span>
                <span class="dot" />
                <span>{{ formatNumber(featured.viewCount) }} 阅读</span>
                <span class="dot" />
                <span>{{ featured.wordCount || 0 }} 字</span>
              </div>
              <router-link :to="`/news/${featured.id}`" class="hero-cta">
                阅读全文
                <el-icon><ArrowRight /></el-icon>
              </router-link>
            </div>

            <div class="hero-visual">
              <div class="hero-image">
                <img
                  v-if="featured.coverImage && !heroImageError"
                  :src="featured.coverImage"
                  :alt="featured.title"
                  @error="heroImageError = true"
                />
                <div v-else class="hero-placeholder">
                  <span>NEWS</span>
                  <small>重庆大学 · 新闻聚合</small>
                </div>
              </div>
              <div class="hero-stamp">
                <strong>{{ todayDay }}</strong>
                {{ todayMonth }} · 2026
              </div>
            </div>
          </div>

          <div v-if="briefs.length" class="hero-brief">
            <div v-for="(item, index) in briefs" :key="item.id" class="brief-item" @click="open(item)">
              <span class="brief-index">{{ String(index + 2).padStart(2, '0') }}</span>
              <span class="brief-title">{{ item.title }}</span>
            </div>
          </div>
        </template>

        <div v-else class="empty-hero">
          <span class="eyebrow">NewsHub</span>
          <h1>还没有新闻，去后台启动一次抓取吧。</h1>
          <p>管理员可在「新闻源配置 → 测试解析」确认选择器，再在「抓取任务」中启动全量或增量任务。</p>
          <router-link v-if="user.isAdmin" to="/admin/tasks" class="hero-cta">
            进入抓取任务 <el-icon><ArrowRight /></el-icon>
          </router-link>
        </div>
      </div>
    </section>

    <section class="section">
      <div class="container">
        <div class="home-layout">
          <div>
            <div class="section-head">
              <div>
                <span class="eyebrow">Latest Stories</span>
                <h2>{{ currentCategory?.name || '最新聚合' }}</h2>
              </div>
              <CategoryTabs
                :categories="categories"
                :model-value="selectedCode"
                @update:model-value="switchCategory"
              />
            </div>

            <LoadingBlock v-if="loading" :count="4" />
            <div v-else-if="gridNews.length" class="news-grid">
              <NewsCard v-for="item in gridNews" :key="item.id" :news="item" />
            </div>
            <EmptyState
              v-else
              title="这个分类还没有新闻"
              text="可以到管理后台启动一次增量抓取，或先看看其他分类。"
            />

            <div v-if="selectedCode && total > pageSize" class="pagination-wrap">
              <el-pagination
                background
                layout="prev, pager, next"
                :total="total"
                :page-size="pageSize"
                :current-page="pageNo"
                @current-change="changePage"
              />
            </div>
          </div>

          <aside class="sidebar">
            <div class="side-panel">
              <div class="side-title">
                <h3>热榜</h3>
                <router-link to="/hot" class="muted" style="font-size: 10px; letter-spacing: 0.12em">全部</router-link>
              </div>
              <HotList :items="hot" />
            </div>

            <div class="side-panel dark crawl-mini">
              <div class="side-title">
                <h3>抓取动态</h3>
                <router-link to="/crawl-status" style="color: rgba(255,253,248,.45); font-size: 10px">查看</router-link>
              </div>
              <div class="live-row">
                <span class="live-dot" />
                {{ crawl.runningTaskCount ? '流水线运行中' : '流水线待命' }}
              </div>
              <div class="numbers">
                <div>
                  <strong>{{ formatNumber(crawl.newsTotal) }}</strong>
                  <span>累计新闻</span>
                </div>
                <div>
                  <strong>{{ formatNumber(crawl.todayNew) }}</strong>
                  <span>今日新增</span>
                </div>
                <div>
                  <strong>{{ formatNumber(crawl.imageCount) }}</strong>
                  <span>本地图片</span>
                </div>
                <div>
                  <strong>{{ formatNumber(crawl.totalViews) }}</strong>
                  <span>累计阅读</span>
                </div>
              </div>
              <div class="last">
                最近任务 <strong>{{ crawl.lastTaskStatus || '暂无' }}</strong><br />
                {{ crawl.lastTaskNo || '尚未启动抓取' }}<br />
                {{ crawl.lastSuccessTime ? `成功于 ${formatDate(crawl.lastSuccessTime, true)}` : '等待第一次成功任务' }}
              </div>
            </div>

            <div class="side-panel about-mini">
              <div class="side-title">
                <h3>关于本项目</h3>
              </div>
              <p>
                NewsHub 是《Java 企业级应用》实验五作品：Spring Boot 3 负责任务编排与解析，
                Vue 3 负责阅读体验，多线程流水线与参数化新闻源是核心。
              </p>
              <div class="tech-tags">
                <span>Spring Boot</span><span>Jsoup</span><span>MyBatis-Plus</span><span>Vue 3</span>
              </div>
            </div>
          </aside>
        </div>

        <div class="source-note">
          <div>
            <span class="eyebrow">Data Source</span>
            <p>
              新闻内容抓取自重庆大学官网公开栏目，遵循单域名 QPS ≤ 1、失败退避、只抓公开页面的礼貌策略。
              原文版权归重庆大学及原作者所有。
            </p>
          </div>
          <a class="source-link" href="https://www.cqu.edu.cn/zdxw.htm" target="_blank" rel="noopener">
            访问原文站
            <el-icon><TopRight /></el-icon>
          </a>
        </div>
      </div>
    </section>
  </div>
</template>

<script setup>
import { computed, onMounted, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ArrowRight, TopRight } from '@element-plus/icons-vue'
import { categoryApi, newsApi, statsApi } from '@/api'
import { useUserStore } from '@/stores/user'
import { formatDate, formatNumber } from '@/utils/format'
import NewsCard from '@/components/NewsCard.vue'
import HotList from '@/components/HotList.vue'
import CategoryTabs from '@/components/CategoryTabs.vue'
import LoadingBlock from '@/components/LoadingBlock.vue'
import EmptyState from '@/components/EmptyState.vue'

const route = useRoute()
const router = useRouter()
const user = useUserStore()

const loading = ref(true)
const categories = ref([])
const newsList = ref([])
const hot = ref([])
const crawl = ref({})
const total = ref(0)
const pageNo = ref(1)
const pageSize = 10
const heroImageError = ref(false)

const selectedCode = computed(() => route.params.code || '')
const currentCategory = computed(() => categories.value.find((cat) => cat.code === selectedCode.value))
const featured = computed(() => newsList.value[0] || null)
const briefs = computed(() => (selectedCode.value ? [] : newsList.value.slice(1, 4)))
const gridNews = computed(() => (selectedCode.value ? newsList.value.slice(1) : newsList.value.slice(4)))

const todayDay = new Date().getDate().toString().padStart(2, '0')
const todayMonth = `${new Date().getMonth() + 1} 月`

async function load () {
  loading.value = true
  heroImageError.value = false
  try {
    const [cats, stats, hotList] = await Promise.all([
      categoryApi.list(),
      statsApi.crawl(),
      newsApi.hot(6)
    ])
    categories.value = cats
    crawl.value = stats
    hot.value = hotList

    const category = cats.find((cat) => cat.code === selectedCode.value)
    if (selectedCode.value && !category) {
      router.replace('/')
      return
    }
    const data = await newsApi.page({
      page: pageNo.value,
      size: pageSize,
      categoryId: category?.id,
      sort: 'latest'
    })
    newsList.value = data.list
    total.value = data.total
  } catch {
    newsList.value = []
  } finally {
    loading.value = false
  }
}

function switchCategory (code) {
  pageNo.value = 1
  router.push(code ? `/category/${code}` : '/')
}

function changePage (page) {
  pageNo.value = page
  load()
  window.scrollTo({ top: 420, behavior: 'smooth' })
}

function open (item) {
  router.push(`/news/${item.id}`)
}

watch(() => route.params.code, () => {
  pageNo.value = 1
  load()
})
onMounted(load)
</script>

<style scoped>
.hero-placeholder {
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  width: 100%;
  height: 100%;
  min-height: 300px;
  background:
    linear-gradient(135deg, rgba(166, 25, 46, 0.9), rgba(27, 23, 20, 0.92)),
    repeating-linear-gradient(45deg, transparent 0 18px, rgba(255, 255, 255, 0.03) 18px 20px);
  color: var(--white);
}
.hero-placeholder span {
  font-family: var(--serif);
  font-size: 62px;
  letter-spacing: 0.16em;
  opacity: 0.9;
}
.hero-placeholder small {
  margin-top: 10px;
  color: rgba(255, 253, 248, 0.55);
  font-size: 11px;
  letter-spacing: 0.24em;
}
.hero-skeleton {
  min-height: 360px;
  background: linear-gradient(90deg, var(--paper-deep), #f7f2e9, var(--paper-deep));
  background-size: 200% 100%;
  animation: shimmer 1.4s infinite;
}
.skeleton-line {
  height: 14px;
  margin-bottom: 14px;
  background: var(--paper-deep);
}
.skeleton-line.short { width: 30%; height: 10px; }
.skeleton-line.title { width: 92%; height: 46px; margin: 22px 0 10px; }
.skeleton-line.title.small { width: 68%; height: 46px; }
.empty-hero {
  padding: 40px 0 20px;
  max-width: 720px;
}
.empty-hero h1 {
  margin: 16px 0 14px;
  font-family: var(--serif);
  font-size: clamp(28px, 4vw, 44px);
  line-height: 1.4;
}
.empty-hero p {
  color: var(--muted);
  font-size: 13px;
}
.about-mini p {
  margin: 0;
  color: var(--muted);
  font-size: 12px;
  line-height: 1.9;
}
.tech-tags {
  display: flex;
  flex-wrap: wrap;
  gap: 6px;
  margin-top: 14px;
}
.tech-tags span {
  padding: 3px 8px;
  color: var(--ink-soft);
  border: 1px solid var(--line);
  font-family: var(--mono);
  font-size: 9px;
}
@keyframes shimmer {
  from { background-position: 200% 0; }
  to { background-position: -200% 0; }
}
</style>
