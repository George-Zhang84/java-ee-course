<template>
  <div>
    <section class="page-hero">
      <div class="container">
        <span class="eyebrow">My Reading</span>
        <h1>我的收藏</h1>
        <p>{{ user.displayName }}，这里保存了你标记过的新闻。收藏是账号维度的数据，换设备登录仍会保留。</p>
      </div>
    </section>

    <section class="section" style="padding-top: 20px">
      <div class="container">
        <div class="list-toolbar">
          <span class="count">共 <strong>{{ total }}</strong> 篇收藏</span>
          <span class="muted" style="font-size: 11px">按收藏时间倒序</span>
        </div>

        <div v-if="loading" class="favorite-list">
          <div v-for="i in 3" :key="i" class="row-skeleton" />
        </div>
        <div v-else-if="list.length" class="favorite-list">
          <div v-for="item in list" :key="item.id" class="favorite-item">
            <NewsRow :news="item" />
            <button class="remove-btn" aria-label="取消收藏" @click.stop="remove(item)">
              <el-icon><Delete /></el-icon>
              取消收藏
            </button>
          </div>
        </div>
        <EmptyState v-else title="还没有收藏" text="在新闻详情页点击「收藏文章」，就会出现在这里。" mark="藏">
          <router-link to="/" class="hero-cta" style="margin-top: 22px">去首页看看</router-link>
        </EmptyState>

        <div v-if="total > size" class="pagination-wrap">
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
import { onMounted, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Delete } from '@element-plus/icons-vue'
import { favoriteApi } from '@/api'
import { useUserStore } from '@/stores/user'
import NewsRow from '@/components/NewsRow.vue'
import EmptyState from '@/components/EmptyState.vue'

const user = useUserStore()
const list = ref([])
const total = ref(0)
const page = ref(1)
const size = 10
const loading = ref(true)

async function load () {
  loading.value = true
  try {
    const data = await favoriteApi.page({ page: page.value, size })
    list.value = data.list
    total.value = data.total
  } finally {
    loading.value = false
  }
}

async function remove (item) {
  try {
    await ElMessageBox.confirm('确定取消收藏这篇新闻吗？', '取消收藏', {
      confirmButtonText: '取消收藏',
      cancelButtonText: '保留',
      type: 'warning'
    })
  } catch {
    return
  }
  await favoriteApi.remove(item.id)
  ElMessage.success('已取消收藏')
  if (list.value.length === 1 && page.value > 1) page.value -= 1
  load()
}

function changePage (next) {
  page.value = next
  load()
  window.scrollTo({ top: 300, behavior: 'smooth' })
}

onMounted(load)
</script>

<style scoped>
.favorite-list {
  display: flex;
  flex-direction: column;
}
.favorite-item {
  position: relative;
  border-bottom: 1px solid var(--line);
}
.favorite-item :deep(.news-row) {
  border-bottom: 0;
  padding-right: 120px;
}
.remove-btn {
  position: absolute;
  top: 50%;
  right: 0;
  display: flex;
  align-items: center;
  gap: 5px;
  padding: 7px 12px;
  color: var(--muted);
  background: transparent;
  border: 1px solid var(--line);
  font-size: 11px;
  cursor: pointer;
  transform: translateY(-50%);
  transition: all 0.2s ease;
}
.remove-btn:hover {
  color: var(--red);
  border-color: var(--red);
}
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
@media (max-width: 560px) {
  .favorite-item :deep(.news-row) { padding-right: 0; }
  .remove-btn { position: static; transform: none; margin: 0 0 14px; }
}
</style>
