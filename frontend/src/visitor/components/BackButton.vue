<script setup>
import { useRouter } from 'vue-router'
import { goBack } from '../nav'

const router = useRouter()
</script>

<template>
  <button class="back" aria-label="返回" @click="goBack(router)">
    <van-icon name="arrow-left" />
  </button>
</template>

<style scoped>
.back {
  position: absolute;
  top: 10px;
  left: 14px;
  z-index: 5;
  display: grid;
  place-items: center;
  width: 36px;
  height: 36px;
  border: 1px solid var(--line);
  border-radius: 50%;
  font-size: 18px;
  background: rgba(255, 253, 248, 0.92);
  box-shadow: 0 2px 10px rgba(0, 0, 0, 0.12);
}
</style>
