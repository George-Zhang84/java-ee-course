<template>
  <div>
    <section class="page-hero">
      <div class="container">
        <span class="eyebrow">Most Read</span>
        <h1>热榜</h1>
        <p>按阅读量与收藏量综合排序，观察校园新闻的注意力流向。数据每次访问实时计算，前端不缓存。</p>
      </div>
    </section>

    <section class="section" style="padding-top: 20px">
      <div class="container">
        <div class="list-toolbar">
          <span class="count">共 <strong>{{ list.length }}</strong> 条热榜新闻</span>
          <span class="muted" style="font-size: 11px; letter-spacing: 0.08em">按阅读量 · 收藏量 · 发布时间排序</span>
        </div>

        <div v-if="loading" class="rank-list">
          <div v-for="i in 6" :key="i" class="rank-skeleton" />
        </div>
        <div v-else-if="list.length" class="rank-list">
          <div v-for="(item, index) in list" :key="item.id" class="rank-row" @click="open(item)">
            <div class="rank-number">{{ String(index + 1).padStart(2, '0') }}</div>
            <div>
              <div class="rank-title">{{ item.title }}</div>
              <div class="rank-meta">
                {{ item.categoryName }} · {{ item.origin || item.sourceName }} · {{ formatDate(item.publishTime) }}
              </div>
            </div>
            <div class="rank-views">
              <strong>{{ formatNumber(item.viewCount) }}</strong>
              阅读 · {{ formatNumber(item.favoriteCount) }} 收藏
            </div>
          </div>
        </div>
        <EmptyState v-else title="还没有热榜数据" text="先抓取一些新闻，阅读量积累后这里会自动更新。" />
      </div>
    </section>
  </div>
</template>

<script setup>
import { onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { newsApi } from '@/api'
import { formatDate, formatNumber } from '@/utils/format'
import EmptyState from '@/components/EmptyState.vue'

const router = useRouter()
const loading = ref(true)
const list = ref([])

onMounted(async () => {
  try {
    list.value = await newsApi.hot(20)
  } finally {
    loading.value = false
  }
})

function open (item) {
  router.push(`/news/${item.id}`)
}
</script>

<style scoped>
.rank-skeleton {
  height: 96px;
  margin-bottom: 1px;
  background: linear-gradient(90deg, var(--paper-deep), #f8f4ec, var(--paper-deep));
  background-size: 200% 100%;
  animation: shimmer 1.4s infinite;
}
@keyframes shimmer {
  from { background-position: 200% 0; }
  to { background-position: -200% 0; }
}
</style>
