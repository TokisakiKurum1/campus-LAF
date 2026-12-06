<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { createItem, getMyItem, updateItem, uploadImage } from '@/api/items'
import { suggestCategory } from '@/api/ai'
import { useDictStore } from '@/stores/dict'
import { useAuthStore } from '@/stores/auth'
import { ITEM_TYPES } from '@/utils/format'

const MAX_IMAGES = 9
const MAX_IMAGE_SIZE = 2 * 1024 * 1024
const ALLOWED_IMAGE_TYPES = ['image/jpeg', 'image/png', 'image/webp']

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
  contactPhone: '',
  /** 图片地址列表，第一张作为列表封面；顺序即展示顺序 */
  images: []
})

const uploading = ref(false)

/** AI 分类建议：只做推荐，用户点击标签才写入表单 */
const aiLoading = ref(false)
const aiResult = ref(null)

async function askAi() {
  if (!form.title.trim() && !form.description.trim()) {
    ElMessage.warning('请先填写标题或描述，AI 才有依据')
    return
  }
  aiLoading.value = true
  try {
    aiResult.value = await suggestCategory({
      type: form.type,
      title: form.title,
      description: form.description
    })
    if (!aiResult.value.available) {
      ElMessage.info(aiResult.value.note || 'AI 暂时不可用，请手动选择')
    }
  } finally {
    aiLoading.value = false
  }
}

function applyCategory(suggestion) {
  form.categoryId = suggestion.id
  ElMessage.success(`已应用分类：${suggestion.name}`)
}

function applyLocation(suggestion) {
  form.locationId = suggestion.id
  ElMessage.success(`已应用地点：${suggestion.name}`)
}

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
      contactPhone: data.contactPhone,
      images: data.images ?? []
    })
  } catch {
    ElMessage.error('信息不存在或无权编辑')
    router.replace('/my/items')
  } finally {
    loading.value = false
  }
}

/**
 * el-upload 的自定义上传：前端先做一次大小与类型预检，再交给后端
 * /api/uploads/image（后端还会校验扩展名、文件头魔数与 2MB 上限）。
 */
async function uploadRequest(options) {
  const file = options.file
  if (form.images.length >= MAX_IMAGES) {
    ElMessage.warning(`最多上传 ${MAX_IMAGES} 张图片`)
    return
  }
  if (file.size > MAX_IMAGE_SIZE) {
    ElMessage.error('单张图片不能超过 2MB')
    return
  }
  if (!ALLOWED_IMAGE_TYPES.includes(file.type)) {
    ElMessage.error('只支持 JPG、PNG、WebP 格式')
    return
  }
  uploading.value = true
  try {
    const data = await uploadImage(file)
    form.images.push(data.url)
    ElMessage.success('图片已上传，第一张会作为列表封面')
  } finally {
    uploading.value = false
  }
}

function setCover(index) {
  const [image] = form.images.splice(index, 1)
  form.images.unshift(image)
}

function removeImage(index) {
  form.images.splice(index, 1)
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

        <el-form-item label="AI 助手">
          <div class="ai-assist">
            <el-button :loading="aiLoading" @click="askAi">AI 帮我分类</el-button>
            <span class="form__hint">根据标题与描述推荐分类和地点，点击标签即可填入，仍可手动修改</span>
            <div v-if="aiResult?.categories?.length" class="ai-assist__row">
              <span class="ai-assist__label">分类建议</span>
              <el-tag
                v-for="suggestion in aiResult.categories"
                :key="suggestion.id"
                type="success"
                effect="plain"
                class="ai-assist__tag"
                @click="applyCategory(suggestion)"
              >
                {{ suggestion.name }} · {{ Math.round((suggestion.confidence || 0) * 100) }}%
              </el-tag>
            </div>
            <div v-if="aiResult?.locations?.length" class="ai-assist__row">
              <span class="ai-assist__label">地点建议</span>
              <el-tag
                v-for="suggestion in aiResult.locations"
                :key="suggestion.id"
                type="warning"
                effect="plain"
                class="ai-assist__tag"
                @click="applyLocation(suggestion)"
              >
                {{ suggestion.name }} · {{ Math.round((suggestion.confidence || 0) * 100) }}%
              </el-tag>
            </div>
            <div v-if="aiResult?.note" class="form__hint">{{ aiResult.note }}</div>
          </div>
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

        <el-form-item label="物品图片">
          <div class="images">
            <div v-for="(image, index) in form.images" :key="image" class="images__item">
              <img :src="image" :alt="`物品图片 ${index + 1}`" />
              <span v-if="index === 0" class="images__cover">封面</span>
              <div class="images__ops">
                <el-button v-if="index > 0" link size="small" @click="setCover(index)">设为封面</el-button>
                <el-button link type="danger" size="small" @click="removeImage(index)">删除</el-button>
              </div>
            </div>

            <el-upload
              v-if="form.images.length < MAX_IMAGES"
              :show-file-list="false"
              :http-request="uploadRequest"
              accept="image/jpeg,image/png,image/webp"
              :disabled="uploading"
            >
              <div class="images__add" :class="{ 'is-loading': uploading }">
                <span>{{ uploading ? '上传中…' : '＋' }}</span>
              </div>
            </el-upload>
          </div>
          <div class="form__hint">
            最多 {{ MAX_IMAGES }} 张，单张不超过 2MB，支持 JPG / PNG / WebP；第一张作为列表缩略图。
          </div>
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

/* AI 建议区：标签可点击填入，视觉上和普通表单项区分开 */
.ai-assist {
  display: flex;
  flex-direction: column;
  gap: 8px;
  width: 100%;
}

.ai-assist__row {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 8px;
}

.ai-assist__label {
  font-size: 12px;
  color: var(--el-text-color-secondary);
}

.ai-assist__tag {
  cursor: pointer;
}

.images {
  display: flex;
  flex-wrap: wrap;
  gap: 10px;
}.images__item {
  position: relative;
  width: 104px;
  height: 104px;
  border-radius: 10px;
  overflow: hidden;
  border: 1px solid var(--el-border-color-lighter);
  background: #f5f7fa;
}

.images__item img {
  width: 100%;
  height: 100%;
  object-fit: cover;
  display: block;
}

.images__cover {
  position: absolute;
  left: 6px;
  top: 6px;
  padding: 1px 6px;
  border-radius: 8px;
  font-size: 11px;
  color: #fff;
  background: var(--el-color-primary);
}

.images__ops {
  position: absolute;
  inset: auto 0 0 0;
  display: flex;
  justify-content: center;
  gap: 2px;
  padding: 2px 0;
  background: rgba(0, 0, 0, 0.45);
}

.images__ops :deep(.el-button) {
  color: #fff;
  font-size: 12px;
}

.images__add {
  width: 104px;
  height: 104px;
  border-radius: 10px;
  border: 1px dashed var(--el-border-color);
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 22px;
  color: var(--el-text-color-placeholder);
  cursor: pointer;
  transition: border-color 0.15s ease, color 0.15s ease;
}

.images__add:hover {
  border-color: var(--el-color-primary);
  color: var(--el-color-primary);
}

.images__add.is-loading {
  font-size: 12px;
  cursor: wait;
}
</style>
