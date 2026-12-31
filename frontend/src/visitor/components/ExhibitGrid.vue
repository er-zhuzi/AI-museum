<script setup>
import { useRouter } from 'vue-router'
import { imageOf } from '@/shared/catalog'
import { openExhibit } from '../nav'

defineProps({ items: { type: Array, required: true } })
const router = useRouter()
</script>

<template>
  <div class="grid">
    <button v-for="item in items" :key="item.id" class="card" @click="openExhibit(router, item.id)">
      <img :src="imageOf(item)" :alt="item.name" />
      <strong>{{ item.name }}</strong>
    </button>
  </div>
</template>

<style scoped>
.grid {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 12px;
}

.card {
  display: flex;
  flex-direction: column;
  min-width: 0;
  padding: 6px 6px 10px;
  border: 1px solid var(--line);
  border-radius: 14px;
  text-align: left;
  background: var(--card);
  box-shadow: 0 4px 14px rgba(92, 64, 32, 0.07);
}

img {
  width: 100%;
  aspect-ratio: 1;
  object-fit: cover;
  border-radius: 10px;
  background: #e9dfcb;
}

strong {
  margin: 8px 4px 0;
  font-family: var(--serif);
  font-size: 14px;
}
</style>
