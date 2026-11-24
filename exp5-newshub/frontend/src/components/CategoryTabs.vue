<template>
  <div class="category-tabs">
    <button
      class="category-tab"
      :class="{ active: !modelValue }"
      @click="$emit('update:modelValue', '')"
    >全部</button>
    <button
      v-for="cat in categories"
      :key="cat.code"
      class="category-tab"
      :class="{ active: modelValue === cat.code }"
      @click="$emit('update:modelValue', cat.code)"
    >
      {{ cat.name }}
      <span v-if="cat.newsCount != null" class="tab-count">{{ cat.newsCount }}</span>
    </button>
  </div>
</template>

<script setup>
defineProps({
  categories: { type: Array, default: () => [] },
  modelValue: { type: String, default: '' }
})
defineEmits(['update:modelValue'])
</script>

<style scoped>
.tab-count {
  margin-left: 6px;
  color: inherit;
  font-family: var(--mono);
  font-size: 9px;
  opacity: 0.55;
}
</style>
