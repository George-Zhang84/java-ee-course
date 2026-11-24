<template>
  <div class="empty-state">
    <div class="mark">{{ mark }}</div>
    <h3>{{ title }}</h3>
    <p>{{ text }}</p>
    <slot />
  </div>
</template>

<script setup>
defineProps({
  title: { type: String, default: '这里还没有内容' },
  text: { type: String, default: '换个条件再试试。' },
  mark: { type: String, default: '空' }
})
</script>
