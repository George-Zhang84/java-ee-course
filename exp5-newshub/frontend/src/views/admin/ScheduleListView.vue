<template>
  <div>
    <div class="panel" style="margin-bottom: 18px">
      <div class="panel-head">
        <div>
          <h3>定时抓取策略</h3>
          <small>每个新闻源一条策略；调度器每 30 秒扫描到期策略，自动创建增量任务</small>
        </div>
        <el-button size="small" @click="load">刷新</el-button>
      </div>
      <div class="schedule-note">
        定时任务固定使用增量模式；同一新闻源已有任务运行时会自动跳过。
        cron 为 Spring 6 位表达式，例如每天 03:00：<code>0 0 3 * * ?</code>。
      </div>
    </div>

    <div class="panel">
      <el-table v-loading="loading" :data="schedules" class="admin-table" row-key="sourceId">
        <el-table-column label="新闻源" min-width="190">
          <template #default="{ row }">
            <div class="schedule-source">{{ row.sourceName }}</div>
            <div class="muted" style="font-size: 10px">
              {{ row.sourceCode }} · {{ row.sourceEnabled ? '源已启用' : '源已停用' }}
            </div>
          </template>
        </el-table-column>
        <el-table-column label="cron" width="160">
          <template #default="{ row }">
            <code class="cron">{{ row.cron }}</code>
          </template>
        </el-table-column>
        <el-table-column label="最大页数" width="90">
          <template #default="{ row }">{{ row.maxPages }}</template>
        </el-table-column>
        <el-table-column label="状态" width="90">
          <template #default="{ row }">
            <el-tag :type="row.enabled ? 'success' : 'info'" size="small" effect="plain">
              {{ row.enabled ? '已启用' : '未启用' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="下次运行" width="155">
          <template #default="{ row }">
            {{ row.enabled ? formatDate(row.nextRunTime, true) : '—' }}
          </template>
        </el-table-column>
        <el-table-column label="上次运行" width="155">
          <template #default="{ row }">{{ formatDate(row.lastRunTime, true) }}</template>
        </el-table-column>
        <el-table-column label="上次结果" width="105">
          <template #default="{ row }">
            <StatusTag v-if="isTaskStatus(row.lastStatus)" :status="row.lastStatus" />
            <span v-else class="muted" style="font-size: 10px">{{ row.lastStatus || '—' }}</span>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="170" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" size="small" @click="openEdit(row)">配置</el-button>
            <el-button
              link
              type="success"
              size="small"
              :loading="runningSource === row.sourceId"
              @click="runNow(row)"
            >立即运行</el-button>
          </template>
        </el-table-column>
      </el-table>
      <div v-if="!loading && !schedules.length" class="empty-mini">还没有新闻源，请先到“新闻源配置”新增。</div>
    </div>

    <el-dialog v-model="dialogVisible" title="配置定时任务" width="480px" :close-on-click-modal="false">
      <el-form ref="formRef" :model="form" :rules="rules" label-position="top">
        <el-form-item label="新闻源">
          <el-input :model-value="form.sourceName" disabled />
        </el-form-item>
        <el-form-item label="cron 表达式" prop="cron">
          <el-input v-model="form.cron" placeholder="0 0 3 * * ?" />
          <div class="mode-hint">
            6 位：秒 分 时 日 月 周。示例：每天 03:00 为 <code>0 0 3 * * ?</code>；
            每周一 08:30 为 <code>0 30 8 ? * MON</code>。
          </div>
        </el-form-item>
        <el-form-item label="最大页数" prop="maxPages">
          <el-input-number v-model="form.maxPages" :min="1" :max="50" controls-position="right" style="width: 100%" />
          <div class="mode-hint">只影响定时任务；实际耗时取决于每页条数、QPS、图片数量与网络状况。</div>
        </el-form-item>
        <el-form-item label="启用">
          <el-switch v-model="form.enabled" />
          <span class="muted" style="margin-left: 10px; font-size: 11px">
            保存后按 cron 计算下一次运行时间
          </span>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="save">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { adminApi } from '@/api'
import { formatDate } from '@/utils/format'
import StatusTag from '@/components/StatusTag.vue'

const router = useRouter()
const schedules = ref([])
const loading = ref(true)
const dialogVisible = ref(false)
const saving = ref(false)
const runningSource = ref(null)
const formRef = ref()
const form = reactive({ sourceId: null, sourceName: '', cron: '0 0 3 * * ?', maxPages: 3, enabled: false })
const rules = {
  cron: [{ required: true, message: '请输入 cron 表达式', trigger: 'blur' }],
  maxPages: [{ required: true, message: '请输入最大页数', trigger: 'change' }]
}

const taskStatuses = ['PENDING', 'RUNNING', 'SUCCESS', 'PARTIAL', 'FAILED', 'CANCELED', 'STOPPED']
function isTaskStatus (status) {
  return taskStatuses.includes(status)
}

async function load () {
  loading.value = true
  try {
    schedules.value = await adminApi.schedules()
  } finally {
    loading.value = false
  }
}

function openEdit (row) {
  form.sourceId = row.sourceId
  form.sourceName = row.sourceName
  form.cron = row.cron
  form.maxPages = row.maxPages
  form.enabled = Boolean(row.enabled)
  dialogVisible.value = true
}

async function save () {
  try {
    await formRef.value.validate()
  } catch {
    return
  }
  saving.value = true
  try {
    await adminApi.updateSchedule(form.sourceId, {
      cron: form.cron.trim(),
      maxPages: form.maxPages,
      enabled: form.enabled
    })
    ElMessage.success(form.enabled ? '定时策略已保存并启用' : '定时策略已保存（未启用）')
    dialogVisible.value = false
    load()
  } finally {
    saving.value = false
  }
}

async function runNow (row) {
  try {
    await ElMessageBox.confirm(
      `立即对「${row.sourceName}」启动一次增量抓取？`,
      '立即运行',
      { type: 'warning', confirmButtonText: '启动', cancelButtonText: '取消' }
    )
  } catch {
    return
  }
  runningSource.value = row.sourceId
  try {
    const task = await adminApi.runSchedule(row.sourceId)
    ElMessage.success('任务已启动')
    router.push(`/admin/tasks/${task.id}`)
  } finally {
    runningSource.value = null
  }
}

onMounted(load)
</script>

<style scoped>
.schedule-note {
  padding: 12px 14px;
  color: var(--muted);
  background: var(--paper-soft);
  border-left: 2px solid var(--red);
  font-size: 11px;
  line-height: 1.8;
}
.schedule-note code,
.mode-hint code {
  color: var(--red);
  font-family: var(--mono);
}
.schedule-source {
  font-family: var(--serif);
  font-size: 13px;
  font-weight: 600;
}
.cron {
  color: var(--red);
  font-family: var(--mono);
  font-size: 11px;
}
.mode-hint {
  margin-top: 5px;
  color: var(--muted);
  font-size: 10px;
  line-height: 1.7;
}
</style>
