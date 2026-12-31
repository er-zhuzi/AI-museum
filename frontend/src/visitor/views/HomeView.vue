<script setup>
import { ref, watch } from 'vue'
import { useRouter } from 'vue-router'
import { coverOf, getHalls, searchExhibits } from '@/shared/catalog'
import { useRemote } from '@/shared/utils'
import ExhibitGrid from '../components/ExhibitGrid.vue'
import SearchBar from '../components/SearchBar.vue'
import { fail } from '../nav'

const router = useRouter()
const { data: halls } = useRemote(getHalls, [], fail)
const keyword = ref('')
const {
  data: results,
  loading,
  reload,
} = useRemote(() => (keyword.value.trim() ? searchExhibits(keyword.value.trim()) : []), [], fail)
watch(keyword, reload)
</script>

<template>
  <div class="view">
    <SearchBar v-model="keyword" placeholder="搜索藏品、朝代" />
    <div class="scroll">
      <template v-if="keyword.trim()">
        <ExhibitGrid :items="results" />
        <van-empty v-if="!loading && !results.length" description="没有找到相关藏品" />
      </template>
      <template v-else>
        <header>
          <h1>听得见的博物馆</h1>
          <p>中国国家博物馆 · 手机扫码听讲解</p>
        </header>
        <div class="halls">
          <button v-for="(hall, i) in halls" :key="hall.id" @click="router.push(`/hall/${hall.id}`)">
            <img :src="coverOf(hall)" :alt="hall.name" />
            <span>
              <small>展厅{{ i + 1 }}</small>
              <strong>{{ hall.name }}</strong>
            </span>
          </button>
        </div>
      </template>
    </div>
  </div>
</template>

<style scoped>
header {
  padding: 8px 2px 16px;
}

h1 {
  margin: 0;
  font-size: 26px;
  letter-spacing: 3px;
}

header p {
  margin: 6px 0 0;
  color: var(--muted);
  font-size: 13px;
}

.halls {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 12px;
}

.halls button {
  position: relative;
  aspect-ratio: 3 / 4;
  overflow: hidden;
  padding: 0;
  border: 0;
  border-radius: 16px;
  background: #e9dfcb;
  box-shadow: 0 8px 18px rgba(92, 64, 32, 0.16);
}

.halls img {
  position: absolute;
  inset: 0;
  width: 100%;
  height: 100%;
  object-fit: cover;
}

.halls span {
  position: absolute;
  inset: auto 0 0;
  display: flex;
  flex-direction: column;
  padding: 36px 14px 12px;
  color: #fff6e3;
  text-align: left;
  background: linear-gradient(transparent, rgba(30, 18, 10, 0.88));
}

.halls small {
  color: #e8c98c;
  font-size: 11px;
}

.halls strong {
  font-family: var(--serif);
  font-size: 18px;
  letter-spacing: 1px;
}
</style>
