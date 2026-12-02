<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { createItem, getMyItem, updateItem } from '@/api/items'
import { useDictStore } from '@/stores/dict'
import { useAuthStore } from '@/stores/auth'
import { ITEM_TYPES } from '@/utils/format'

const route = useRoute()
const router = useRouter()
const dict = useDictStore()
const auth = useAuthStore()

const editing = computed(() => Boolean(route.params.id))
const loading = ref(false)
const submitting = ref(false)
const formRef = ref(null)

const form = reactive({
  type: 'FOUND',
  title: '',
  categoryId: null,
  locationId: null,
  eventTime: '',
  description: '',
  contactName: '',
  contactPhone: ''
})

const rules = {
  type: [{ required: true, message: '请选择信息类型', trigger: 'change' }],
  title: [
    { required: true, message: '请填写标题', trigger: 'blur' },
    { max: 80, message: '标题最长 80 个字符', trigger: 'blur' }
  ],
  categoryId: [{ required: true, message: '请选择分类', trigger: 'change' }],
  locationId: [{ required: true, message: '请选择地点', trigger: 'change' }],
  eventTime: [{ required: true, message: '请选择发生时间', trigger: 'change' }],
  description: [
    { required: true, message: '请填写描述', trigger: 'blur' },
    { max: 1000, message: '描述最长 1000 个字符', trigger: 'blur' }
  ],
  contactName: [{ required: true, message: '请填写联系人', trigger: 'blur' }],
  contactPhone: [
    { required: true, message: '请填写联系电话', trigger: 'blur' },
    { pattern: /^1[3-9]\d{9}$/, message: '手机号格式不正确', trigger: 'blur' }
  ]
}

async function loadForEdit() {
  loading.value = true
  try {
    const data = await getMyItem(route.params.id)
    Object.assign(form, {
      type: data.type,
      title: data.title,
      categoryId: data.categoryId,
      locationId: data.locationId,
      eventTime: data.eventTime,
      description: data.description,
      contactName: data.contactName,
      contactPhone: data.contactPhone
    })
  } catch {
    ElMessage.error('信息不存在或无权编辑')
    router.replace('/my/items')
  } finally {
    loading.value = false
  }
}

async function submit() {
  const valid = await formRef.value?.validate().catch(() => false)
  if (!valid) return

  submitting.value = true
  try {
    const payload = { ...form }
    if (editing.value) {
      await updateItem(route.params.id, payload)
      ElMessage.success('已保存，修改后将重新进入审核')
      router.replace('/my/items')
    } else {
      await createItem(payload)
      ElMessage.success('发布成功，等待管理员审核通过后公开')
      router.replace('/my/items')
    }
  } finally {
    submitting.value = false
  }
}

onMounted(async () => {
  await dict.load()
  // 联系人默认填当前用户昵称，减少重复输入
  form.contactName = auth.user?.nickname || ''
  if (editing.value) loadForEdit()
})
</script>

<template>
  <div class="form-page">
    <el-page-header
      :content="editing ? '编辑失物信息' : '发布失物信息'"
      @back="router.back()"
    />

    <el-card v-loading="loading" shadow="never" class="panel">
      <el-alert
        type="info"
        :closable="false"
        show-icon
        :title="editing
          ? '修改已公开或认领中的信息会重新进入待审核状态，审核期间对外不可见。'
          : '发布后需管理员审核通过才会公开；请如实填写，联系方式仅在认领被接受后对双方可见。'"
        class="tip"
      />

      <el-form ref="formRef" :model="form" :rules="rules" label-width="92px" class="form">
        <el-form-item label="信息类型" prop="type">
          <el-radio-group v-model="form.type">
            <el-radio v-for="type in ITEM_TYPES" :key="type.value" :value="type.value">
              {{ type.label }}
            </el-radio>
          </el-radio-group>
          <div class="form__hint">
            {{ ITEM_TYPES.find((t) => t.value === form.type)?.tip }}
          </div>
        </el-form-item>

        <el-form-item label="标题" prop="title">
          <el-input v-model="form.title" maxlength="80" show-word-limit placeholder="一句话说清物品，例如：黑色雨伞，图书馆一楼丢失" />
        </el-form-item>

        <el-form-item label="分类" prop="categoryId">
          <el-select v-model="form.categoryId" placeholder="请选择分类" class="form__control">
            <el-option v-for="item in dict.categories" :key="item.id" :label="item.name" :value="item.id" />
          </el-select>
        </el-form-item>

        <el-form-item label="地点" prop="locationId">
          <el-select v-model="form.locationId" placeholder="请选择地点" filterable class="form__control">
            <el-option-group
              v-for="group in dict.locationGroups"
              :key="group.name"
              :label="group.name"
            >
              <el-option v-for="item in group.options" :key="item.id" :label="item.name" :value="item.id" />
            </el-option-group>
          </el-select>
        </el-form-item>

        <el-form-item label="发生时间" prop="eventTime">
          <el-date-picker
            v-model="form.eventTime"
            type="datetime"
            placeholder="选择丢失/捡到的时间"
            value-format="YYYY-MM-DDTHH:mm:ss"
            :disabled-date="(date) => date.getTime() > Date.now()"
            class="form__control"
          />
        </el-form-item>

        <el-form-item label="详细描述" prop="description">
          <el-input
            v-model="form.description"
            type="textarea"
            :rows="4"
            maxlength="1000"
            show-word-limit
            placeholder="描述外观、颜色、品牌、特殊标记等，便于核验与匹配"
          />
        </el-form-item>

        <el-form-item label="联系人" prop="contactName">
          <el-input v-model="form.contactName" maxlength="40" class="form__control" />
        </el-form-item>

        <el-form-item label="联系电话" prop="contactPhone">
          <el-input v-model="form.contactPhone" maxlength="11" class="form__control" placeholder="11 位手机号，仅认领通过后对双方可见" />
        </el-form-item>

        <el-form-item>
          <el-button type="primary" :loading="submitting" @click="submit">
            {{ editing ? '保存修改' : '提交审核' }}
          </el-button>
          <el-button @click="router.back()">取消</el-button>
        </el-form-item>
      </el-form>
    </el-card>
  </div>
</template>

<style scoped>
.form-page {
  display: flex;
  flex-direction: column;
  gap: 16px;
}

.panel {
  max-width: 820px;
}

.tip {
  margin-bottom: 18px;
}

.form__control {
  width: 100%;
}

.form__hint {
  width: 100%;
  margin-top: 4px;
  font-size: 12px;
  color: var(--el-text-color-secondary);
}
</style>
