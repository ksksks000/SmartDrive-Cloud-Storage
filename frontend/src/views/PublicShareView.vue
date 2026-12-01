<template>
  <div class="public-share">
    <div class="card" v-loading="loading">
      <template v-if="share">
        <h2 class="title">{{ share.fileName }}</h2>
        <div class="meta">
          <span>{{ formatSize(share.size) }}</span>
          <span>{{ share.mimeType || '未知类型' }}</span>
          <span v-if="share.expireAt">有效期至 {{ formatTime(share.expireAt) }}</span>
          <span v-else>永久有效</span>
        </div>

        <el-input v-if="share.extractRequired" v-model="extractCode" class="extract-input" placeholder="请输入提取码" />
        <el-button type="primary" class="download-btn" @click="download">下载文件</el-button>
      </template>
      <el-empty v-else description="分享不存在或已失效" />
    </div>
  </div>
</template>

<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { useRoute } from 'vue-router'
import { getPublicShare, publicDownloadUrl } from '../api/share'
import { formatSize } from '../api/upload'

const route = useRoute()
const share = ref<any>()
const extractCode = ref('')
const loading = ref(false)

onMounted(load)

async function load() {
  loading.value = true
  try {
    const res: any = await getPublicShare(route.params.code as string)
    share.value = res.data
  } finally {
    loading.value = false
  }
}

function download() {
  window.location.href = publicDownloadUrl(route.params.code as string, extractCode.value)
}

function formatTime(value: string) {
  return new Date(value).toLocaleString('zh-CN', { hour12: false })
}
</script>

<style scoped>
.public-share {
  min-height: 100vh;
  display: flex;
  align-items: center;
  justify-content: center;
  background: #f4f6f8;
}
.card {
  width: 420px;
  background: #fff;
  border-radius: 10px;
  padding: 32px;
  box-shadow: 0 4px 18px rgba(15, 23, 42, 0.08);
}
.title {
  margin: 0 0 16px;
  font-size: 20px;
  font-weight: 600;
  word-break: break-all;
}
.meta {
  display: flex;
  gap: 12px;
  color: #64748b;
  font-size: 13px;
  margin-bottom: 20px;
}
.extract-input {
  margin-bottom: 12px;
}
.download-btn {
  width: 100%;
}
</style>
