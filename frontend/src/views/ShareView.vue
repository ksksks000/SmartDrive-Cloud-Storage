<template>
  <div class="share-view">
    <div class="toolbar">
      <h2 class="page-title">我的分享</h2>
      <el-button @click="load">刷新</el-button>
    </div>

    <el-table :data="records" v-loading="loading" empty-text="暂无分享">
      <el-table-column label="文件名" min-width="200" prop="fileName" />
      <el-table-column label="分享链接" min-width="260">
        <template #default="{ row }">
          <div class="link-cell">
            <span class="link-text">{{ shareUrl(row.shareCode) }}</span>
            <el-button link type="primary" @click="copyLink(row.shareCode)">复制</el-button>
          </div>
        </template>
      </el-table-column>
      <el-table-column label="提取码" width="100">
        <template #default="{ row }">{{ row.extractCode || '无' }}</template>
      </el-table-column>
      <el-table-column label="创建时间" width="170">
        <template #default="{ row }">{{ formatTime(row.createdAt) }}</template>
      </el-table-column>
      <el-table-column label="过期时间" width="170">
        <template #default="{ row }">{{ row.expireAt ? formatTime(row.expireAt) : '永久' }}</template>
      </el-table-column>
      <el-table-column label="状态" width="90">
        <template #default="{ row }">
          <el-tag :type="statusType(row.status)">{{ statusText(row.status) }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column label="操作" width="100">
        <template #default="{ row }">
          <el-button v-if="row.status === 'ACTIVE'" link type="danger" @click="onCancel(row)">取消</el-button>
        </template>
      </el-table-column>
    </el-table>
  </div>
</template>

<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { listShares, cancelShare } from '../api/share'

const records = ref<any[]>([])
const loading = ref(false)

onMounted(load)

async function load() {
  loading.value = true
  try {
    const res: any = await listShares()
    records.value = res.data
  } finally {
    loading.value = false
  }
}

function shareUrl(code: string) {
  return `${window.location.origin}/s/${code}`
}

async function copyLink(code: string) {
  await navigator.clipboard.writeText(shareUrl(code))
  ElMessage.success('链接已复制')
}

async function onCancel(row: any) {
  await ElMessageBox.confirm('取消后链接将立即失效，确定继续吗？', '取消分享', { type: 'warning' })
  await cancelShare(row.id)
  ElMessage.success('分享已取消')
  load()
}

function statusText(status: string) {
  if (status === 'ACTIVE') return '有效'
  if (status === 'CANCELLED') return '已取消'
  return '已失效'
}

function statusType(status: string) {
  if (status === 'ACTIVE') return 'success'
  if (status === 'CANCELLED') return 'info'
  return 'danger'
}

function formatTime(value: string) {
  return new Date(value).toLocaleString('zh-CN', { hour12: false })
}
</script>

<style scoped>
.toolbar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 16px;
}
.page-title {
  margin: 0;
  font-size: 18px;
  font-weight: 600;
}
.link-cell {
  display: flex;
  align-items: center;
  gap: 8px;
}
.link-text {
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
</style>
