<template>
  <div class="public-shell">
    <SiteHeader />
    <main class="public-main">
      <router-view v-slot="{ Component }">
        <transition name="fade-up" mode="out-in">
          <component :is="Component" />
        </transition>
      </router-view>
    </main>
    <SiteFooter />
    <transition name="fade">
      <button v-if="showTop" class="back-top" aria-label="返回顶部" @click="toTop">
        <el-icon><Top /></el-icon>
      </button>
    </transition>
  </div>
</template>

<script setup>
import { onBeforeUnmount, onMounted, ref } from 'vue'
import SiteHeader from '@/components/SiteHeader.vue'
import SiteFooter from '@/components/SiteFooter.vue'

const showTop = ref(false)
function onScroll () {
  showTop.value = window.scrollY > 640
}
function toTop () {
  window.scrollTo({ top: 0, behavior: 'smooth' })
}
onMounted(() => window.addEventListener('scroll', onScroll, { passive: true }))
onBeforeUnmount(() => window.removeEventListener('scroll', onScroll))
</script>
