<template>
  <div class="hot-list">
    <div v-for="(item, index) in items" :key="item.id" class="hot-item" @click="open(item)">
      <span class="hot-rank">{{ String(index + 1).padStart(2, '0') }}</span>
      <div>
        <div class="hot-title">{{ item.title }}</div>
        <div class="hot-meta">{{ item.categoryName }} · {{ formatNumber(item.viewCount) }} 阅读</div>
      </div>
    </div>
    <div v-if="!items.length" class="empty-mini">暂无热榜数据</div>
  </div>
</template>

<script setup>
import { useRouter } from 'vue-router'
import { formatNumber } from '@/utils/format'

defineProps({
  items: { type: Array, default: () => [] }
})
const router = useRouter()
function open (item) {
  router.push(`/news/${item.id}`)
}
</script>
