<template>
  <el-container class="layout">
    <el-aside width="220px" class="aside">
      <div class="logo">网盘</div>
      <el-menu router :default-active="route.path">
        <el-menu-item index="/files">
          <el-icon><Folder /></el-icon>
          <span>我的文件</span>
        </el-menu-item>
        <el-menu-item index="/shares">
          <el-icon><Share /></el-icon>
          <span>我的分享</span>
        </el-menu-item>
        <el-menu-item index="/recycle">
          <el-icon><Delete /></el-icon>
          <span>回收站</span>
        </el-menu-item>
        <el-menu-item index="/ai">
          <el-icon><ChatDotRound /></el-icon>
          <span>AI 助手</span>
        </el-menu-item>
        <el-menu-item v-if="userStore.userInfo?.admin" index="/admin">
          <el-icon><Setting /></el-icon>
          <span>管理后台</span>
        </el-menu-item>
      </el-menu>
    </el-aside>
    <el-container>
      <el-header class="header">
        <span>{{ userStore.userInfo?.tenantName || '团队空间' }}</span>
        <div class="header-right">
          <span>{{ userStore.userInfo?.nickname || userStore.userInfo?.username }}</span>
          <el-button link type="danger" @click="onLogout">退出登录</el-button>
        </div>
      </el-header>
      <el-main>
        <router-view />
      </el-main>
    </el-container>
  </el-container>
</template>

<script setup lang="ts">
import { onMounted } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { Folder, Share, Delete, ChatDotRound, Setting } from '@element-plus/icons-vue'
import { logout, getMe } from '../api/auth'
import { useUserStore } from '../stores/user'
import FileListView from '../components/FileListView.vue'

const route = useRoute()
const router = useRouter()
const userStore = useUserStore()

onMounted(async () => {
  try {
    const res: any = await getMe()
    userStore.setUserInfo(res.data)
  } catch {
    /* 拦截器已处理跳转 */
  }
})

async function onLogout() {
  try {
    await logout(userStore.refreshToken)
  } finally {
    userStore.clear()
    router.push('/login')
  }
}
</script>

<style scoped>
.layout {
  height: 100vh;
}
.aside {
  background: #fff;
  border-right: 1px solid #e6e8eb;
}
.logo {
  padding: 20px;
  font-size: 20px;
  font-weight: 600;
}
.header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  background: #fff;
  border-bottom: 1px solid #e6e8eb;
}
.header-right {
  display: flex;
  align-items: center;
  gap: 12px;
}
</style>

