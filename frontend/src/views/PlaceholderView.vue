<template>
  <div class="placeholder">
    <el-empty>
      <template #description>
        <p class="ph-title">{{ title }}</p>
        <p class="ph-desc">{{ description }}</p>
      </template>
    </el-empty>
  </div>
</template>

<script setup lang="ts">
defineProps<{ title: string; description: string }>()
</script>

<style scoped>
.placeholder {
  padding-top: 80px;
}
.ph-title {
  font-size: 18px;
  font-weight: 600;
  margin: 0 0 8px;
}
.ph-desc {
  font-size: 14px;
  color: #909399;
  margin: 0;
}
</style>
