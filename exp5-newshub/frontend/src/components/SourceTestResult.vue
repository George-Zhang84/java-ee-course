<template>
  <div v-if="result" class="test-result">
    <div class="summary-line">
      <el-tag :type="result.ok ? 'success' : 'danger'" size="small" effect="plain">
        {{ result.ok ? '解析成功' : '解析失败' }}
      </el-tag>
      <span>HTTP {{ result.httpStatus || '—' }}</span>
      <span>列表 {{ result.itemCount || 0 }} 条</span>
      <span>耗时 {{ result.elapsedMs || 0 }} ms</span>
      <span v-if="result.totalText">{{ result.totalText }}</span>
    </div>
    <div v-if="result.error" class="error-line">{{ result.error }}</div>
    <div v-if="result.detailTitle" class="detail-line">
      详情：<strong>{{ result.detailTitle }}</strong>
      <span v-if="result.detailPublishTime"> · {{ result.detailPublishTime }}</span>
      <span v-if="result.contentLength"> · 正文 {{ result.contentLength }} 字</span>
    </div>
    <div v-for="(sample, index) in result.samples" :key="index" class="sample">
      <span>{{ String(index + 1).padStart(2, '0') }}</span>
      {{ sample.title }}
      <small>{{ sample.publishTime }} · {{ sample.url }}</small>
    </div>
    <div v-if="result.warnings?.length" class="warnings">
      <div v-for="(warning, index) in result.warnings" :key="index">· {{ warning }}</div>
    </div>
  </div>
</template>

<script setup>
defineProps({ result: { type: Object, default: null } })
</script>

<style scoped>
.error-line {
  margin-bottom: 8px;
  color: var(--red);
  font-size: 12px;
}
.detail-line {
  margin-bottom: 8px;
  color: var(--ink-soft);
  font-size: 12px;
}
.sample {
  padding: 7px 0;
  border-top: 1px dashed var(--line);
  font-size: 11px;
  line-height: 1.7;
}
.sample span {
  margin-right: 8px;
  color: var(--red);
  font-family: var(--mono);
  font-size: 9px;
}
.sample small {
  display: block;
  color: var(--muted);
  font-size: 9px;
}
.warnings {
  margin-top: 8px;
  padding-top: 8px;
  border-top: 1px dashed var(--line);
  color: #a86b1f;
  font-size: 10px;
  line-height: 1.7;
}
</style>
