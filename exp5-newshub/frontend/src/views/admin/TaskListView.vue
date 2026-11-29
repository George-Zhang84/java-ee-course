<template>
  <div>
    <div class="panel" style="margin-bottom: 18px">
      <div class="panel-head">
        <div>
          <h3>抓取任务</h3>
          <small>全量会刷新已存在新闻；增量遇到已入库新闻会跳过并在连续命中后停止翻页</small>
        </div>
        <el-button type="primary" size="small" @click="openStart">
          <el-icon><VideoPlay /></el-icon> 新建抓取
        </el-button>
      </div>
      <div class="filter-bar">
        <el-select v-model="filters.status" placeholder="任务状态" clearable @change="reload">
          <el-option v-for="(meta, key) in TASK_STATUS" :key="key" :label="meta.label" :value="key" />
        </el-select>
        <el-select v-model="filters.sourceId" placeholder="新闻源" clearable @change="reload">
          <el-option v-for="source in sources" :key="source.id" :label="source.name" :value="source.id" />
        </el-select>
        <el-input v-model="filters.keyword" placeholder="任务编号 / 新闻源" clearable @keyup.enter="reload" />
        <el-button @click="reload">查询</el-button>
        <span class="spacer" />
        <span class="muted" style="font-size: 11px">运行中任务 3 秒自动刷新</span>
      </div>
    </div>

    <div class="panel">
      <el-table v-loading="loading" :data="tasks" class="admin-table" @row-click="openDetail">
        <el-table-column label="任务" width="190">
          <template #default="{ row }">
            <div class="task-no">{{ row.taskNo }}</div>
            <div class="muted" style="font-size: 10px">{{ modeLabel(row.mode) }} · {{ triggerLabel(row.triggerType) }}</div>
          </template>
        </el-table-column>
        <el-table-column prop="sourceName" label="新闻源" min-width="160" show-overflow-tooltip />
        <el-table-column label="状态" width="96">
          <template #default="{ row }"><StatusTag :status="row.status" /></template>
        </el-table-column>
        <el-table-column label="进度" min-width="170">
          <template #default="{ row }">
            <div class="task-progress">
              <el-progress :percentage="progress(row)" :stroke-width="4" :show-text="false" color="#a6192e" />
              <span class="muted" style="font-size: 10px">{{ progress(row) }}%</span>
            </div>
            <div class="muted" style="font-size: 10px">
              {{ row.totalUrls || 0 }} 条 · 新增 {{ row.insertedCount || 0 }} · 失败 {{ row.failedCount || 0 }}
            </div>
          </template>
        </el-table-column>
        <el-table-column label="耗时" width="92">
          <template #default="{ row }">{{ formatDuration(row.durationMs) }}</template>
        </el-table-column>
        <el-table-column label="开始时间" width="138">
          <template #default="{ row }">{{ formatDate(row.startTime, true) }}</template>
        </el-table-column>
        <el-table-column label="操作" width="170" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" size="small" @click.stop="openDetail(row)">详情</el-button>
            <el-button
              v-if="row.status === 'RUNNING' || row.status === 'PENDING'"
              link
              type="danger"
              size="small"
              @click.stop="cancel(row)"
            >取消</el-button>
            <el-button
              v-else-if="['CANCELED', 'STOPPED', 'PARTIAL', 'FAILED'].includes(row.status)"
              link
              type="warning"
              size="small"
              @click.stop="resume(row)"
            >续爬</el-button>
          </template>
        </el-table-column>
      </el-table>

      <div style="display: flex; justify-content: flex-end; margin-top: 18px">
        <el-pagination
          background
          layout="total, prev, pager, next"
          :total="total"
          :page-size="size"
          :current-page="page"
          @current-change="changePage"
        />
      </div>
    </div>

    <el-dialog v-model="startVisible" title="新建抓取任务" width="460px" :close-on-click-modal="false">
      <el-form ref="startFormRef" :model="startForm" :rules="startRules" label-position="top">
        <el-form-item label="新闻源" prop="sourceId">
          <el-select v-model="startForm.sourceId" placeholder="选择新闻源" style="width: 100%" @change="onSourceChange">
            <el-option v-for="source in sources" :key="source.id" :label="source.name" :value="source.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="抓取模式">
          <el-radio-group v-model="startForm.mode">
            <el-radio-button label="INCREMENTAL">增量</el-radio-button>
            <el-radio-button label="FULL">全量</el-radio-button>
          </el-radio-group>
          <div class="mode-hint">
            {{ startForm.mode === 'INCREMENTAL'
              ? '只抓新新闻；连续命中已存在条目后停止翻页，适合定时增量。'
              : '重新抓取并更新已存在新闻，适合首次导入或站点改版后回填。' }}
          </div>
        </el-form-item>
        <el-form-item label="最大页数">
          <el-input-number v-model="startForm.maxPages" :min="1" :max="50" controls-position="right" style="width: 100%" />
          <div class="mode-hint">
            {{ selectedSource
              ? `当前源：最大 ${startForm.maxPages} 页，QPS ${Number(selectedSource.qps).toFixed(1)}；实际耗时取决于每页条数、图片数量与网络状况。`
              : '实际耗时取决于每页条数、QPS、图片数量与网络状况。' }}
          </div>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="startVisible = false">取消</el-button>
        <el-button type="primary" :loading="starting" @click="start">启动任务</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { computed, onBeforeUnmount, onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { VideoPlay } from '@element-plus/icons-vue'
import { adminApi } from '@/api'
import { formatDate, formatDuration, TASK_STATUS } from '@/utils/format'
import StatusTag from '@/components/StatusTag.vue'

const router = useRouter()
const tasks = ref([])
const sources = ref([])
const loading = ref(true)
const total = ref(0)
const page = ref(1)
const size = 10
const filters = reactive({ status: '', sourceId: null, keyword: '' })
const startVisible = ref(false)
const starting = ref(false)
const startFormRef = ref()
const startForm = reactive({ sourceId: null, mode: 'INCREMENTAL', maxPages: 3 })
const startRules = { sourceId: [{ required: true, message: '请选择新闻源', trigger: 'change' }] }
let timer = null

const hasRunning = computed(() => tasks.value.some((task) => ['RUNNING', 'PENDING'].includes(task.status)))
const selectedSource = computed(() => sources.value.find((source) => source.id === startForm.sourceId))

function onSourceChange (sourceId) {
  const source = sources.value.find((item) => item.id === sourceId)
  startForm.maxPages = source?.maxPages || 3
}

function progress (row) {
  if (!row.totalUrls) return row.status === 'SUCCESS' ? 100 : 0
  const done = (row.insertedCount || 0) + (row.updatedCount || 0) + (row.skippedCount || 0) + (row.failedCount || 0)
  return Math.min(100, Math.round((done / row.totalUrls) * 100))
}

function modeLabel (mode) {
  return { FULL: '全量', INCREMENTAL: '增量', RETRY: '断点续爬' }[mode] || mode
}

function triggerLabel (trigger) {
  return { MANUAL: '手动', SCHEDULED: '定时', RESUME: '续爬' }[trigger] || trigger
}

async function load () {
  loading.value = true
  try {
    const data = await adminApi.tasks({
      page: page.value,
      size,
      status: filters.status || undefined,
      sourceId: filters.sourceId || undefined,
      keyword: filters.keyword || undefined
    })
    tasks.value = data.list
    total.value = data.total
  } finally {
    loading.value = false
  }
}

function reload () {
  page.value = 1
  load()
}

function changePage (next) {
  page.value = next
  load()
}

function openStart () {
  startForm.sourceId = sources.value[0]?.id || null
  startForm.mode = 'INCREMENTAL'
  startForm.maxPages = sources.value[0]?.maxPages || 3
  startVisible.value = true
}

async function start () {
  try {
    await startFormRef.value.validate()
  } catch {
    return
  }
  starting.value = true
  try {
    const task = await adminApi.startTask({ ...startForm })
    ElMessage.success('任务已启动')
    startVisible.value = false
    router.push(`/admin/tasks/${task.id}`)
  } finally {
    starting.value = false
  }
}

async function cancel (row) {
  try {
    await ElMessageBox.confirm('取消后未完成条目可在任务详情中续爬，确定取消？', '取消任务', {
      type: 'warning', confirmButtonText: '取消任务', cancelButtonText: '继续运行'
    })
  } catch {
    return
  }
  await adminApi.cancelTask(row.id)
  ElMessage.success('已发送取消信号')
  load()
}

async function resume (row) {
  const task = await adminApi.resumeTask(row.id)
  ElMessage.success('已创建续爬任务')
  router.push(`/admin/tasks/${task.id}`)
}

function openDetail (row) {
  router.push(`/admin/tasks/${row.id}`)
}

onMounted(async () => {
  const [sourceList] = await Promise.all([adminApi.sources({ onlyEnabled: true })])
  sources.value = sourceList
  await load()
  timer = setInterval(() => {
    if (hasRunning.value) load()
  }, 3000)
})
onBeforeUnmount(() => clearInterval(timer))
</script>

<style scoped>
.task-no {
  font-family: var(--mono);
  font-size: 10px;
  color: var(--ink);
}
.mode-hint {
  margin-top: 6px;
  color: var(--muted);
  font-size: 10px;
  line-height: 1.7;
}
</style>
