<template>
  <el-tag :type="meta.type" size="small" effect="plain" class="status-tag">{{ meta.label }}</el-tag>
</template>

<script setup>
import { computed } from 'vue'
import { ITEM_STATUS, TASK_STATUS } from '@/utils/format'

const props = defineProps({
  status: { type: String, default: '' },
  kind: { type: String, default: 'task' }
})
const meta = computed(() => {
  const table = props.kind === 'item' ? ITEM_STATUS : TASK_STATUS
  return table[props.status] || { label: props.status || '未知', type: 'info' }
})
</script>

<style scoped>
.status-tag {
  border-radius: 0;
  font-size: 10px;
  letter-spacing: 0.04em;
}
</style>
