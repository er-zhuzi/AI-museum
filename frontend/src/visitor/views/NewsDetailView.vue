<script setup>
import { useRoute, useRouter } from 'vue-router'
import { coverOf, getArticle } from '@/shared/catalog'
import { useRemote } from '@/shared/utils'
import { fail, goBack } from '../nav'

const route = useRoute()
const router = useRouter()
const { data: article } = useRemote(
  () => getArticle(route.params.id),
  null,
  // 编号不是数字时后端返回 400
  error => ([400, 404].includes(error.status) ? router.replace('/news') : fail(error)),
)
</script>

<template>
  <div v-if="article" class="view">
    <van-nav-bar title="宣传内容" left-arrow @click-left="goBack(router, '/news')" />
    <div class="scroll">
      <h2>{{ article.title }}</h2>
      <time>{{ article.publishedDate }}</time>
      <img :src="coverOf(article)" alt="" />
      <p v-for="(paragraph, i) in article.content" :key="i">{{ paragraph }}</p>
      <footer>以上为课程设计演示内容</footer>
    </div>
  </div>
</template>

<style scoped>
h2 {
  margin: 16px 0 6px;
}

time,
footer {
  color: var(--muted);
  font-size: 12px;
}

img {
  width: 100%;
  max-height: 240px;
  margin: 14px 0 4px;
  border-radius: 12px;
  object-fit: cover;
}

p {
  font-size: 15px;
  line-height: 1.9;
  text-indent: 2em;
}

footer {
  margin-top: 24px;
  text-align: center;
}
</style>
