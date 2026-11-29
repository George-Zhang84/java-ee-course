<template>
  <div>
    <section class="page-hero">
      <div class="container">
        <span class="eyebrow">Crawler Pulse</span>
        <h1>抓取动态</h1>
        <p>
          公开的抓取运行状态：累计入库、今日新增、最近任务与流水线策略。
          线程池与 JVM 细节只在管理后台可见，避免暴露内部资源信息。
        </p>
      </div>
    </section>

    <section class="section" style="padding-top: 26px">
      <div class="container">
        <div class="status-grid">
          <div class="status-card">
            <strong>{{ formatNumber(data.newsTotal) }}</strong>
            <span>累计入库新闻</span>
          </div>
          <div class="status-card">
            <strong class="accent">{{ formatNumber(data.todayNew) }}</strong>
            <span>今日新增</span>
          </div>
          <div class="status-card">
            <strong>{{ formatNumber(data.imageCount) }}</strong>
            <span>本地化图片</span>
          </div>
          <div class="status-card">
            <strong>{{ formatNumber(data.totalViews) }}</strong>
            <span>累计阅读</span>
          </div>
        </div>

        <div class="pulse-head">
          <div>
            <span class="eyebrow">Pipeline</span>
            <h2>一条新闻如何进入 NewsHub</h2>
          </div>
          <div class="live-state" :class="{ running: data.runningTaskCount }">
            <span class="live-dot" />
            {{ data.runningTaskCount ? `${data.runningTaskCount} 个任务运行中` : '当前空闲' }}
          </div>
        </div>

        <div class="pipeline">
          <div v-for="(step, index) in steps" :key="step.title" class="pipeline-step">
            <small>0{{ index + 1 }}</small>
            <h4>{{ step.title }}</h4>
            <p>{{ step.text }}</p>
          </div>
        </div>

        <div class="crawl-columns">
          <div class="panel">
            <div class="panel-head">
              <h3>最近任务</h3>
              <small>自动刷新 10s</small>
            </div>
            <div v-if="data.recentTasks?.length" class="task-timeline">
              <div v-for="task in data.recentTasks" :key="task.id" class="timeline-row">
                <div>
                  <div class="no">{{ task.taskNo }}</div>
                  <StatusTag :status="task.status" kind="task" />
                </div>
                <div>
                  <div class="name">{{ task.sourceName }}</div>
                  <div class="muted" style="font-size: 10px">
                    新增 {{ task.insertedCount || 0 }} · 更新 {{ task.updatedCount || 0 }} · 失败 {{ task.failedCount || 0 }}
                  </div>
                </div>
                <div class="muted">{{ task.mode === 'INCREMENTAL' ? '增量' : task.mode === 'RETRY' ? '续爬' : '全量' }}</div>
                <div class="muted">{{ formatDate(task.startTime, true) }}</div>
              </div>
            </div>
            <div v-else class="empty-mini">还没有抓取任务记录</div>
          </div>

          <div class="policy panel">
            <div class="panel-head">
              <h3>礼貌抓取策略</h3>
              <small>Ethics</small>
            </div>
            <div class="policy-row">
              <span>单域名 QPS</span><strong>≤ {{ Number(data.pageQps || 1).toFixed(1) }}</strong>
            </div>
            <div class="policy-row">
              <span>失败重试</span><strong>指数退避 · 最多 2 次</strong>
            </div>
            <div class="policy-row">
              <span>增量停止</span><strong>连续 {{ data.incrementalThreshold || 15 }} 条已存在</strong>
            </div>
            <div class="policy-row">
              <span>图片</span><strong>仅正文 · 单篇最多 {{ data.maxImagesPerArticle || 4 }} 张</strong>
            </div>
            <div class="policy-row">
              <span>内容</span><strong>只抓公开页面 · XSS 白名单</strong>
            </div>
            <p class="policy-note">
              抓取目标只允许公网 http(s)，默认拒绝内网/回环地址，防止新闻源配置被当作 SSRF 入口。
              新闻版权归重庆大学及原作者所有。
            </p>
          </div>
        </div>
      </div>
    </section>
  </div>
</template>

<script setup>
import { onBeforeUnmount, onMounted, ref } from 'vue'
import { statsApi } from '@/api'
import { formatDate, formatNumber } from '@/utils/format'
import StatusTag from '@/components/StatusTag.vue'

const data = ref({})
const steps = [
  { title: '列表发现', text: '按配置选择器解析列表页，跟随下一页链接，增量模式自动停止。' },
  { title: '详情抓取', text: '独立 IO 线程池 + 域名令牌桶，失败按指数退避重试。' },
  { title: '解析清洗', text: 'Jsoup 提取标题/日期/正文，XSS 白名单清洗，图片异步本地化。' },
  { title: '幂等入库', text: 'URL MD5 唯一索引 + ON DUPLICATE KEY UPDATE，重复抓取不产生重复新闻。' }
]
let timer = null

async function load () {
  try {
    data.value = await statsApi.crawl()
  } catch {
    // http 层已提示
  }
}

onMounted(() => {
  load()
  timer = setInterval(load, 10000)
})
onBeforeUnmount(() => clearInterval(timer))
</script>

<style scoped>
.pulse-head {
  display: flex;
  align-items: flex-end;
  justify-content: space-between;
  gap: 20px;
  margin: 48px 0 20px;
}
.pulse-head h2 {
  margin: 8px 0 0;
  font-family: var(--serif);
  font-size: 30px;
}
.live-state {
  display: flex;
  align-items: center;
  gap: 8px;
  color: var(--muted);
  font-size: 11px;
  letter-spacing: 0.08em;
}
.live-state.running {
  color: #3f6b4f;
}
.crawl-columns {
  display: grid;
  grid-template-columns: minmax(0, 1.6fr) minmax(0, 1fr);
  gap: 18px;
  margin-top: 34px;
}
.policy-row {
  display: flex;
  justify-content: space-between;
  gap: 16px;
  padding: 10px 0;
  border-bottom: 1px dashed var(--line);
  font-size: 12px;
}
.policy-row span {
  color: var(--muted);
}
.policy-row strong {
  font-weight: 500;
  text-align: right;
}
.policy-note {
  margin: 16px 0 0;
  color: var(--muted);
  font-size: 11px;
  line-height: 1.9;
}
@media (max-width: 860px) {
  .crawl-columns {
    grid-template-columns: 1fr;
  }
}
</style>
