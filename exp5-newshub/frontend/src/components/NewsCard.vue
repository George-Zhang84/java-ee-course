<template>
  <article class="news-card" :class="{ compact }" @click="open">
    <div class="thumb">
      <img
        v-if="news.coverImage && !imageError"
        :src="news.coverImage"
        :alt="news.title"
        loading="lazy"
        @error="imageError = true"
      />
      <div v-else class="thumb-placeholder">NEWS</div>
      <span v-if="news.categoryName" class="cat-badge" :style="{ background: news.categoryColor || 'var(--red)' }">
        {{ news.categoryName }}
      </span>
    </div>
    <div class="body">
      <div class="meta">
        <span>{{ formatDate(news.publishTime) }}</span>
        <span>·</span>
        <span>{{ news.origin || news.sourceName || '重庆大学' }}</span>
      </div>
      <h3>{{ news.title }}</h3>
      <p v-if="news.summary" class="summary">{{ news.summary }}</p>
      <div class="foot">
        <span>{{ news.wordCount || 0 }} 字</span>
        <span class="read">
          <el-icon><View /></el-icon>
          {{ formatNumber(news.viewCount) }}
        </span>
      </div>
    </div>
  </article>
</template>

<script setup>
import { ref, watch } from 'vue'
import { useRouter } from 'vue-router'
import { View } from '@element-plus/icons-vue'
import { formatDate, formatNumber } from '@/utils/format'

const props = defineProps({
  news: { type: Object, required: true },
  compact: { type: Boolean, default: false }
})
const router = useRouter()
const imageError = ref(false)

watch(() => props.news.id, () => { imageError.value = false })

function open () {
  router.push(`/news/${props.news.id}`)
}
</script>
