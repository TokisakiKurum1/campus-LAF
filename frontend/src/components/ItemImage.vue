<script setup>
import { computed, ref } from 'vue'

/**
 * 统一的物品图片组件：列表缩略图与详情大图共用，保证圆角、比例与占位样式一致。
 *
 * <p>图片地址来自后端 attachment 表（/uploads/xxx.png）。加载失败或没有图片时
 * 显示占位块，而不是浏览器默认的碎图图标。</p>
 */
const props = defineProps({
  /** 图片地址，空字符串表示没有图片 */
  src: { type: String, default: '' },
  /** 无障碍描述，一般传物品标题 */
  alt: { type: String, default: '' },
  /** CSS aspect-ratio，例如 '16 / 10' 或 '4 / 3' */
  ratio: { type: String, default: '16 / 10' },
  /** object-fit：缩略图用 cover 裁切，详情大图用 contain 完整展示 */
  fit: { type: String, default: 'cover' },
  /** 占位文案 */
  placeholder: { type: String, default: '暂无图片' },
  /** 占位图标 */
  icon: { type: String, default: '🖼' }
})

const failed = ref(false)
const visible = computed(() => Boolean(props.src) && !failed.value)
</script>

<template>
  <div class="item-image" :style="{ aspectRatio: ratio }">
    <img
      v-if="visible"
      class="item-image__img"
      :src="src"
      :alt="alt"
      :style="{ objectFit: fit }"
      loading="lazy"
      decoding="async"
      @error="failed = true"
    />
    <div v-else class="item-image__fallback">
      <span class="item-image__icon">{{ icon }}</span>
      <span class="item-image__text">{{ placeholder }}</span>
    </div>
  </div>
</template>

<style scoped>
.item-image {
  position: relative;
  width: 100%;
  overflow: hidden;
  background: linear-gradient(135deg, #eef2f7 0%, #f7f9fc 100%);
}

.item-image__img {
  display: block;
  width: 100%;
  height: 100%;
  transition: transform 0.25s ease;
}

.item-image__fallback {
  position: absolute;
  inset: 0;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 6px;
  color: var(--el-text-color-placeholder);
}

.item-image__icon {
  font-size: 26px;
  opacity: 0.75;
}

.item-image__text {
  font-size: 12px;
}
</style>
