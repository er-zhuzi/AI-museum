<script setup>
import { ref, watch } from 'vue'
import { ElMessage } from 'element-plus'
import { Plus, Search } from '@element-plus/icons-vue'
import { api } from '@/shared/api'
import { getHalls, imageOf } from '@/shared/catalog'
import { useRemote } from '@/shared/utils'
import ExhibitDialog from '../components/ExhibitDialog.vue'
import QrDialog from '../components/QrDialog.vue'
import { confirmAction, fail } from '../confirm'

const PAGE_SIZE = 12
const keyword = ref('')
const hallId = ref('all')
const page = ref(1)

const { data: halls } = useRemote(getHalls, [], fail)
const {
  data: result,
  loading,
  reload,
} = useRemote(
  () =>
    api('/api/admin/exhibits', {
      as: 'admin',
      query: { keyword: keyword.value.trim(), hallId: hallId.value, page: page.value, pageSize: PAGE_SIZE },
    }),
  { total: 0, items: [] },
  fail,
)

watch(page, reload)
// 换了搜索条件回到第一页
watch([keyword, hallId], () => (page.value === 1 ? reload() : (page.value = 1)))

const editorOpen = ref(false)
const editing = ref(null)
const qrOpen = ref(false)
const qrItem = ref(null)

function edit(item = null) {
  editing.value = item
  editorOpen.value = true
}

function showQr(item) {
  qrItem.value = item
  qrOpen.value = true
}

async function remove(item) {
  const message = `删除后游客端将看不到「${item.name}」，它的评论也会一并删除。`
  if (!(await confirmAction(message, '删除展品', { type: 'warning', confirmButtonText: '删除' }))) return
  try {
    await api(`/api/admin/exhibits/${item.id}`, { as: 'admin', method: 'DELETE' })
  } catch (error) {
    return fail(error)
  }
  ElMessage.success('已删除')
  // 删掉当前页最后一件时退回上一页
  if (result.value.items.length === 1 && page.value > 1) page.value--
  else reload()
}
</script>

<template>
  <div class="toolbar">
    <el-input v-model="keyword" placeholder="搜索展品名称" clearable :prefix-icon="Search" />
    <el-select v-model="hallId">
      <el-option label="全部展厅" value="all" />
      <el-option v-for="hall in halls" :key="hall.id" :label="hall.name" :value="hall.id" />
    </el-select>
    <el-button class="push" type="primary" round :icon="Plus" @click="edit()">添加展品</el-button>
  </div>

  <div class="grid">
    <article v-for="item in result.items" :key="item.id" class="panel">
      <img :src="imageOf(item)" :alt="item.name" />
      <strong>{{ item.name }}</strong>
      <footer>
        <el-button size="small" @click="edit(item)">修改</el-button>
        <el-button size="small" @click="showQr(item)">二维码</el-button>
        <el-button size="small" type="danger" plain @click="remove(item)">删除</el-button>
      </footer>
    </article>
  </div>
  <el-empty v-if="!loading && !result.total" description="没有找到相关展品" />
  <el-pagination
    v-model:current-page="page"
    :page-size="PAGE_SIZE"
    :total="result.total"
    layout="total, prev, pager, next"
  />

  <ExhibitDialog v-model="editorOpen" :item="editing" @saved="reload" />
  <QrDialog v-model="qrOpen" :item="qrItem" />
</template>

<style scoped>
.toolbar .el-select {
  width: 160px;
}

.grid {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(230px, 1fr));
  gap: 16px;
}

article {
  display: flex;
  flex-direction: column;
  min-width: 0;
  padding: 12px;
}

img {
  width: 100%;
  aspect-ratio: 4 / 3;
  border-radius: 8px;
  object-fit: contain;
  background: #f3eee3;
}

article strong {
  margin-top: 10px;
  overflow: hidden;
  white-space: nowrap;
  text-overflow: ellipsis;
}

footer {
  display: flex;
  margin-top: 12px;
}

footer .el-button {
  flex: 1;
}
</style>
