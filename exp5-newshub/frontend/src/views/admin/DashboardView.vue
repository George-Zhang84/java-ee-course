<template>
  <div>
    <div class="stat-grid">
      <div class="stat-card">
        <small>新闻总量</small>
        <strong>{{ formatNumber(data.newsTotal) }}</strong>
        <div class="trend">今日新增 {{ formatNumber(data.todayNew) }} 条</div>
      </div>
      <div class="stat-card gold">
        <small>累计阅读</small>
        <strong>{{ formatNumber(data.totalViews) }}</strong>
        <div class="trend">收藏 {{ formatNumber(data.favoriteTotal) }} · 图片 {{ formatNumber(data.imageCount) }}</div>
      </div>
      <div class="stat-card ink">
        <small>新闻源 / 用户</small>
        <strong>{{ data.sourceCount || 0 }} / {{ data.userTotal || 0 }}</strong>
        <div class="trend">启用的抓取源 / 注册用户</div>
      </div>
      <div class="stat-card green">
        <small>运行中任务</small>
        <strong>{{ metrics.runningTasks || 0 }}</strong>
        <div class="trend">抓取线程活跃 {{ activeThreads }} · 队列 {{ queueDepth }}</div>
      </div>
    </div>

    <div class="dashboard-grid">
      <div class="panel">
        <div class="panel-head">
          <div>
            <h3>近 7 天入库趋势</h3>
            <small>按新闻创建时间统计</small>
          </div>
          <span class="muted" style="font-size: 11px">20s 自动刷新</span>
        </div>
        <div ref="trendEl" class="chart" />
      </div>
      <div class="panel">
        <div class="panel-head">
          <div>
            <h3>分类分布</h3>
            <small>当前各分类新闻量</small>
          </div>
        </div>
        <div ref="categoryEl" class="chart" />
      </div>
    </div>

    <div class="dashboard-grid">
      <div class="panel">
        <div class="panel-head">
          <div>
            <h3>最近抓取任务</h3>
            <small>点击任务编号查看条目与日志</small>
          </div>
          <router-link to="/admin/tasks" class="more">全部任务 <el-icon><ArrowRight /></el-icon></router-link>
        </div>
        <el-table :data="data.recentTasks || []" size="small" class="admin-table" @row-click="openTask">
          <el-table-column prop="taskNo" label="任务" width="152">
            <template #default="{ row }">
              <span style="font-family: var(--mono); font-size: 9px">{{ row.taskNo }}</span>
              <div class="muted" style="font-size: 9px">
                {{ modeLabel(row.mode) }}<template v-if="row.mode !== 'RETRY'"> · {{ triggerLabel(row.triggerType) }}</template>
              </div>
            </template>
          </el-table-column>
          <el-table-column prop="sourceName" label="新闻源" min-width="118" show-overflow-tooltip />
          <el-table-column label="状态" width="82">
            <template #default="{ row }"><StatusTag :status="row.status" /></template>
          </el-table-column>
          <el-table-column label="新增/失败" width="88">
            <template #default="{ row }">
              <span style="color: var(--red)">{{ row.insertedCount || 0 }}</span>
              / {{ row.failedCount || 0 }}
            </template>
          </el-table-column>
          <el-table-column label="开始" width="92">
            <template #default="{ row }">{{ formatShort(row.startTime) }}</template>
          </el-table-column>
        </el-table>
      </div>

      <div class="panel">
        <div class="panel-head">
          <div>
            <h3>快捷操作</h3>
            <small>常用入口</small>
          </div>
        </div>
        <div class="quick-actions">
          <router-link to="/admin/tasks" class="quick-card">
            <el-icon><VideoPlay /></el-icon>
            <div><strong>启动抓取</strong><span>全量或增量</span></div>
          </router-link>
          <router-link to="/admin/sources" class="quick-card">
            <el-icon><Document /></el-icon>
            <div><strong>配置新闻源</strong><span>选择器 / 限速</span></div>
          </router-link>
          <router-link to="/admin/monitor" class="quick-card">
            <el-icon><Monitor /></el-icon>
            <div><strong>线程池监控</strong><span>实时队列与活跃线程</span></div>
          </router-link>
        </div>
        <div class="source-volume">
          <div class="panel-head" style="margin-bottom: 8px">
            <h3 style="font-size: 14px">各源入库量</h3>
          </div>
          <div ref="sourceEl" class="chart" style="height: 190px" />
        </div>
      </div>
    </div>
  </div>
</template>

<script setup>
import { computed, nextTick, onBeforeUnmount, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import * as echarts from 'echarts'
import { ArrowRight, Document, Monitor, VideoPlay } from '@element-plus/icons-vue'
import { adminApi } from '@/api'
import { formatNumber, formatShort } from '@/utils/format'
import StatusTag from '@/components/StatusTag.vue'

const router = useRouter()
const data = ref({})
const metrics = ref({})
const trendEl = ref(null)
const categoryEl = ref(null)
const sourceEl = ref(null)
let trendChart = null
let categoryChart = null
let sourceChart = null
let timer = null

const activeThreads = computed(() => (metrics.value.pools || []).reduce((sum, pool) => sum + (pool.activeCount || 0), 0))
const queueDepth = computed(() => (metrics.value.pools || []).reduce((sum, pool) => sum + (pool.queueSize || 0), 0))

function modeLabel (mode) {
  return { FULL: '全量', INCREMENTAL: '增量', RETRY: '断点续爬' }[mode] || mode
}

function triggerLabel (trigger) {
  return { MANUAL: '手动', SCHEDULED: '定时', RESUME: '续爬' }[trigger] || trigger
}

async function load () {
  const [dashboard, metric] = await Promise.all([adminApi.dashboard(), adminApi.metrics()])
  data.value = dashboard
  metrics.value = metric
  await nextTick()
  renderCharts()
}

function renderCharts () {
  if (trendEl.value) {
    trendChart = trendChart || echarts.init(trendEl.value)
    const trend = data.value.trend || []
    trendChart.setOption({
      grid: { left: 8, right: 12, top: 24, bottom: 4, containLabel: true },
      tooltip: { trigger: 'axis' },
      xAxis: {
        type: 'category',
        data: trend.map((point) => point.date.slice(5)),
        axisLine: { lineStyle: { color: 'rgba(27,23,20,.15)' } },
        axisTick: { show: false },
        axisLabel: { fontSize: 10, color: '#82776a' }
      },
      yAxis: {
        type: 'value',
        splitLine: { lineStyle: { color: 'rgba(27,23,20,.08)' } },
        axisLabel: { fontSize: 10, color: '#82776a' }
      },
      series: [{
        type: 'line',
        smooth: true,
        symbol: 'circle',
        symbolSize: 5,
        data: trend.map((point) => point.count),
        lineStyle: { color: '#a6192e', width: 2 },
        itemStyle: { color: '#a6192e' },
        areaStyle: {
          color: new echarts.graphic.LinearGradient(0, 0, 0, 1, [
            { offset: 0, color: 'rgba(166,25,46,.24)' },
            { offset: 1, color: 'rgba(166,25,46,0)' }
          ])
        }
      }]
    })
  }

  if (categoryEl.value) {
    categoryChart = categoryChart || echarts.init(categoryEl.value)
    const stats = data.value.categoryStats || []
    categoryChart.setOption({
      tooltip: { trigger: 'item' },
      legend: { bottom: 0, icon: 'square', itemWidth: 8, itemHeight: 8, textStyle: { fontSize: 10, color: '#82776a' } },
      series: [{
        type: 'pie',
        radius: ['46%', '68%'],
        center: ['50%', '43%'],
        avoidLabelOverlap: true,
        itemStyle: { borderColor: '#fffdf8', borderWidth: 3 },
        label: { show: false },
        data: stats.map((item) => ({
          value: item.count,
          name: item.name,
          itemStyle: { color: item.color }
        }))
      }]
    })
  }

  if (sourceEl.value) {
    sourceChart = sourceChart || echarts.init(sourceEl.value)
    const stats = data.value.sourceStats || []
    sourceChart.setOption({
      grid: { left: 8, right: 16, top: 6, bottom: 0, containLabel: true },
      tooltip: { trigger: 'axis' },
      xAxis: { type: 'value', splitLine: { lineStyle: { color: 'rgba(27,23,20,.08)' } }, axisLabel: { fontSize: 9, color: '#82776a' } },
      yAxis: {
        type: 'category',
        data: stats.map((item) => item.name.replace('重庆大学 · ', '')),
        axisLine: { show: false },
        axisTick: { show: false },
        axisLabel: { fontSize: 10, color: '#3d3630' }
      },
      series: [{
        type: 'bar',
        data: stats.map((item) => item.count),
        barWidth: 12,
        itemStyle: { color: '#1b1714' },
        emphasis: { itemStyle: { color: '#a6192e' } }
      }]
    })
  }
}

function openTask (row) {
  router.push(`/admin/tasks/${row.id}`)
}

function resize () {
  trendChart?.resize()
  categoryChart?.resize()
  sourceChart?.resize()
}

onMounted(async () => {
  await load()
  window.addEventListener('resize', resize)
  timer = setInterval(load, 20000)
})
onBeforeUnmount(() => {
  clearInterval(timer)
  window.removeEventListener('resize', resize)
  trendChart?.dispose()
  categoryChart?.dispose()
  sourceChart?.dispose()
})
</script>

<style scoped>
.quick-actions {
  display: flex;
  flex-direction: column;
  gap: 8px;
}
.quick-card {
  display: flex;
  align-items: center;
  gap: 12px;
  padding: 12px 14px;
  border: 1px solid var(--line);
  transition: all 0.2s ease;
}
.quick-card:hover {
  border-color: var(--red);
  background: var(--red-soft);
}
.quick-card .el-icon {
  color: var(--red);
  font-size: 20px;
}
.quick-card strong {
  display: block;
  font-family: var(--serif);
  font-size: 14px;
  font-weight: 600;
}
.quick-card span {
  color: var(--muted);
  font-size: 10px;
}
.source-volume {
  margin-top: 14px;
  padding-top: 12px;
  border-top: 1px solid var(--line);
}
</style>
