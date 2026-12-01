<template>
  <div class="upload-panel">
    <div class="panel-header">
      <span>上传列表</span>
      <el-button link @click="$emit('close')">
        <el-icon><Close /></el-icon>
      </el-button>
    </div>
    <div class="panel-body">
      <div v-for="task in tasks" :key="task.key" class="task-item">
        <div class="task-row">
          <span class="task-name">{{ task.name }}</span>
          <el-tag size="small" :type="statusType(task.status)">{{ statusText(task.status) }}</el-tag>
        </div>
        <el-progress
          :percentage="task.progress"
          :status="task.status === 'error' ? 'exception' : task.status === 'done' ? 'success' : undefined"
        />
      </div>
      <el-empty v-if="tasks.length === 0" description="暂无上传任务" :image-size="60" />
    </div>
  </div>
</template>

<script setup lang="ts">
import { Close } from '@element-plus/icons-vue'
import type { UploadTask } from '../api/upload'

defineProps<{ tasks: UploadTask[] }>()
defineEmits<{ (e: 'close'): void }>()

function statusText(status: string) {
  const map: Record<string, string> = {
    waiting: '排队中',
    uploading: '上传中',
    done: '已完成',
    error: '失败'
  }
  return map[status] || status
}

function statusType(status: string) {
  const map: Record<string, string> = {
    waiting: 'info',
    uploading: 'primary',
    done: 'success',
    error: 'danger'
  }
  return map[status] || 'info'
}
</script>

<style scoped>
.upload-panel {
  position: fixed;
  right: 24px;
  bottom: 24px;
  width: 360px;
  max-height: 420px;
  background: #fff;
  border-radius: 8px;
  box-shadow: 0 4px 16px rgba(0, 0, 0, 0.15);
  display: flex;
  flex-direction: column;
  z-index: 100;
}
.panel-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 10px 16px;
  border-bottom: 1px solid #e6e8eb;
  font-weight: 600;
}
.panel-body {
  padding: 12px 16px;
  overflow-y: auto;
}
.task-item {
  margin-bottom: 12px;
}
.task-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 4px;
}
.task-name {
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
</style>

