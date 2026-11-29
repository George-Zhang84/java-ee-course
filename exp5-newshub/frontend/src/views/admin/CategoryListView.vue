<template>
  <div>
    <div class="panel" style="margin-bottom: 18px">
      <div class="panel-head">
        <div>
          <h3>新闻分类</h3>
          <small>编码用于前端路由，名称/颜色用于展示；停用后前台导航不再显示</small>
        </div>
        <div style="display: flex; gap: 8px">
          <el-button size="small" @click="load">刷新</el-button>
          <el-button size="small" type="primary" @click="openCreate">
            <el-icon><Plus /></el-icon> 新增分类
          </el-button>
        </div>
      </div>
      <div class="category-note">
        无新闻源/新闻引用的分类可以删除；已有引用时后端会拒绝，请先迁移新闻或停用分类。
      </div>
    </div>

    <div class="panel">
      <el-table v-loading="loading" :data="categories" class="admin-table" row-key="id">
        <el-table-column label="分类" min-width="190">
          <template #default="{ row }">
            <span class="color-dot" :style="{ background: row.color }" />
            <span class="category-name">{{ row.name }}</span>
            <span class="code-pill">{{ row.code }}</span>
          </template>
        </el-table-column>
        <el-table-column prop="description" label="说明" min-width="230" show-overflow-tooltip />
        <el-table-column label="新闻数" width="90">
          <template #default="{ row }">{{ row.newsCount || 0 }}</template>
        </el-table-column>
        <el-table-column label="源数" width="80">
          <template #default="{ row }">{{ row.sourceCount || 0 }}</template>
        </el-table-column>
        <el-table-column label="排序" width="80">
          <template #default="{ row }">{{ row.sortOrder }}</template>
        </el-table-column>
        <el-table-column label="状态" width="90">
          <template #default="{ row }">
            <el-tag :type="row.enabled ? 'success' : 'info'" size="small" effect="plain">
              {{ row.enabled ? '启用' : '停用' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="150" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" size="small" @click="openEdit(row)">编辑</el-button>
            <el-button link type="danger" size="small" @click="remove(row)">删除</el-button>
          </template>
        </el-table-column>
      </el-table>
      <div v-if="!loading && !categories.length" class="empty-mini">还没有分类。</div>
    </div>

    <el-dialog v-model="dialogVisible" :title="editing ? '编辑分类' : '新增分类'" width="520px" :close-on-click-modal="false">
      <el-form ref="formRef" :model="form" :rules="rules" label-position="top">
        <div class="form-grid">
          <el-form-item label="编码" prop="code">
            <el-input v-model="form.code" :disabled="editing" placeholder="例如：campus" />
          </el-form-item>
          <el-form-item label="名称" prop="name">
            <el-input v-model="form.name" placeholder="例如：校园生活" />
          </el-form-item>
          <el-form-item label="颜色">
            <el-color-picker v-model="form.color" />
            <span class="muted" style="margin-left: 8px; font-size: 11px">{{ form.color }}</span>
          </el-form-item>
          <el-form-item label="排序">
            <el-input-number v-model="form.sortOrder" :min="0" :max="9999" controls-position="right" style="width: 100%" />
          </el-form-item>
          <el-form-item label="说明" class="span-2">
            <el-input v-model="form.description" type="textarea" :rows="3" maxlength="200" show-word-limit />
          </el-form-item>
          <el-form-item label="启用">
            <el-switch v-model="form.enabled" :active-value="1" :inactive-value="0" />
          </el-form-item>
        </div>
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
import { ElMessage, ElMessageBox } from 'element-plus'
import { Plus } from '@element-plus/icons-vue'
import { adminApi } from '@/api'

const categories = ref([])
const loading = ref(true)
const dialogVisible = ref(false)
const editing = ref(false)
const saving = ref(false)
const formRef = ref()
const form = reactive({
  id: null,
  code: '',
  name: '',
  color: '#A6192E',
  description: '',
  sortOrder: 0,
  enabled: 1
})
const rules = {
  code: [
    { required: true, message: '请输入编码', trigger: 'blur' },
    { pattern: /^[a-z0-9][a-z0-9-]{1,31}$/, message: '2-32 位小写字母、数字或中划线', trigger: 'blur' }
  ],
  name: [{ required: true, message: '请输入名称', trigger: 'blur' }]
}

async function load () {
  loading.value = true
  try {
    categories.value = await adminApi.categories()
  } finally {
    loading.value = false
  }
}

function openCreate () {
  editing.value = false
  Object.assign(form, {
    id: null, code: '', name: '', color: '#A6192E', description: '', sortOrder: 0, enabled: 1
  })
  dialogVisible.value = true
}

function openEdit (row) {
  editing.value = true
  Object.assign(form, row)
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
    if (editing.value) {
      await adminApi.updateCategory(form.id, form)
      ElMessage.success('分类已更新')
    } else {
      await adminApi.createCategory(form)
      ElMessage.success('分类已创建')
    }
    dialogVisible.value = false
    window.dispatchEvent(new CustomEvent('newshub:categories-changed'))
    load()
  } finally {
    saving.value = false
  }
}

async function remove (row) {
  try {
    await ElMessageBox.confirm(
      `确定删除分类「${row.name}」？只有未被新闻源和新闻引用的分类可以删除。`,
      '删除分类',
      { type: 'warning', confirmButtonText: '删除', cancelButtonText: '取消' }
    )
  } catch {
    return
  }
  try {
    await adminApi.deleteCategory(row.id)
    ElMessage.success('分类已删除')
    window.dispatchEvent(new CustomEvent('newshub:categories-changed'))
    load()
  } catch {
    // 后端会返回“已被引用，不能删除”的具体错误，http 拦截器已提示
  }
}

onMounted(load)
</script>

<style scoped>
.category-note {
  padding: 12px 14px;
  color: var(--muted);
  background: var(--paper-soft);
  border-left: 2px solid var(--red);
  font-size: 11px;
  line-height: 1.8;
}
.color-dot {
  display: inline-block;
  width: 9px;
  height: 9px;
  margin-right: 8px;
  border-radius: 50%;
  vertical-align: middle;
}
.category-name {
  font-family: var(--serif);
  font-size: 14px;
  font-weight: 600;
}
.code-pill {
  display: inline-block;
  margin-left: 8px;
  padding: 1px 6px;
  color: var(--muted);
  background: var(--paper-deep);
  font-family: var(--mono);
  font-size: 9px;
}
</style>
