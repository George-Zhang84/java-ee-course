<template>
  <div>
    <section class="page-hero">
      <div class="container">
        <span class="eyebrow">Search</span>
        <h1>搜索新闻</h1>
        <p>在已入库新闻的标题与摘要中检索，支持分类过滤与分页。搜索走 MySQL 参数化查询，不拼接 SQL。</p>
        <div class="search-box">
          <el-input
            v-model="keyword"
            placeholder="输入关键词，例如：重庆大学、Science、开学典礼…"
            clearable
            @keyup.enter="search"
          />
          <button class="search-submit" @click="search">检索</button>
        </div>
      </div>
    </section>

    <section class="section" style="padding-top: 20px">
      <div class="container">
        <div v-if="searched" class="list-toolbar">
          <span class="count">
            关键词 <strong>{{ activeKeyword }}</strong> · 共 {{ total }} 条结果
          </span>
          <span class="muted" style="font-size: 11px">按发布时间倒序</span>
        </div>

        <div v-if="loading" class="news-list">
          <div v-for="i in 4" :key="i" class="row-skeleton" />
        </div>
        <div v-else-if="list.length" class="news-list">
          <NewsRow v-for="item in list" :key="item.id" :news="item" />
        </div>
        <EmptyState
          v-else-if="searched"
          title="没有找到相关新闻"
          text="换一个关键词，或缩短检索词再试一次。"
          mark="搜"
        />
        <EmptyState
          v-else
          title="输入关键词开始检索"
          text="也可以从首页的分类与热榜进入。"
          mark="检"
        />

        <div v-if="searched && total > size" class="pagination-wrap">
          <el-pagination
            background
            layout="prev, pager, next"
            :total="total"
            :page-size="size"
            :current-page="page"
            @current-change="changePage"
          />
        </div>
      </div>
    </section>
  </div>
</template>

<script setup>
import { onMounted, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { newsApi } from '@/api'
import NewsRow from '@/components/NewsRow.vue'
import EmptyState from '@/components/EmptyState.vue'

const route = useRoute()
const router = useRouter()
const keyword = ref(route.query.keyword || '')
const activeKeyword = ref(route.query.keyword || '')
const list = ref([])
const total = ref(0)
const page = ref(1)
const size = 10
const loading = ref(false)
const searched = ref(Boolean(route.query.keyword))

async function load () {
  if (!activeKeyword.value) {
    list.value = []
    total.value = 0
    return
  }
  loading.value = true
  try {
    const data = await newsApi.page({
      page: page.value,
      size,
      keyword: activeKeyword.value,
      sort: 'latest'
    })
    list.value = data.list
    total.value = data.total
    searched.value = true
  } finally {
    loading.value = false
  }
}

function search () {
  const value = keyword.value.trim()
  if (!value) return
  page.value = 1
  router.push({ name: 'search', query: { keyword: value } })
}

function changePage (next) {
  page.value = next
  load()
  window.scrollTo({ top: 320, behavior: 'smooth' })
}

watch(() => route.query.keyword, (value) => {
  activeKeyword.value = value || ''
  keyword.value = value || ''
  page.value = 1
  load()
})

onMounted(load)
</script>

<style scoped>
.row-skeleton {
  height: 160px;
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
