<template>
  <div class="file-view" @dragover.prevent="dragging = true" @dragleave="dragging = false" @drop.prevent="onDrop">
    <div class="toolbar">
      <el-breadcrumb separator="/">
        <el-breadcrumb-item v-for="item in breadcrumb" :key="item.id">
          <a @click.prevent="enterDir(item.id)">{{ item.name }}</a>
        </el-breadcrumb-item>
      </el-breadcrumb>
      <div class="toolbar-actions">
        <el-button @click="onMkdir">新建文件夹</el-button>
        <el-button type="primary" @click="pickFiles">上传文件</el-button>
        <el-button @click="load">刷新</el-button>
      </div>
    </div>

    <div class="search-bar">
      <el-input v-model="searchKeyword" class="search-input" placeholder="按文件名搜索" clearable @keyup.enter="onSearch" />
      <el-select v-model="searchType" class="type-select" @change="onTypeChange">
        <el-option label="全部类型" value="" />
        <el-option label="图片" value="image" />
        <el-option label="视频" value="video" />
        <el-option label="音频" value="audio" />
        <el-option label="文档" value="doc" />
        <el-option label="压缩包" value="archive" />
        <el-option label="其他" value="other" />
      </el-select>
      <el-button type="primary" @click="onSearch">搜索</el-button>
    </div>

    <el-table :data="records" v-loading="loading" @row-dblclick="onRowDblClick">
      <el-table-column label="名称" min-width="320">
        <template #default="{ row }">
          <span class="file-name" @click="onNameClick(row)">
            <el-icon v-if="row.type === 1" class="dir-icon"><Folder /></el-icon>
            <el-icon v-else class="file-icon"><Document /></el-icon>
            {{ row.name }}
          </span>
        </template>
      </el-table-column>
      <el-table-column label="大小" width="110">
        <template #default="{ row }">{{ row.type === 1 ? '-' : formatSize(row.size) }}</template>
      </el-table-column>
      <el-table-column label="类型" width="90">
        <template #default="{ row }">{{ row.type === 1 ? '文件夹' : '文件' }}</template>
      </el-table-column>
      <el-table-column label="修改时间" width="180">
        <template #default="{ row }">{{ row.updatedAt?.replace('T', ' ').slice(0, 19) }}</template>
      </el-table-column>
      <el-table-column label="操作" width="260">
        <template #default="{ row }">
          <el-button v-if="row.type === 2" link type="primary" @click="onDownload(row)">下载</el-button>
          <el-button v-if="row.type === 2" link type="primary" @click="openShare(row)">分享</el-button>
          <el-button link type="primary" @click="onRename(row)">重命名</el-button>
          <el-button link type="primary" @click="openMoveDialog(row)">移动</el-button>
          <el-button v-if="isSearching" link type="primary" @click="onGoToDir(row)">前往目录</el-button>
          <el-button link type="danger" @click="onDelete(row)">删除</el-button>
        </template>
      </el-table-column>
    </el-table>

    <div class="pagination">
      <el-pagination
        v-model:current-page="page"
        :page-size="size"
        :total="total"
        layout="total, prev, pager, next"
        background
      />
    </div>

    <input ref="fileInput" type="file" multiple style="display: none" @change="onPickFiles" />

    <el-dialog v-model="moveVisible" title="移动到" width="420px">
      <el-tree
        :props="treeProps"
        lazy
        node-key="id"
        :load="loadTreeNode"
        @node-click="onNodeClick"
      />
      <template #footer>
        <el-button @click="moveVisible = false">取消</el-button>
        <el-button type="primary" @click="confirmMove">确定</el-button>
      </template>
    </el-dialog>

    <div v-if="dragging" class="drag-mask">
      <div class="drag-tip">松开鼠标上传到当前目录</div>
    </div>

    <UploadPanel v-if="panelVisible" :tasks="tasks" @close="panelVisible = false" />
    <ShareDialog v-model:visible="shareVisible" :file-id="sharingFileId" />
  </div>
</template>

<script setup lang="ts">
import { onMounted, reactive, ref, watch } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Folder, Document } from '@element-plus/icons-vue'
import { listFiles, searchFiles, getBreadcrumb, mkdir, rename, moveFile, removeFile } from '../api/files'
import { uploadFile, formatSize, type UploadTask } from '../api/upload'
import http from '../api/http'
import UploadPanel from './UploadPanel.vue'
import ShareDialog from './ShareDialog.vue'

const dirId = ref(0)
const breadcrumb = ref<{ id: number; name: string }[]>([])
const records = ref<any[]>([])
const total = ref(0)
const page = ref(1)
const size = 20
const loading = ref(false)
const dragging = ref(false)
const fileInput = ref<HTMLInputElement>()
const tasks = ref<UploadTask[]>([])
const panelVisible = ref(false)
const moveVisible = ref(false)
const movingFile = ref<any>(null)
const targetDirId = ref<number | null>(null)
const shareVisible = ref(false)
const sharingFileId = ref(0)
const searchKeyword = ref('')
const searchType = ref('')
const isSearching = ref(false)
const treeProps = { label: 'name' }

onMounted(load)
watch([dirId, page], load)

async function load() {
  loading.value = true
  try {
    if (searchKeyword.value.trim()) {
      isSearching.value = true
      const result: any = await searchFiles(searchKeyword.value.trim(), searchType.value, page.value, size)
      records.value = result.data.records
      total.value = result.data.total
      return
    }
    isSearching.value = false
    const list: any = await listFiles(dirId.value, page.value, size)
    records.value = list.data.records
    total.value = list.data.total
    const crumb: any = await getBreadcrumb(dirId.value)
    breadcrumb.value = crumb.data
  } finally {
    loading.value = false
  }
}

function onSearch() {
  page.value = 1
  load()
}

function onTypeChange() {
  page.value = 1
  load()
}

function onGoToDir(row: any) {
  searchKeyword.value = ''
  searchType.value = ''
  const targetDir = row.parentId || 0
  if (dirId.value === targetDir) {
    page.value = 1
    load()
    return
  }
  enterDir(targetDir)
}

function openShare(row: any) {
  sharingFileId.value = row.id
  shareVisible.value = true
}

function enterDir(id: number) {
  dirId.value = id
  page.value = 1
}

function onNameClick(row: any) {
  if (row.type === 1) {
    enterDir(row.id)
  }
}

function onRowDblClick(row: any) {
  if (row.type === 1) {
    enterDir(row.id)
  }
}

async function onMkdir() {
  const result = await ElMessageBox.prompt('请输入文件夹名称', '新建文件夹', { inputValue: '' })
  if (!result.value) return
  await mkdir(dirId.value, result.value)
  ElMessage.success('创建成功')
  load()
}

async function onRename(row: any) {
  const result = await ElMessageBox.prompt('请输入新名称', '重命名', { inputValue: row.name })
  if (!result.value || result.value === row.name) return
  await rename(row.id, result.value)
  ElMessage.success('重命名成功')
  load()
}

function openMoveDialog(row: any) {
  movingFile.value = row
  targetDirId.value = null
  moveVisible.value = true
}

function loadTreeNode(node: any, resolve: (data: any[]) => void) {
  if (node.level === 0) {
    resolve([{ id: 0, name: '全部文件' }])
    return
  }
  listFiles(node.data.id, 1, 100).then((res: any) => {
    resolve(res.data.records.filter((item: any) => item.type === 1))
  })
}

function onNodeClick(data: any) {
  targetDirId.value = data.id
}

async function confirmMove() {
  if (targetDirId.value === null) {
    ElMessage.warning('请选择目标目录')
    return
  }
  if (targetDirId.value === movingFile.value.parentId) {
    ElMessage.info('已在目标目录中')
    moveVisible.value = false
    return
  }
  await moveFile(movingFile.value.id, targetDirId.value)
  ElMessage.success('移动成功')
  moveVisible.value = false
  load()
}

async function onDelete(row: any) {
  await ElMessageBox.confirm(`确定将“${row.name}”移入回收站吗？`, '删除确认', { type: 'warning' })
  await removeFile(row.id)
  ElMessage.success('已移入回收站')
  load()
}

function pickFiles() {
  fileInput.value?.click()
}

function onPickFiles(event: Event) {
  const input = event.target as HTMLInputElement
  enqueueUploads(Array.from(input.files || []))
  input.value = ''
}

function onDrop(event: DragEvent) {
  dragging.value = false
  enqueueUploads(Array.from(event.dataTransfer?.files || []))
}

async function enqueueUploads(files: File[]) {
  if (files.length === 0) return
  panelVisible.value = true
  const pending = files.map(file => {
    const key = `${file.name}-${file.size}-${Date.now()}-${Math.random()}`
    const patchSink = reactive<Partial<UploadTask>>({ key, name: file.name, size: file.size, status: 'waiting', progress: 0, parentDirId: dirId.value })
    tasks.value.push(patchSink as UploadTask)
    return { file, key, patchSink }
  })
  for (const item of pending) {
    try {
      await uploadFile(item.file, dirId.value, item.key, patch => Object.assign(item.patchSink, patch))
      ElMessage.success(`${item.file.name} 上传成功`)
    } catch {
      /* 状态已标记失败 */
    }
  }
  load()
}

async function onDownload(row: any) {
  const res: any = await http.get(`/files/${row.id}/download`, { responseType: 'blob' })
  const url = URL.createObjectURL(res.data)
  const link = document.createElement('a')
  link.href = url
  link.download = row.name
  link.click()
  URL.revokeObjectURL(url)
}
</script>

<style scoped>
.file-view {
  position: relative;
}
.toolbar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 12px;
}
.toolbar-actions {
  display: flex;
  gap: 8px;
}
.search-bar {
  display: flex;
  align-items: center;
  gap: 8px;
  margin-bottom: 12px;
}
.search-input {
  width: 260px;
}
.type-select {
  width: 130px;
}
.file-name {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  cursor: pointer;
}
.file-name:hover {
  color: var(--el-color-primary);
}
.dir-icon {
  color: #e6a23c;
}
.file-icon {
  color: #909399;
}
.pagination {
  margin-top: 12px;
  display: flex;
  justify-content: flex-end;
}
.drag-mask {
  position: absolute;
  inset: 0;
  background: rgba(64, 158, 255, 0.08);
  border: 2px dashed var(--el-color-primary);
  border-radius: 8px;
  display: flex;
  align-items: center;
  justify-content: center;
  z-index: 50;
}
.drag-tip {
  font-size: 16px;
  color: var(--el-color-primary);
  background: #fff;
  padding: 12px 24px;
  border-radius: 8px;
}
</style>

