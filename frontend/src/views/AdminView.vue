<template>
  <div class="admin-view">
    <el-tabs v-model="activeTab" @tab-change="loadActive">
      <el-tab-pane label="用户管理" name="users">
        <div class="toolbar">
          <el-input v-model="userKeyword" class="search-input" placeholder="搜索用户名/邮箱/昵称" clearable @keyup.enter="loadUsers" />
          <el-button type="primary" @click="loadUsers">搜索</el-button>
        </div>
        <el-table :data="users" v-loading="userLoading">
          <el-table-column label="ID" width="80" prop="id" />
          <el-table-column label="用户名" min-width="140" prop="username" />
          <el-table-column label="邮箱" min-width="180" prop="email" />
          <el-table-column label="昵称" min-width="120" prop="nickname" />
          <el-table-column label="角色" width="100">
            <template #default="{ row }">
              <el-tag :type="row.admin ? 'danger' : 'info'">{{ row.admin ? '管理员' : '用户' }}</el-tag>
            </template>
          </el-table-column>
          <el-table-column label="状态" width="100">
            <template #default="{ row }">
              <el-switch
                v-model="row.status"
                :active-value="1"
                :inactive-value="2"
                :disabled="row.admin"
                @change="onUserStatusChange(row)"
              />
            </template>
          </el-table-column>
          <el-table-column label="创建时间" width="170">
            <template #default="{ row }">{{ formatTime(row.createdAt) }}</template>
          </el-table-column>
        </el-table>
      </el-tab-pane>

      <el-tab-pane label="租户管理" name="tenants">
        <el-table :data="tenants" v-loading="tenantLoading">
          <el-table-column label="ID" width="80" prop="id" />
          <el-table-column label="租户名" min-width="160" prop="name" />
          <el-table-column label="负责人" min-width="120" prop="ownerName" />
          <el-table-column label="已用容量" width="120">
            <template #default="{ row }">{{ formatSize(row.capacityUsed) }}</template>
          </el-table-column>
          <el-table-column label="总容量" width="140">
            <template #default="{ row }">{{ formatSize(row.capacityTotal) }}</template>
          </el-table-column>
          <el-table-column label="状态" width="100">
            <template #default="{ row }">
              <el-tag :type="row.status === 1 ? 'success' : 'danger'">{{ row.status === 1 ? '正常' : '禁用' }}</el-tag>
            </template>
          </el-table-column>
          <el-table-column label="创建时间" width="170">
            <template #default="{ row }">{{ formatTime(row.createdAt) }}</template>
          </el-table-column>
          <el-table-column label="操作" width="120">
            <template #default="{ row }">
              <el-button link type="primary" @click="openQuota(row)">调整配额</el-button>
            </template>
          </el-table-column>
        </el-table>
      </el-tab-pane>
    </el-tabs>

    <el-dialog v-model="quotaVisible" title="调整租户配额" width="420px">
      <el-form label-width="100px">
        <el-form-item label="租户名">
          <span>{{ editingTenant?.name }}</span>
        </el-form-item>
        <el-form-item label="总容量 GB">
          <el-input-number v-model="quotaGb" :min="1" :max="10240" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="quotaVisible = false">取消</el-button>
        <el-button type="primary" @click="saveQuota">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { listUsers, updateUserStatus, listTenants, updateTenantQuota } from '../api/admin'
import { formatSize } from '../api/upload'

const activeTab = ref('users')
const users = ref<any[]>([])
const tenants = ref<any[]>([])
const userKeyword = ref('')
const userLoading = ref(false)
const tenantLoading = ref(false)
const quotaVisible = ref(false)
const editingTenant = ref<any>()
const quotaGb = ref(10)

onMounted(loadUsers)

function loadActive() {
  if (activeTab.value === 'users') {
    loadUsers()
  } else {
    loadTenants()
  }
}

async function loadUsers() {
  userLoading.value = true
  try {
    const res: any = await listUsers(userKeyword.value, 1, 50)
    users.value = res.data.records
  } finally {
    userLoading.value = false
  }
}

async function loadTenants() {
  tenantLoading.value = true
  try {
    const res: any = await listTenants(1, 50)
    tenants.value = res.data.records
  } finally {
    tenantLoading.value = false
  }
}

async function onUserStatusChange(row: any) {
  const next = row.status === 1 ? '启用' : '禁用'
  await ElMessageBox.confirm(`确定${next}用户 ${row.username} 吗？`, '状态变更', { type: 'warning' })
  await updateUserStatus(row.id, row.status)
  ElMessage.success(`已${next}`)
}

function openQuota(row: any) {
  editingTenant.value = row
  quotaGb.value = Math.ceil(row.capacityTotal / 1024 / 1024 / 1024)
  quotaVisible.value = true
}

async function saveQuota() {
  if (!editingTenant.value) return
  await updateTenantQuota(editingTenant.value.id, quotaGb.value * 1024 * 1024 * 1024)
  ElMessage.success('配额已更新')
  quotaVisible.value = false
  loadTenants()
}

function formatTime(value: string) {
  return new Date(value).toLocaleString('zh-CN', { hour12: false })
}
</script>

<style scoped>
.toolbar {
  display: flex;
  align-items: center;
  gap: 8px;
  margin-bottom: 16px;
}
.search-input {
  width: 260px;
}
</style>
