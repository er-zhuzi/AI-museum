<script setup>
// 输入框 + 发送按钮，评论区和 AI 对话共用
const text = defineModel({ type: String, required: true })
defineProps({
  placeholder: { type: String, default: '' },
  maxlength: { type: Number, default: undefined },
  disabled: Boolean,
})
const emit = defineEmits(['send'])
</script>

<template>
  <div class="input-bar">
    <!-- 输入法选词时的回车不发送 -->
    <input v-model="text" :placeholder="placeholder" :maxlength="maxlength" @keydown.enter="$event.isComposing || emit('send')" />
    <van-button size="small" type="primary" round :disabled="disabled" @click="emit('send')">发送</van-button>
  </div>
</template>

<style scoped>
.input-bar {
  display: flex;
  gap: 8px;
}

input {
  flex: 1;
  min-width: 0;
  height: 34px;
  padding: 0 14px;
  border: 1px solid var(--line);
  border-radius: 20px;
  background: var(--card);
}
</style>
