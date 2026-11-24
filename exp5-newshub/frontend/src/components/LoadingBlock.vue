<template>
  <div class="loading-block">
    <div v-for="i in count" :key="i" class="skeleton-card">
      <div class="skeleton thumb" />
      <div class="skeleton line wide" />
      <div class="skeleton line" />
      <div class="skeleton line short" />
    </div>
  </div>
</template>

<script setup>
defineProps({ count: { type: Number, default: 4 } })
</script>

<style scoped>
.loading-block {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 34px;
}
.skeleton-card {
  padding-bottom: 10px;
}
.skeleton {
  background: linear-gradient(90deg, var(--paper-deep), #f6f1e7, var(--paper-deep));
  background-size: 200% 100%;
  animation: shimmer 1.4s infinite;
}
.skeleton.thumb {
  aspect-ratio: 16 / 9;
  margin-bottom: 18px;
}
.skeleton.line {
  height: 12px;
  margin-bottom: 10px;
  width: 70%;
}
.skeleton.line.wide {
  width: 92%;
  height: 18px;
}
.skeleton.line.short {
  width: 42%;
}
@keyframes shimmer {
  from { background-position: 200% 0; }
  to { background-position: -200% 0; }
}
@media (max-width: 860px) {
  .loading-block { grid-template-columns: 1fr; }
}
</style>
