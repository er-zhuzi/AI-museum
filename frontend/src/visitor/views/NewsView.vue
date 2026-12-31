<script setup>
import { ref, watch } from 'vue'
import { useRouter } from 'vue-router'
import { coverOf, getNews } from '@/shared/catalog'
import { useRemote } from '@/shared/utils'
import SearchBar from '../components/SearchBar.vue'
import { fail } from '../nav'

const router = useRouter()
const keyword = ref('')
const { data: results, loading, reload } = useRemote(() => getNews(keyword.value.trim()), [], fail)
watch(keyword, reload)
</script>

<template>
  <div class="view">
    <SearchBar v-model="keyword" :scan="false" placeholder="搜索宣传内容" />
    <div class="scroll">
      <button v-for="article in results" :key="article.id" @click="router.push(`/news/${article.id}`)">
        <span>
          <strong>{{ article.title }}</strong>
          <small>{{ article.summary }}</small>
          <time>{{ article.publishedDate }}</time>
        </span>
        <img :src="coverOf(article)" alt="" />
      </button>
      <van-empty v-if="!loading && !results.length" description="没有找到相关内容" />
    </div>
  </div>
</template>

<style scoped>
button {
  display: flex;
  gap: 12px;
  width: 100%;
  padding: 16px 0;
  border: 0;
  border-bottom: 1px solid var(--line);
  text-align: left;
  background: none;
}

span {
  flex: 1;
  display: flex;
  flex-direction: column;
  gap: 6px;
}

strong {
  font-family: var(--serif);
  font-size: 16px;
}

small,
time {
  color: var(--muted);
  font-size: 12px;
  line-height: 1.5;
}

img {
  width: 92px;
  height: 92px;
  border-radius: 10px;
  object-fit: cover;
}
</style>
