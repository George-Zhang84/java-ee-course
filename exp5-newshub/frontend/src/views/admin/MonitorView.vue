<template>
  <div>
    <div class="stat-grid">
      <div class="stat-card">
        <small>运行中任务</small>
        <strong>{{ metrics.runningTasks || 0 }}</strong>
        <div class="trend">进程启动 {{ metrics.uptimeSeconds || 0 }} 秒</div>
      </div>
      <div class="stat-card gold">
        <small>累计抓取</small>
        <strong>{{ formatNumber(metrics.totalFetched) }}</strong>
        <div class="trend">解析 {{ formatNumber(metrics.totalParsed) }} · 失败 {{ formatNumber(metrics.totalFailed) }}</div>
      </div>
      <div class="stat-card ink">
        <small>图片本地化</small>
        <strong>{{ formatNumber(metrics.imagesLocalized) }}</strong>
        <div class="trend">新闻总量 {{ formatNumber(metrics.newsTotal) }}</div>
      </div>
      <div class="stat-card green">
        <small>JVM Heap</small>
        <strong>{{ metrics.jvmHeapUsedMb || 0 }} MB</strong>
        <div class="trend">上限 {{ metrics.jvmHeapMaxMb || 0 }} MB · CPU {{ metrics.systemCpuLoad || 0 }}%</div>
      </div>
    </div>

    <div class="panel" style="margin-top: 18px">
      <div class="panel-head">
        <div>
          <h3>流水线实时曲线</h3>
          <small>每 2 秒采样 · 最近 60 秒</small>
        </div>
        <span class="live-state"><span class="live-dot" /> LIVE</span>
      </div>
      <div ref="chartEl" class="chart" style="height: 300px" />
    </div>

    <div class="monitor-grid" style="margin-top: 18px">
      <div v-for="pool in metrics.pools || []" :key="pool.key" class="pool-card">
        <div class="head">
          <h4>{{ pool.name }}</h4>
          <span>{{ pool.key }}</span>
        </div>
        <div class="usage-bar"><span :style="{ width: `${pool.usagePercent || 0}%` }" /></div>
        <div class="pool-numbers">
          <div><strong>{{ pool.activeCount }}</strong><small>活跃</small></div>
          <div><strong>{{ pool.poolSize }}</strong><small>线程</small></div>
          <div><strong>{{ pool.queueSize }}</strong><small>排队</small></div>
        </div>
        <div class="pool-config">
          core {{ pool.coreSize }} · max {{ pool.maxSize }} · queue {{ pool.queueCapacity }}
          <br />已完成 {{ pool.completedTaskCount }} · 峰值 {{ pool.largestPoolSize }}
        </div>
      </div>
    </div>

    <div class="monitor-grid" style="margin-top: 18px; grid-template-columns: 1.2fr 1fr">
      <div class="panel">
        <div class="panel-head">
          <h3>线程池设计说明</h3>
          <small>Why it works</small>
        </div>
        <div class="design-list">
          <div>
            <b>有界队列 + CallerRunsPolicy</b>
            <p>队列满时让提交者自己执行，抓取生产端自然降速，形成反压；不用无界队列，避免 OOM。</p>
          </div>
          <div>
            <b>IO 与 CPU 分离</b>
            <p>详情抓取是 IO 密集（core 4 / max 8），解析入库是 CPU 密集（按核数 × 2 上限），互不阻塞。</p>
          </div>
          <div>
            <b>域名令牌桶</b>
            <p>Guava RateLimiter 按 host 共享，具体页面 QPS 上限由源配置决定；图片使用独立桶，避免拖慢正文抓取。</p>
          </div>
          <div>
            <b>可恢复</b>
            <p>crawl_item 按 URL 记录状态，任务中断后只重跑 PENDING/FAILED 条目；taskId 贯穿全部日志。</p>
          </div>
        </div>
      </div>
      <div class="panel">
        <div class="panel-head">
          <h3>运行环境</h3>
          <small>Runtime</small>
        </div>
        <div class="runtime-row"><span>操作系统</span><strong>{{ platform }}</strong></div>
        <div class="runtime-row"><span>可用 CPU</span><strong>{{ metrics.availableProcessors || '—' }} 核</strong></div>
        <div class="runtime-row"><span>JVM Heap 使用</span><strong>{{ metrics.jvmHeapUsedMb || 0 }} / {{ metrics.jvmHeapMaxMb || 0 }} MB</strong></div>
        <div class="runtime-row"><span>系统 CPU 负载</span><strong>{{ metrics.systemCpuLoad || 0 }}%</strong></div>
        <div class="runtime-row"><span>指标时间</span><strong>{{ metrics.generatedAt || '—' }}</strong></div>
        <div class="runtime-note">
          Actuator 同时暴露 /actuator/metrics 与 /actuator/prometheus，
          可接入 Prometheus + Grafana 做长期观测。
        </div>
      </div>
    </div>
  </div>
</template>

<script setup>
import { computed, nextTick, onBeforeUnmount, onMounted, ref } from 'vue'
import * as echarts from 'echarts'
import { adminApi } from '@/api'
import { formatNumber } from '@/utils/format'

const metrics = ref({})
const chartEl = ref(null)
let chart = null
let timer = null
const history = []
const platform = computed(() => metrics.value.osName || '—')

function pushHistory (data) {
  const pools = data.pools || []
  const fetchPool = pools.find((pool) => pool.key === 'fetch') || {}
  const parsePool = pools.find((pool) => pool.key === 'parse') || {}
  history.push({
    time: (data.generatedAt || '').slice(11),
    fetchActive: fetchPool.activeCount || 0,
    fetchQueue: fetchPool.queueSize || 0,
    parseActive: parsePool.activeCount || 0,
    parseQueue: parsePool.queueSize || 0
  })
  if (history.length > 30) history.shift()
}

function renderChart () {
  if (!chartEl.value) return
  chart = chart || echarts.init(chartEl.value)
  chart.setOption({
    grid: { left: 12, right: 16, top: 30, bottom: 4, containLabel: true },
    legend: {
      top: 0,
      right: 0,
      icon: 'roundRect',
      itemWidth: 10,
      itemHeight: 3,
      textStyle: { fontSize: 10, color: '#82776a' }
    },
    tooltip: { trigger: 'axis' },
    xAxis: {
      type: 'category',
      data: history.map((point) => point.time),
      axisLine: { lineStyle: { color: 'rgba(27,23,20,.15)' } },
      axisTick: { show: false },
      axisLabel: { fontSize: 9, color: '#82776a' }
    },
    yAxis: {
      type: 'value',
      splitLine: { lineStyle: { color: 'rgba(27,23,20,.08)' } },
      axisLabel: { fontSize: 9, color: '#82776a' }
    },
    series: [
      { name: '抓取活跃', type: 'line', smooth: true, showSymbol: false, data: history.map((p) => p.fetchActive), lineStyle: { color: '#a6192e', width: 2 }, itemStyle: { color: '#a6192e' } },
      { name: '抓取队列', type: 'line', smooth: true, showSymbol: false, data: history.map((p) => p.fetchQueue), lineStyle: { color: '#b58a4a', width: 1.5 }, itemStyle: { color: '#b58a4a' } },
      { name: '解析活跃', type: 'line', smooth: true, showSymbol: false, data: history.map((p) => p.parseActive), lineStyle: { color: '#1f4e79', width: 2 }, itemStyle: { color: '#1f4e79' } },
      { name: '解析队列', type: 'line', smooth: true, showSymbol: false, data: history.map((p) => p.parseQueue), lineStyle: { color: '#3f6b4f', width: 1.5 }, itemStyle: { color: '#3f6b4f' } }
    ]
  })
}

async function load () {
  try {
    metrics.value = await adminApi.metrics()
    pushHistory(metrics.value)
    await nextTick()
    renderChart()
  } catch {
    // http 层已提示
  }
}

function resize () {
  chart?.resize()
}

onMounted(async () => {
  await load()
  window.addEventListener('resize', resize)
  timer = setInterval(load, 2000)
})
onBeforeUnmount(() => {
  clearInterval(timer)
  window.removeEventListener('resize', resize)
  chart?.dispose()
})
</script>

<style scoped>
.live-state {
  display: flex;
  align-items: center;
  gap: 7px;
  color: #3f6b4f;
  font-family: var(--mono);
  font-size: 10px;
  letter-spacing: 0.12em;
}
.pool-config {
  padding-top: 10px;
  border-top: 1px dashed var(--line);
  color: var(--muted);
  font-family: var(--mono);
  font-size: 9px;
  line-height: 1.7;
}
.design-list {
  display: flex;
  flex-direction: column;
  gap: 14px;
}
.design-list b {
  font-family: var(--serif);
  font-size: 13px;
  font-weight: 600;
}
.design-list p {
  margin: 4px 0 0;
  color: var(--muted);
  font-size: 11px;
  line-height: 1.8;
}
.runtime-row {
  display: flex;
  justify-content: space-between;
  gap: 16px;
  padding: 9px 0;
  border-bottom: 1px dashed var(--line);
  font-size: 12px;
}
.runtime-row span {
  color: var(--muted);
}
.runtime-row strong {
  font-weight: 500;
}
.runtime-note {
  margin-top: 14px;
  color: var(--muted);
  font-size: 10px;
  line-height: 1.8;
}
</style>
