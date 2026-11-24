<template>
  <div v-if="task">
    <div class="panel">
      <div class="panel-head">
        <div>
          <div style="display: flex; align-items: center; gap: 10px">
            <h3 style="font-family: var(--mono); font-size: 14px">{{ task.taskNo }}</h3>
            <StatusTag :status="task.status" />
          </div>
          <small style="display: block; margin-top: 6px">
            {{ task.sourceName }} · {{ modeLabel(task.mode) }} · {{ triggerLabel(task.triggerType) }}
            · 启动于 {{ formatDate(task.startTime, true) }}
          </small>
        </div>
        <div style="display: flex; gap: 8px">
          <el-button v-if="['RUNNING', 'PENDING'].includes(task.status)" size="small" @click="cancel">
            取消任务
          </el-button>
          <el-button
            v-if="['CANCELED', 'STOPPED', 'PARTIAL', 'FAILED'].includes(task.status)"
            size="small"
            type="warning"
            @click="resume"
          >断点续爬 / 重试失败</el-button>
          <el-button size="small" @click="loadAll">刷新</el-button>
        </div>
      </div>

      <el-alert
        v-if="task.errorMsg"
        :title="task.errorMsg"
        :type="task.status === 'SUCCESS' ? 'success' : 'warning'"
        :closable="false"
        show-icon
        style="margin-bottom: 16px"
      />

      <div class="detail-stats">
        <div class="detail-stat"><small>发现条数</small><strong>{{ task.totalUrls || 0 }}</strong></div>
        <div class="detail-stat"><small>抓取成功</small><strong>{{ task.fetchedCount || 0 }}</strong></div>
        <div class="detail-stat"><small>解析成功</small><strong>{{ task.parsedCount || 0 }}</strong></div>
        <div class="detail-stat"><small>新增</small><strong>{{ task.insertedCount || 0 }}</strong></div>
        <div class="detail-stat"><small>更新 / 跳过</small><strong>{{ task.updatedCount || 0 }} / {{ task.skippedCount || 0 }}</strong></div>
        <div class="detail-stat"><small>失败</small><strong style="color: var(--red)">{{ task.failedCount || 0 }}</strong></div>
      </div>

      <div style="display: flex; align-items: center; gap: 14px; margin-bottom: 6px">
        <el-progress :percentage="progress" :stroke-width="6" :show-text="false" color="#a6192e" style="flex: 1" />
        <span style="font-family: var(--mono); font-size: 11px; color: var(--muted)">{{ progress }}%</span>
      </div>
      <div class="task-meta-line">
        <span>图片本地化 {{ task.imageCount || 0 }} 张</span>
        <span>耗时 {{ formatDuration(task.durationMs) }}</span>
        <span>检查点第 {{ task.checkpointPage || 0 }} 页</span>
        <span v-if="task.retryOfTaskId">续爬自任务 #{{ task.retryOfTaskId }}</span>
      </div>
    </div>

    <div class="panel" style="margin-top: 18px">
      <el-tabs v-model="tab" @tab-change="onTabChange">
        <el-tab-pane label="全部条目" name="items">
          <div class="filter-bar">
            <el-select v-model="itemStatus" placeholder="条目状态" clearable @change="reloadItems">
              <el-option v-for="(meta, key) in ITEM_STATUS" :key="key" :label="meta.label" :value="key" />
            </el-select>
            <span class="spacer" />
            <span class="muted" style="font-size: 11px">共 {{ itemTotal }} 条</span>
          </div>
          <el-table v-loading="itemsLoading" :data="items" class="admin-table" size="small">
            <el-table-column label="URL" min-width="300">
              <template #default="{ row }">
                <a :href="row.url" target="_blank" rel="noopener" class="item-url">{{ row.url }}</a>
                <div class="muted" style="font-size: 10px">{{ row.titleGuess }}</div>
              </template>
            </el-table-column>
            <el-table-column label="状态" width="88">
              <template #default="{ row }"><StatusTag :status="row.status" kind="item" /></template>
            </el-table-column>
            <el-table-column prop="httpStatus" label="HTTP" width="66" />
            <el-table-column label="耗时" width="78">
              <template #default="{ row }">{{ formatDuration(row.durationMs) }}</template>
            </el-table-column>
            <el-table-column prop="retryCount" label="重试" width="60" />
            <el-table-column label="错误" min-width="180" show-overflow-tooltip>
              <template #default="{ row }">
                <span style="color: var(--red); font-size: 10px">{{ row.errorMsg || '—' }}</span>
              </template>
            </el-table-column>
          </el-table>
          <div style="display: flex; justify-content: flex-end; margin-top: 14px">
            <el-pagination
              background
              layout="prev, pager, next"
              :total="itemTotal"
              :page-size="itemSize"
              :current-page="itemPage"
              @current-change="changeItemPage"
            />
          </div>
        </el-tab-pane>

        <el-tab-pane :label="`失败条目 (${task.failedCount || 0})`" name="failed">
          <el-table v-loading="itemsLoading" :data="items" class="admin-table" size="small">
            <el-table-column label="URL" min-width="320">
              <template #default="{ row }">
                <a :href="row.url" target="_blank" rel="noopener" class="item-url">{{ row.url }}</a>
              </template>
            </el-table-column>
            <el-table-column prop="httpStatus" label="HTTP" width="70" />
            <el-table-column label="失败原因" min-width="280">
              <template #default="{ row }">
                <span style="color: var(--red); font-size: 11px">{{ row.errorMsg }}</span>
              </template>
            </el-table-column>
            <el-table-column label="时间" width="150">
              <template #default="{ row }">{{ formatDate(row.finishedAt, true) }}</template>
            </el-table-column>
          </el-table>
          <div v-if="!items.length && !itemsLoading" class="empty-mini">没有失败条目</div>
        </el-tab-pane>

        <el-tab-pane label="抓取日志" name="logs">
          <div class="log-toolbar">
            <el-select v-model="logLevel" placeholder="级别" clearable size="small" @change="reloadLogs">
              <el-option label="INFO" value="INFO" />
              <el-option label="WARN" value="WARN" />
              <el-option label="ERROR" value="ERROR" />
            </el-select>
            <el-select v-model="logStage" placeholder="阶段" clearable size="small" @change="reloadLogs">
              <el-option v-for="stage in ['TASK', 'LIST', 'FETCH', 'PARSE', 'IMAGE', 'STORE']" :key="stage" :label="stage" :value="stage" />
            </el-select>
            <span class="spacer" />
            <span class="muted" style="font-size: 11px">共 {{ logTotal }} 条 · 运行中自动刷新</span>
          </div>
          <div v-loading="logsLoading" class="log-list">
            <div v-for="log in logs" :key="log.id" class="log-row" :class="(log.level || 'info').toLowerCase()">
              <span class="log-time">{{ formatDate(log.createdAt, true) }}</span>
              <span class="log-level">{{ log.level }}</span>
              <span class="log-stage">{{ log.stage }}</span>
              <span class="log-msg">{{ log.message }}</span>
              <span class="log-duration">{{ log.durationMs != null ? `${log.durationMs}ms` : '' }}</span>
            </div>
            <div v-if="!logs.length && !logsLoading" class="empty-mini">暂无日志</div>
          </div>
          <div style="display: flex; justify-content: flex-end; margin-top: 14px">
            <el-pagination
              background
              layout="prev, pager, next"
              :total="logTotal"
              :page-size="logSize"
              :current-page="logPage"
              @current-change="changeLogPage"
            />
          </div>
        </el-tab-pane>
      </el-tabs>
    </div>
  </div>
</template>

<script setup>
import { computed, onBeforeUnmount, onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { adminApi } from '@/api'
import { formatDate, formatDuration, ITEM_STATUS } from '@/utils/format'
import StatusTag from '@/components/StatusTag.vue'

const route = useRoute()
const router = useRouter()
const task = ref(null)
const tab = ref('items')
const items = ref([])
const itemTotal = ref(0)
const itemPage = ref(1)
const itemSize = 20
const itemStatus = ref('')
const itemsLoading = ref(false)
const logs = ref([])
const logTotal = ref(0)
const logPage = ref(1)
const logSize = 30
const logLevel = ref('')
const logStage = ref('')
const logsLoading = ref(false)
let timer = null

const progress = computed(() => {
  if (!task.value) return 0
  if (!task.value.totalUrls) return task.value.status === 'SUCCESS' ? 100 : 0
  const done = (task.value.insertedCount || 0) + (task.value.updatedCount || 0)
    + (task.value.skippedCount || 0) + (task.value.failedCount || 0)
  return Math.min(100, Math.round((done / task.value.totalUrls) * 100))
})

function modeLabel (mode) {
  return { FULL: '全量', INCREMENTAL: '增量', RETRY: '断点续爬' }[mode] || mode
}
function triggerLabel (trigger) {
  return { MANUAL: '手动', SCHEDULED: '定时', RESUME: '续爬' }[trigger] || trigger
}

async function loadTask () {
  task.value = await adminApi.task(route.params.id)
}

async function loadItems () {
  itemsLoading.value = true
  try {
    const data = await adminApi.taskItems(route.params.id, {
      page: itemPage.value,
      size: itemSize,
      status: tab.value === 'failed' ? 'FAILED' : (itemStatus.value || undefined)
    })
    items.value = data.list
    itemTotal.value = data.total
  } finally {
    itemsLoading.value = false
  }
}

async function loadLogs () {
  logsLoading.value = true
  try {
    const data = await adminApi.taskLogs(route.params.id, {
      page: logPage.value,
      size: logSize,
      level: logLevel.value || undefined,
      stage: logStage.value || undefined
    })
    logs.value = data.list
    logTotal.value = data.total
  } finally {
    logsLoading.value = false
  }
}

async function loadAll () {
  await loadTask()
  if (tab.value === 'logs') await loadLogs()
  else await loadItems()
}

function onTabChange () {
  itemPage.value = 1
  logPage.value = 1
  if (tab.value === 'logs') loadLogs()
  else loadItems()
}

function reloadItems () {
  itemPage.value = 1
  loadItems()
}
function reloadLogs () {
  logPage.value = 1
  loadLogs()
}
function changeItemPage (page) {
  itemPage.value = page
  loadItems()
}
function changeLogPage (page) {
  logPage.value = page
  loadLogs()
}

async function cancel () {
  try {
    await ElMessageBox.confirm('任务将停止发现新页面，已在途条目会尽快结束。确定取消？', '取消任务', {
      type: 'warning', confirmButtonText: '取消任务', cancelButtonText: '继续运行'
    })
  } catch {
    return
  }
  await adminApi.cancelTask(task.value.id)
  ElMessage.success('已发送取消信号')
  setTimeout(loadAll, 800)
}

async function resume () {
  const next = await adminApi.resumeTask(task.value.id)
  ElMessage.success('已创建续爬任务')
  router.push(`/admin/tasks/${next.id}`)
}

onMounted(async () => {
  await loadTask()
  await loadItems()
  timer = setInterval(() => {
    if (task.value && ['RUNNING', 'PENDING'].includes(task.value.status)) loadAll()
  }, 2500)
})
onBeforeUnmount(() => clearInterval(timer))
</script>

<style scoped>
.task-meta-line {
  display: flex;
  flex-wrap: wrap;
  gap: 20px;
  color: var(--muted);
  font-size: 10px;
  letter-spacing: 0.04em;
}
.item-url {
  display: block;
  max-width: 520px;
  overflow: hidden;
  color: var(--ink-soft);
  font-family: var(--mono);
  font-size: 10px;
  white-space: nowrap;
  text-overflow: ellipsis;
}
.item-url:hover {
  color: var(--red);
}
.log-toolbar {
  display: flex;
  gap: 10px;
  align-items: center;
  margin-bottom: 14px;
}
.log-list {
  max-height: 540px;
  overflow-y: auto;
  border: 1px solid var(--line);
  background: #171412;
}
.log-row {
  display: grid;
  grid-template-columns: 138px 56px 62px minmax(0, 1fr) 60px;
  gap: 10px;
  padding: 7px 12px;
  border-bottom: 1px solid rgba(255, 253, 248, 0.06);
  color: rgba(255, 253, 248, 0.62);
  font-family: var(--mono);
  font-size: 10px;
  line-height: 1.6;
}
.log-row.error {
  color: #f0a1ac;
  background: rgba(166, 25, 46, 0.12);
}
.log-row.warn {
  color: #e0bd82;
}
.log-time {
  color: rgba(255, 253, 248, 0.35);
}
.log-level {
  color: var(--gold);
}
.log-stage {
  color: #8fb6a0;
}
.log-msg {
  overflow: hidden;
  white-space: nowrap;
  text-overflow: ellipsis;
}
.log-duration {
  color: rgba(255, 253, 248, 0.35);
  text-align: right;
}
@media (max-width: 860px) {
  .log-row {
    grid-template-columns: 1fr 50px;
  }
  .log-time, .log-stage, .log-duration {
    display: none;
  }
}
</style>
