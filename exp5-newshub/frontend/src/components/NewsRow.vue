<template>
  <article class="news-row" @click="open">
    <div class="thumb">
      <img
        v-if="news.coverImage && !imageError"
        :src="news.coverImage"
        :alt="news.title"
        loading="lazy"
        @error="imageError = true"
      />
      <div v-else class="thumb-placeholder">NEWS</div>
    </div>
    <div class="body">
      <div class="meta">
        <span
          v-if="news.categoryName"
          class="cat-text"
          :style="{ color: news.categoryColor || 'var(--red)' }"
        >{{ news.categoryName }}</span>
        <span>{{ formatDate(news.publishTime) }}</span>
        <span>·</span>
        <span>{{ news.origin || news.sourceName }}</span>
      </div>
      <h3>{{ news.title }}</h3>
      <p v-if="news.summary" class="summary">{{ news.summary }}</p>
      <div class="meta">
        <span>{{ formatNumber(news.viewCount) }} 阅读</span>
        <span>·</span>
        <span>{{ news.wordCount || 0 }} 字</span>
        <span v-if="news.favorited" class="text-red">· 已收藏</span>
      </div>
    </div>
  </article>
</template>

<script setup>
import { ref, watch } from 'vue'
import { useRouter } from 'vue-router'
import { formatDate, formatNumber } from '@/utils/format'

const props = defineProps({
  news: { type: Object, required: true }
})
const router = useRouter()
const imageError = ref(false)
watch(() => props.news.id, () => { imageError.value = false })

function open () {
  router.push(`/news/${props.news.id}`)
}
</script>
