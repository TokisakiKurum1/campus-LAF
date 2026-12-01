<script setup>
import { useRouter } from 'vue-router'
import { useAuthStore } from '@/stores/auth'

const router = useRouter()
const auth = useAuthStore()

function backHome() {
  router.replace('/')
}
</script>

<template>
  <el-result icon="warning" title="403" sub-title="当前账号没有访问该页面的权限">
    <template #extra>
      <el-button type="primary" @click="backHome">回到首页</el-button>
      <el-button v-if="!auth.isLoggedIn" @click="router.push('/login')">去登录</el-button>
    </template>
  </el-result>
</template>
