<template>
  <div class="admin-shell">
    <aside class="admin-sidebar">
      <router-link to="/admin" class="brand">
        <span class="brand-mark">NH</span>
        <span class="brand-text">
          <strong>NewsHub</strong>
          <small>Console</small>
        </span>
      </router-link>

      <nav class="admin-nav">
        <router-link
          v-for="item in nav"
          :key="item.to"
          :to="item.to"
          :class="{ active: isActive(item) }"
        >
          <el-icon><component :is="item.icon" /></el-icon>
          {{ item.label }}
        </router-link>
      </nav>

      <div class="admin-sidebar-footer">
        <router-link to="/"><el-icon><HomeFilled /></el-icon> 返回前台</router-link>
        <a href="#" @click.prevent="logout"><el-icon><SwitchButton /></el-icon> 退出登录</a>
      </div>
    </aside>

    <main class="admin-main">
      <header class="admin-topbar">
        <div>
          <h1>{{ current.title }}</h1>
          <p>{{ current.subtitle }}</p>
        </div>
        <div class="admin-user">
          <span class="user-avatar">{{ avatar }}</span>
          <span>{{ user.displayName }}</span>
          <el-tag size="small" effect="plain" type="danger">ADMIN</el-tag>
        </div>
      </header>
      <router-view v-slot="{ Component }">
        <transition name="fade-up" mode="out-in">
          <component :is="Component" />
        </transition>
      </router-view>
    </main>
  </div>
</template>

<script setup>
import { computed } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import {
  CollectionTag, DataLine, Document, HomeFilled, List, Monitor, SwitchButton, Timer
} from '@element-plus/icons-vue'
import { useUserStore } from '@/stores/user'

const route = useRoute()
const router = useRouter()
const user = useUserStore()

const nav = [
  { to: '/admin', label: '仪表盘', icon: DataLine, match: 'admin-dashboard', title: '仪表盘', subtitle: '新闻存量、抓取趋势与运行状态' },
  { to: '/admin/sources', label: '新闻源配置', icon: Document, match: 'admin-sources', title: '新闻源配置', subtitle: 'CSS 选择器、分页、限速参数化；仅适配服务端 HTML 站点' },
  { to: '/admin/categories', label: '分类管理', icon: CollectionTag, match: 'admin-categories', title: '分类管理', subtitle: '分类编码、名称、颜色与排序；前台导航自动同步' },
  { to: '/admin/schedules', label: '定时任务', icon: Timer, match: 'admin-schedules', title: '定时任务', subtitle: '按新闻源配置 cron，自动创建增量抓取任务' },
  { to: '/admin/tasks', label: '抓取任务', icon: List, match: 'admin-tasks', title: '抓取任务', subtitle: '全量 / 增量 / 断点续爬 / 失败重试' },
  { to: '/admin/monitor', label: '线程监控', icon: Monitor, match: 'admin-monitor', title: '线程池监控', subtitle: '两级流水线、队列深度与 JVM 指标（2s 刷新）' }
]

const current = computed(() => {
  if (route.name === 'admin-task-detail') {
    return { title: '任务详情', subtitle: '条目级进度、失败原因与抓取日志' }
  }
  return nav.find((item) => item.match === route.name) || nav[0]
})

const avatar = computed(() => (user.displayName || 'A').slice(0, 1).toUpperCase())

function isActive (item) {
  if (item.match === 'admin-tasks') {
    return route.name === 'admin-tasks' || route.name === 'admin-task-detail'
  }
  return route.name === item.match
}

async function logout () {
  await user.logout()
  ElMessage.success('已退出登录')
  router.replace('/login')
}
</script>
