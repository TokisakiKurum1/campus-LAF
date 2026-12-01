<script setup>
import { reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { useAuthStore } from '@/stores/auth'

const router = useRouter()
const auth = useAuthStore()

const formRef = ref()
const submitting = ref(false)

const form = reactive({
  studentNo: '',
  nickname: '',
  password: '',
  confirmPassword: ''
})

function validateConfirm(rule, value, callback) {
  if (!value) {
    callback(new Error('请再次输入密码'))
  } else if (value !== form.password) {
    callback(new Error('两次输入的密码不一致'))
  } else {
    callback()
  }
}

const rules = {
  studentNo: [
    { required: true, message: '请输入学号', trigger: 'blur' },
    { pattern: /^\d{7,12}$/, message: '学号必须是 7–12 位数字', trigger: 'blur' }
  ],
  nickname: [
    { required: true, message: '请输入昵称', trigger: 'blur' },
    { min: 2, max: 20, message: '昵称长度需在 2–20 个字符之间', trigger: 'blur' }
  ],
  password: [
    { required: true, message: '请输入密码', trigger: 'blur' },
    { min: 8, max: 64, message: '密码长度需在 8–64 位之间', trigger: 'blur' },
    {
      pattern: /^(?=.*[A-Za-z])(?=.*\d).+$/,
      message: '密码必须同时包含字母和数字',
      trigger: 'blur'
    }
  ],
  confirmPassword: [{ validator: validateConfirm, trigger: 'blur' }]
}

async function handleSubmit() {
  if (!formRef.value) return
  const valid = await formRef.value.validate().catch(() => false)
  if (!valid) return

  submitting.value = true
  try {
    await auth.register({
      studentNo: form.studentNo.trim(),
      nickname: form.nickname.trim(),
      password: form.password
    })
    // 注册成功后直接登录，省一次手动输入
    await auth.login({ studentNo: form.studentNo.trim(), password: form.password })
    ElMessage.success('注册成功，已自动登录')
    await router.replace('/')
  } catch {
    // 注册失败（如学号已存在）由响应拦截器提示
  } finally {
    submitting.value = false
  }
}
</script>

<template>
  <div class="auth">
    <el-card class="auth__card" shadow="never">
      <div class="auth__brand">
        <h1>注册账号</h1>
        <p>注册后自动绑定学生角色</p>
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

        <el-form-item label="昵称" prop="nickname">
          <el-input v-model="form.nickname" placeholder="2–20 个字符" maxlength="20" />
        </el-form-item>

        <el-form-item label="密码" prop="password">
          <el-input
            v-model="form.password"
            type="password"
            show-password
            placeholder="至少 8 位，含字母和数字"
            autocomplete="new-password"
          />
        </el-form-item>

        <el-form-item label="确认密码" prop="confirmPassword">
          <el-input
            v-model="form.confirmPassword"
            type="password"
            show-password
            placeholder="再次输入密码"
            autocomplete="new-password"
            @keyup.enter="handleSubmit"
          />
        </el-form-item>

        <el-button
          type="primary"
          class="auth__submit"
          :loading="submitting"
          native-type="submit"
        >
          注册并登录
        </el-button>
      </el-form>

      <div class="auth__footer">
        已经有账号？
        <router-link to="/login">去登录</router-link>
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
