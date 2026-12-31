<script setup>
import { ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { getHallExhibits } from '@/shared/catalog'
import { useRemote } from '@/shared/utils'
import ExhibitGrid from '../components/ExhibitGrid.vue'
import SearchBar from '../components/SearchBar.vue'
import { fail } from '../nav'

const route = useRoute()
const router = useRouter()
const { id } = route.params
const keyword = ref('')
const { data, loading, reload } = useRemote(
  () => getHallExhibits(id, keyword.value.trim()),
  null,
  error => (error.status === 404 ? router.replace('/') : fail(error)),
)
watch(keyword, reload)
</script>

<template>
  <div v-if="data" class="view">
    <SearchBar v-model="keyword" placeholder="搜索本展厅藏品" />
    <div class="scroll">
      <button class="heading" @click="router.push('/')">
        <van-icon name="arrow-left" />
        <strong>{{ data.hall.name }}</strong>
        <small>{{ data.hall.count }} 件藏品</small>
      </button>
      <ExhibitGrid :items="data.items" />
      <van-empty v-if="!loading && !data.items.length" description="没有找到相关藏品" />
    </div>
  </div>
</template>

<style scoped>
.heading {
  display: flex;
  align-items: center;
  gap: 8px;
  margin-bottom: 10px;
  padding: 6px 0;
  border: 0;
  background: none;
}

.heading strong {
  font-family: var(--serif);
  font-size: 20px;
}

.heading small {
  color: var(--muted);
}
</style>
