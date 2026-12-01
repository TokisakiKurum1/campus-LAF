<script setup>
import { reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { useAuthStore } from '@/stores/auth'

const router = useRouter()
const route = useRoute()
const auth = useAuthStore()

const formRef = ref()
const submitting = ref(false)

const form = reactive({
  studentNo: '',
  password: ''
})

const rules = {
  studentNo: [
    { required: true, message: '请输入学号', trigger: 'blur' },
    { pattern: /^\d{7,12}$/, message: '学号必须是 7–12 位数字', trigger: 'blur' }
  ],
  password: [
    { required: true, message: '请输入密码', trigger: 'blur' },
    { min: 8, max: 64, message: '密码长度需在 8–64 位之间', trigger: 'blur' }
  ]
}

async function handleSubmit() {
  if (!formRef.value) return
  const valid = await formRef.value.validate().catch(() => false)
  if (!valid) return

  submitting.value = true
  try {
    await auth.login({ studentNo: form.studentNo.trim(), password: form.password })
    ElMessage.success(`欢迎回来，${auth.displayName}`)
    const redirect = typeof route.query.redirect === 'string' ? route.query.redirect : '/'
    await router.replace(redirect)
  } catch {
    // 具体文案由响应拦截器统一提示，这里不重复弹窗
  } finally {
    submitting.value = false
  }
}
</script>

<template>
  <div class="auth">
    <el-card class="auth__card" shadow="never">
      <div class="auth__brand">
        <h1>校园失物招领</h1>
        <p>使用学号登录，未注册请先注册</p>
      </div>

      <el-form
        ref="formRef"
        :model="form"
        :rules="rules"
        label-position="top"
        size="large"
        @submit.prevent="handleSubmit"
      >
        <el-form-item label="学号" prop="studentNo">
          <el-input v-model="form.studentNo" placeholder="7–12 位数字" autocomplete="username" />
        </el-form-item>

        <el-form-item label="密码" prop="password">
          <el-input
            v-model="form.password"
            type="password"
            show-password
            placeholder="至少 8 位，含字母和数字"
            autocomplete="current-password"
            @keyup.enter="handleSubmit"
          />
        </el-form-item>

        <el-button
          type="primary"
          class="auth__submit"
          :loading="submitting"
          native-type="submit"
        >
          登录
        </el-button>
      </el-form>

      <div class="auth__footer">
        还没有账号？
        <router-link to="/register">注册</router-link>
      </div>
    </el-card>
  </div>
</template>

<style scoped>
.auth {
  display: flex;
  justify-content: center;
  padding: 40px 0;
}

.auth__card {
  width: 100%;
  max-width: 420px;
}

.auth__brand {
  margin-bottom: 20px;
  text-align: center;
}

.auth__brand h1 {
  margin: 0 0 6px;
  font-size: 22px;
}

.auth__brand p {
  margin: 0;
  font-size: 13px;
  color: var(--el-text-color-secondary);
}

.auth__submit {
  width: 100%;
}

.auth__footer {
  margin-top: 16px;
  text-align: center;
  font-size: 13px;
  color: var(--el-text-color-secondary);
}
</style>
