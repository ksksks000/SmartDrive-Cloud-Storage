<template>
  <div class="recycle-view">
    <div class="toolbar">
      <h2 class="page-title">回收站</h2>
      <div class="toolbar-actions">
        <el-input v-model="keyword" class="search-input" placeholder="搜索文件名" clearable @clear="onSearch" @keyup.enter="onSearch" />
        <el-button @click="load">刷新</el-button>
        <el-button type="danger" :disabled="records.length === 0" @click="onClear">清空回收站</el-button>
      </div>
    </div>

    <el-table :data="records" v-loading="loading" empty-text="回收站为空">
      <el-table-column label="名称" min-width="240">
        <template #default="{ row }">
          <div class="item-name">
            <el-icon v-if="row.type === 1"><Folder /></el-icon>
            <el-icon v-else><Document /></el-icon>
            <span>{{ row.name }}</span>
          </div>
        </template>
      </el-table-column>
      <el-table-column label="类型" width="80">
        <template #default="{ row }">{{ row.type === 1 ? '文件夹' : '文件' }}</template>
      </el-table-column>
      <el-table-column label="大小" width="100">
        <template #default="{ row }">{{ row.type === 1 ? '-' : formatSize(row.size) }}</template>
      </el-table-column>
      <el-table-column label="原目录" min-width="160">
        <template #default="{ row }">{{ row.originalParentName || '根目录' }}</template>
      </el-table-column>
      <el-table-column label="删除时间" width="180">
        <template #default="{ row }">{{ formatTime(row.deletedAt) }}</template>
      </el-table-column>
      <el-table-column label="剩余天数" width="100">
        <template #default="{ row }">{{ row.remainingDays }} 天</template>
      </el-table-column>
      <el-table-column label="操作" width="160" fixed="right">
        <template #default="{ row }">
          <el-button link type="primary" @click="onRestore(row)">恢复</el-button>
          <el-button link type="danger" @click="onPurge(row)">彻底删除</el-button>
        </template>
      </el-table-column>
    </el-table>

    <div class="pagination-wrap">
      <el-pagination
        layout="total, prev, pager, next"
        :total="total"
        :page-size="size"
        :current-page="page"
        @current-change="onPageChange"
      />
    </div>
  </div>
</template>

<script setup lang="ts">
import { onMounted, ref, watch } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Document, Folder } from '@element-plus/icons-vue'
import { listRecycle, restoreRecycleItem, purgeRecycleItem, clearRecycle } from '../api/recycle'
import { formatSize } from '../api/upload'

const records = ref<any[]>([])
const total = ref(0)
const page = ref(1)
const size = 20
const keyword = ref('')
const loading = ref(false)

onMounted(load)
watch([page, keyword], () => {
  if (keyword.value !== '') return
  load()
})

async function load() {
  loading.value = true
  try {
    const res: any = await listRecycle(keyword.value, page.value, size)
    records.value = res.data.records
    total.value = res.data.total
  } finally {
    loading.value = false
  }
}

function onSearch() {
  page.value = 1
  load()
}

function onPageChange(next: number) {
  page.value = next
}

async function onRestore(row: any) {
  await restoreRecycleItem(row.id)
  ElMessage.success('恢复成功')
  load()
}

async function onPurge(row: any) {
  await ElMessageBox.confirm(`彻底删除后无法恢复，确定删除“${row.name}”吗？`, '彻底删除', { type: 'warning' })
  await purgeRecycleItem(row.id)
  ElMessage.success('已彻底删除')
  load()
}

async function onClear() {
  await ElMessageBox.confirm('清空后所有回收站内容将彻底删除，确定继续吗？', '清空回收站', { type: 'warning' })
  await clearRecycle()
  ElMessage.success('回收站已清空')
  page.value = 1
  load()
}

function formatTime(value: string) {
  if (!value) return '-'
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
.toolbar-actions {
  display: flex;
  gap: 8px;
}
.search-input {
  width: 220px;
}
.item-name {
  display: flex;
  align-items: center;
  gap: 6px;
}
.pagination-wrap {
  display: flex;
  justify-content: flex-end;
  margin-top: 16px;
}
</style>
