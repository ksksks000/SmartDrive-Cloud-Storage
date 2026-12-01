<template>
  <el-dialog :model-value="visible" title="创建分享" width="420px" @update:model-value="emit('update:visible', $event)">
    <el-form label-width="80px">
      <el-form-item label="有效期">
        <el-select v-model="expireDays">
          <el-option label="1 天" :value="1" />
          <el-option label="7 天" :value="7" />
          <el-option label="30 天" :value="30" />
          <el-option label="永久" :value="0" />
        </el-select>
      </el-form-item>
      <el-form-item label="提取码">
        <el-input v-model="extractCode" maxlength="8" show-word-limit placeholder="留空则无需提取码" />
      </el-form-item>
    </el-form>

    <el-alert v-if="result" type="success" :closable="false" class="result">
      <div>分享链接：{{ result.shareUrl }}</div>
      <div v-if="result.extractCode">提取码：{{ result.extractCode }}</div>
    </el-alert>

    <template #footer>
      <el-button @click="emit('update:visible', false)">取消</el-button>
      <el-button v-if="result" type="primary" @click="copyLink">复制链接</el-button>
      <el-button v-else type="primary" :loading="loading" @click="onCreate">创建</el-button>
    </template>
  </el-dialog>
</template>

<script setup lang="ts">
import { ref, watch } from 'vue'
import { ElMessage } from 'element-plus'
import { createShare } from '../api/share'

const props = defineProps<{ visible: boolean; fileId: number }>()
const emit = defineEmits(['update:visible'])
const expireDays = ref(7)
const extractCode = ref('')
const loading = ref(false)
const result = ref<{ shareUrl: string; extractCode?: string }>()

watch(() => props.visible, visible => {
  if (visible) {
    expireDays.value = 7
    extractCode.value = ''
    result.value = undefined
  }
})

async function onCreate() {
  loading.value = true
  try {
    const res: any = await createShare(props.fileId, expireDays.value, extractCode.value)
    const data = res.data
    result.value = {
      shareUrl: `${window.location.origin}/s/${data.shareCode}`,
      extractCode: data.extractCode
    }
    ElMessage.success('分享创建成功')
  } finally {
    loading.value = false
  }
}

async function copyLink() {
  if (!result.value) return
  await navigator.clipboard.writeText(result.value.shareUrl)
  ElMessage.success('链接已复制')
}
</script>

<style scoped>
.result {
  margin-top: 12px;
  line-height: 1.6;
}
</style>
