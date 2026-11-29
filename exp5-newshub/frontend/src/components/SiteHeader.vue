<template>
  <header class="site-header" :class="{ scrolled }">
    <div class="container header-inner">
      <router-link to="/" class="brand" aria-label="NewsHub 首页">
        <span class="brand-mark">NH</span>
        <span class="brand-text">
          <strong>NewsHub</strong>
          <small>重庆大学 · 新闻聚合</small>
        </span>
      </router-link>

      <nav class="main-nav" aria-label="主导航">
        <router-link to="/" class="nav-link" :class="{ active: isHome }">首页</router-link>
        <router-link
          v-for="cat in navCategories"
          :key="cat.code"
          :to="`/category/${cat.code}`"
          class="nav-link"
          :class="{ active: route.params.code === cat.code }"
        >{{ cat.name }}</router-link>
        <router-link to="/hot" class="nav-link" :class="{ active: route.name === 'hot' }">热榜</router-link>
        <router-link to="/crawl-status" class="nav-link" :class="{ active: route.name === 'crawl-status' }">抓取动态</router-link>
      </nav>

      <div class="header-actions">
        <div class="header-search">
          <el-input
            v-model="keyword"
            placeholder="搜索新闻…"
            :prefix-icon="Search"
            clearable
            @keyup.enter="goSearch"
          />
        </div>

        <el-dropdown v-if="user.isLoggedIn" trigger="click" @command="handleCommand">
          <button class="user-chip" aria-label="用户菜单">
            <span class="user-avatar">{{ avatarText }}</span>
            <span class="user-name">{{ user.displayName }}</span>
            <el-icon :size="12"><ArrowDown /></el-icon>
          </button>
          <template #dropdown>
            <el-dropdown-menu>
              <el-dropdown-item command="favorites" :icon="Star">我的收藏</el-dropdown-item>
              <el-dropdown-item v-if="user.isAdmin" command="admin" :icon="Setting">管理后台</el-dropdown-item>
              <el-dropdown-item command="logout" divided :icon="SwitchButton">退出登录</el-dropdown-item>
            </el-dropdown-menu>
          </template>
        </el-dropdown>
        <router-link v-else to="/login" class="login-link">登录</router-link>

        <button class="icon-btn mobile-toggle" aria-label="打开菜单" @click="mobileOpen = !mobileOpen">
          <el-icon :size="18"><Menu /></el-icon>
        </button>
      </div>
    </div>

    <transition name="fade">
      <nav v-if="mobileOpen" class="mobile-nav" aria-label="移动端导航">
        <router-link to="/" @click="mobileOpen = false">首页</router-link>
        <router-link
          v-for="cat in navCategories"
          :key="cat.code"
          :to="`/category/${cat.code}`"
          @click="mobileOpen = false"
        >{{ cat.name }}</router-link>
        <router-link to="/hot" @click="mobileOpen = false">热榜</router-link>
        <router-link to="/crawl-status" @click="mobileOpen = false">抓取动态</router-link>
        <router-link v-if="user.isLoggedIn" to="/favorites" @click="mobileOpen = false">我的收藏</router-link>
        <router-link v-if="user.isAdmin" to="/admin" @click="mobileOpen = false">管理后台</router-link>
      </nav>
    </transition>
  </header>
</template>

<script setup>
import { computed, onBeforeUnmount, onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { ArrowDown, Menu, Search, Setting, Star, SwitchButton } from '@element-plus/icons-vue'
import { categoryApi } from '@/api'
import { useUserStore } from '@/stores/user'

const router = useRouter()
const route = useRoute()
const user = useUserStore()

const keyword = ref(route.query.keyword || '')
const mobileOpen = ref(false)
const scrolled = ref(false)
const navCategories = ref([])

async function loadCategories () {
  try {
    navCategories.value = await categoryApi.list()
  } catch {
    // 导航失败不阻塞页面；首页仍可通过分类接口重试
  }
}

function onCategoriesChanged () {
  loadCategories()
}

const isHome = computed(() => route.name === 'home')
const avatarText = computed(() => (user.displayName || 'U').slice(0, 1).toUpperCase())

function goSearch () {
  const value = keyword.value.trim()
  if (!value) return
  mobileOpen.value = false
  router.push({ name: 'search', query: { keyword: value } })
}

async function handleCommand (command) {
  if (command === 'favorites') router.push('/favorites')
  else if (command === 'admin') router.push('/admin')
  else if (command === 'logout') {
    await user.logout()
    ElMessage.success('已退出登录')
    if (route.path.startsWith('/admin') || route.meta.requiresAuth) router.push('/')
  }
}

function onScroll () {
  scrolled.value = window.scrollY > 8
}
onMounted(() => {
  loadCategories()
  window.addEventListener('newshub:categories-changed', onCategoriesChanged)
  window.addEventListener('scroll', onScroll, { passive: true })
})
onBeforeUnmount(() => {
  window.removeEventListener('newshub:categories-changed', onCategoriesChanged)
  window.removeEventListener('scroll', onScroll)
})
</script>
