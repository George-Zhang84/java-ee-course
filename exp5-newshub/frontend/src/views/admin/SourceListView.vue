<template>
  <div>
    <div class="panel" style="margin-bottom: 18px">
      <div class="panel-head">
        <div>
          <h3>参数化新闻源</h3>
          <small>选择器、分页、编码、限速全部存库；仅适配可直接取得服务端 HTML 的同类站点</small>
        </div>
        <div style="display: flex; gap: 8px">
          <el-button size="small" @click="load">刷新</el-button>
          <el-button size="small" type="primary" @click="openCreate">
            <el-icon><Plus /></el-icon> 新增新闻源
          </el-button>
        </div>
      </div>
      <div class="config-tips">
        <span><b>01</b> 列表项选择器命中 &lt;li&gt;，标题/链接/日期分别取</span>
        <span><b>02</b> 下一页选择器跟随站点分页，不写死页码规律</span>
        <span><b>03</b> 保存前先“测试解析”，确认正文与图片都能抓到</span>
      </div>
      <div class="capability-note">
        <b>能力边界</b>
        支持：服务端直接返回 HTML、分页可通过下一页链接或 <code>{page}</code> 模板发现、无需登录/验证码的公开页面。
        不支持：JS 动态渲染、JSON API、WAF/412 挑战、无限滚动、登录或验证码页面。
        新增站点不是“填个 URL 自动识别”，仍需查看网页源代码、配置选择器并测试解析。
      </div>
    </div>

    <div class="panel">
      <el-table v-loading="loading" :data="sources" class="admin-table" row-key="id">
        <el-table-column label="新闻源" min-width="220">
          <template #default="{ row }">
            <div class="source-name">{{ row.name }}</div>
            <div class="muted" style="font-size: 10px">
              <span class="code-pill">{{ row.code }}</span>
              <span :style="{ color: row.categoryColor }">{{ row.categoryName }}</span>
            </div>
          </template>
        </el-table-column>
        <el-table-column label="列表页" min-width="260">
          <template #default="{ row }">
            <span class="source-url">{{ row.listUrl }}</span>
            <span class="muted" style="font-size: 10px">下一页：{{ row.nextPageSelector }}</span>
          </template>
        </el-table-column>
        <el-table-column label="策略" width="130">
          <template #default="{ row }">
            <div class="policy-mini">QPS {{ Number(row.qps).toFixed(1) }}</div>
            <div class="muted" style="font-size: 10px">最多 {{ row.maxPages }} 页</div>
          </template>
        </el-table-column>
        <el-table-column label="状态" width="80">
          <template #default="{ row }">
            <el-tag :type="row.enabled ? 'success' : 'info'" size="small" effect="plain">
              {{ row.enabled ? '启用' : '停用' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="更新时间" width="140">
          <template #default="{ row }">{{ formatDate(row.updatedAt, true) }}</template>
        </el-table-column>
        <el-table-column label="操作" width="186" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" size="small" @click="testRow(row)">测试</el-button>
            <el-button link type="primary" size="small" @click="openEdit(row)">编辑</el-button>
            <el-button link type="danger" size="small" @click="remove(row)">删除</el-button>
          </template>
        </el-table-column>
      </el-table>
      <div v-if="!loading && !sources.length" class="empty-mini">还没有新闻源，点击右上角新增。</div>
    </div>

    <el-dialog
      v-model="dialogVisible"
      :title="editing ? '编辑新闻源' : '新增新闻源'"
      width="880px"
      class="source-dialog"
      :close-on-click-modal="false"
      destroy-on-close
      @closed="resetForm"
    >
      <el-form ref="formRef" :model="form" :rules="rules" label-position="top">
        <div class="form-section">
          <h4 class="form-section-title">01 · 基本信息</h4>
          <div class="form-grid">
            <el-form-item label="名称" prop="name">
              <el-input v-model="form.name" placeholder="例如：重庆大学 · 焦点新闻" />
            </el-form-item>
            <el-form-item label="编码（唯一）" prop="code">
              <el-input v-model="form.code" placeholder="例如：cqu-focus" />
            </el-form-item>
            <el-form-item label="分类" prop="categoryId">
              <el-select v-model="form.categoryId" placeholder="选择分类" style="width: 100%">
                <el-option v-for="cat in categories" :key="cat.id" :label="cat.name" :value="cat.id" />
              </el-select>
            </el-form-item>
            <el-form-item label="排序">
              <el-input-number v-model="form.sortOrder" :min="0" :max="999" controls-position="right" style="width: 100%" />
            </el-form-item>
            <el-form-item label="站点首页" prop="homeUrl" class="span-2">
              <el-input v-model="form.homeUrl" placeholder="https://www.cqu.edu.cn" />
            </el-form-item>
            <el-form-item label="列表页 URL" prop="listUrl" class="span-2">
              <el-input v-model="form.listUrl" placeholder="https://www.cqu.edu.cn/zdxw/jdxw.htm" />
            </el-form-item>
            <el-form-item label="启用">
              <el-switch v-model="form.enabled" :active-value="1" :inactive-value="0" />
            </el-form-item>
            <el-form-item label="备注">
              <el-input v-model="form.remark" placeholder="可选" />
            </el-form-item>
          </div>
        </div>

        <div class="form-section">
          <h4 class="form-section-title">02 · 列表页解析</h4>
          <div class="form-grid">
            <el-form-item label="列表项选择器" prop="listItemSelector">
              <el-input v-model="form.listItemSelector" placeholder="ul.jl-list1 > li" />
            </el-form-item>
            <el-form-item label="标题选择器" prop="titleSelector">
              <el-input v-model="form.titleSelector" placeholder=".tit" />
            </el-form-item>
            <el-form-item label="链接选择器" prop="linkSelector">
              <el-input v-model="form.linkSelector" placeholder="a.con（取 href）" />
            </el-form-item>
            <el-form-item label="日期选择器">
              <el-input v-model="form.dateSelector" placeholder=".date span:first-child" />
            </el-form-item>
            <el-form-item label="详情链接过滤正则">
              <el-input v-model="form.articleUrlRegex" placeholder="^https?://www[.]cqu[.]edu[.]cn/info/[0-9]+/[0-9]+[.]htm$" />
            </el-form-item>
            <el-form-item label="日期格式">
              <el-input v-model="form.datePattern" placeholder="yyyy.MM.dd" />
            </el-form-item>
            <el-form-item label="下一页选择器">
              <el-input v-model="form.nextPageSelector" placeholder=".pagebar .p_next a" />
            </el-form-item>
            <el-form-item label="分页模板（可选）">
              <el-input v-model="form.pageUrlTemplate" placeholder="https://…/list/{page}.htm" />
            </el-form-item>
            <el-form-item label="页面编码">
              <el-input v-model="form.charset" placeholder="UTF-8 / GBK" />
            </el-form-item>
          </div>
        </div>

        <div class="form-section">
          <h4 class="form-section-title">03 · 详情页解析</h4>
          <div class="form-grid">
            <el-form-item label="正文选择器" prop="contentSelector">
              <el-input v-model="form.contentSelector" placeholder="#vsb_content" />
            </el-form-item>
            <el-form-item label="详情标题选择器">
              <el-input v-model="form.contentTitleSelector" placeholder="h1.tit" />
            </el-form-item>
            <el-form-item label="详情日期选择器">
              <el-input v-model="form.contentDateSelector" placeholder=".info span:first-child" />
            </el-form-item>
            <el-form-item label="来源提取正则">
              <el-input v-model="form.contentSourceRegex" placeholder="来源[：:]([^ ，。；]{1,60})" />
            </el-form-item>
          </div>
        </div>

        <div class="form-section">
          <h4 class="form-section-title">04 · 抓取策略</h4>
          <div class="form-grid">
            <el-form-item label="单域名 QPS 上限">
              <el-input-number v-model="form.qps" :min="0.1" :max="5" :step="0.1" :precision="2" controls-position="right" style="width: 100%" />
            </el-form-item>
            <el-form-item label="单次任务默认最大页数">
              <el-input-number v-model="form.maxPages" :min="1" :max="50" controls-position="right" style="width: 100%" />
            </el-form-item>
          </div>
          <p class="form-hint">
            礼貌抓取：全局限速与本源 QPS 取较小值；失败指数退避重试；增量模式连续命中已存在新闻后停止翻页。
          </p>
        </div>
      </el-form>

      <div v-if="formTestResult" style="margin-top: 4px">
        <h4 class="form-section-title">测试解析结果（未保存）</h4>
        <SourceTestResult :result="formTestResult" />
      </div>

      <template #footer>
        <div class="dialog-footer">
          <el-button :loading="testing" @click="testCurrent">测试解析</el-button>
          <div>
            <el-button @click="dialogVisible = false">取消</el-button>
            <el-button type="primary" :loading="saving" @click="submit">保存配置</el-button>
          </div>
        </div>
      </template>
    </el-dialog>

    <el-dialog v-model="testDialogVisible" title="测试解析结果" width="640px">
      <SourceTestResult :result="testResult" />
      <template #footer>
        <el-button @click="testDialogVisible = false">关闭</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { onMounted, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Plus } from '@element-plus/icons-vue'
import { adminApi, categoryApi } from '@/api'
import { formatDate } from '@/utils/format'
import SourceTestResult from '@/components/SourceTestResult.vue'

const sources = ref([])
const categories = ref([])
const loading = ref(true)
const dialogVisible = ref(false)
const editing = ref(false)
const saving = ref(false)
const testing = ref(false)
const formTestResult = ref(null)
const testDialogVisible = ref(false)
const testResult = ref(null)
const formRef = ref()

function emptyForm () {
  return {
    name: '',
    code: '',
    categoryId: null,
    homeUrl: 'https://www.cqu.edu.cn',
    listUrl: '',
    charset: 'UTF-8',
    listItemSelector: 'ul.jl-list1 > li',
    titleSelector: '.tit',
    linkSelector: 'a.con',
    dateSelector: '.date span:first-child',
    summarySelector: '',
    articleUrlRegex: '',
    nextPageSelector: '.pagebar .p_next a',
    pageUrlTemplate: '',
    datePattern: 'yyyy.MM.dd',
    contentSelector: '#vsb_content',
    contentTitleSelector: 'h1.tit',
    contentDateSelector: '.info span:first-child',
    contentSourceRegex: '来源[：:]([^ ，。；]{1,60})',
    qps: 1,
    maxPages: 3,
    enabled: 1,
    sortOrder: 0,
    remark: ''
  }
}
const form = ref(emptyForm())

const rules = {
  name: [{ required: true, message: '请输入名称', trigger: 'blur' }],
  code: [
    { required: true, message: '请输入编码', trigger: 'blur' },
    { pattern: /^[a-z0-9][a-z0-9-]{1,49}$/, message: '2-50 位小写字母、数字或中划线', trigger: 'blur' }
  ],
  categoryId: [{ required: true, message: '请选择分类', trigger: 'change' }],
  homeUrl: [{ required: true, pattern: /^https?:\/\/.+/, message: '请输入 http(s) 地址', trigger: 'blur' }],
  listUrl: [{ required: true, pattern: /^https?:\/\/.+/, message: '请输入 http(s) 地址', trigger: 'blur' }],
  listItemSelector: [{ required: true, message: '请输入列表项选择器', trigger: 'blur' }],
  titleSelector: [{ required: true, message: '请输入标题选择器', trigger: 'blur' }],
  linkSelector: [{ required: true, message: '请输入链接选择器', trigger: 'blur' }],
  contentSelector: [{ required: true, message: '请输入正文选择器', trigger: 'blur' }]
}

async function load () {
  loading.value = true
  try {
    sources.value = await adminApi.sources()
  } finally {
    loading.value = false
  }
}

function openCreate () {
  editing.value = false
  form.value = emptyForm()
  formTestResult.value = null
  dialogVisible.value = true
}

function openEdit (row) {
  editing.value = true
  form.value = { ...emptyForm(), ...row }
  formTestResult.value = null
  dialogVisible.value = true
}

function resetForm () {
  form.value = emptyForm()
  formTestResult.value = null
  formRef.value?.clearValidate()
}

async function submit () {
  try {
    await formRef.value.validate()
  } catch {
    return
  }
  saving.value = true
  try {
    if (editing.value) {
      await adminApi.updateSource(form.value.id, form.value)
      ElMessage.success('新闻源已更新，配置版本 +1')
    } else {
      await adminApi.createSource(form.value)
      ElMessage.success('新闻源已创建')
    }
    dialogVisible.value = false
    await load()
  } finally {
    saving.value = false
  }
}

async function testCurrent () {
  if (!form.value.listUrl) {
    ElMessage.warning('请先填写列表页 URL')
    return
  }
  testing.value = true
  formTestResult.value = null
  try {
    const payload = {
      ...form.value,
      name: form.value.name || '测试新闻源',
      code: form.value.code || 'test-source',
      categoryId: form.value.categoryId || categories.value[0]?.id
    }
    formTestResult.value = await adminApi.testSourceConfig(payload)
  } finally {
    testing.value = false
  }
}

async function testRow (row) {
  testResult.value = null
  testDialogVisible.value = true
  try {
    testResult.value = await adminApi.testSource(row.id)
  } catch {
    testDialogVisible.value = false
  }
}

async function remove (row) {
  try {
    await ElMessageBox.confirm(`确定删除新闻源「${row.name}」吗？已入库新闻不会被删除。`, '删除新闻源', {
      type: 'warning',
      confirmButtonText: '删除',
      cancelButtonText: '取消'
    })
  } catch {
    return
  }
  await adminApi.deleteSource(row.id)
  ElMessage.success('已删除')
  load()
}

onMounted(async () => {
  categories.value = await categoryApi.list()
  await load()
})
</script>

<style scoped>
.config-tips {
  display: grid;
  grid-template-columns: repeat(3, 1fr);
  gap: 16px;
  padding-top: 4px;
  color: var(--muted);
  font-size: 11px;
  line-height: 1.7;
}
.config-tips b {
  margin-right: 6px;
  color: var(--red);
  font-family: var(--mono);
  font-size: 10px;
}
.capability-note {
  margin-top: 14px;
  padding: 10px 12px;
  color: var(--muted);
  background: var(--paper-soft);
  border-left: 2px solid var(--red);
  font-size: 10.5px;
  line-height: 1.8;
}
.capability-note b {
  margin-right: 6px;
  color: var(--ink);
  font-family: var(--serif);
}
.capability-note code {
  color: var(--red);
  font-family: var(--mono);
}
.source-name {
  font-family: var(--serif);
  font-size: 14px;
  font-weight: 600;
}
.code-pill {
  display: inline-block;
  margin-right: 8px;
  padding: 1px 6px;
  color: var(--muted);
  background: var(--paper-deep);
  font-family: var(--mono);
  font-size: 9px;
}
.source-url {
  display: block;
  max-width: 330px;
  overflow: hidden;
  color: var(--ink-soft);
  font-family: var(--mono);
  font-size: 10px;
  white-space: nowrap;
  text-overflow: ellipsis;
}
.policy-mini {
  font-family: var(--mono);
  font-size: 11px;
}
.form-hint {
  margin: 0;
  color: var(--muted);
  font-size: 11px;
  line-height: 1.8;
}
.dialog-footer {
  display: flex;
  align-items: center;
  justify-content: space-between;
  width: 100%;
}
@media (max-width: 860px) {
  .config-tips {
    grid-template-columns: 1fr;
  }
}
</style>
