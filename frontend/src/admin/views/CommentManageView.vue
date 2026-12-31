<script setup>
import { ref, watch } from 'vue'
import { ElMessage } from 'element-plus'
import { Search } from '@element-plus/icons-vue'
import { api } from '@/shared/api'
import { imageOf } from '@/shared/catalog'
import { useRemote } from '@/shared/utils'
import { confirmAction, fail } from '../confirm'

const tab = ref('comments')
const keyword = ref('')
const total = ref(0)

const { data: rows, reload } = useRemote(
  async () => {
    const text = keyword.value.trim()
    const { items } = await api('/api/admin/comments', { as: 'admin', query: { keyword: text } })
    // 标签上显示全部评论数，不随搜索变化
    if (!text) total.value = items.length
    return items
  },
  [],
  fail,
)
watch(keyword, reload)

const { data: feedback } = useRemote(async () => (await api('/api/admin/feedback', { as: 'admin' })).items, [], fail)

async function remove(comment) {
  const message = `确定删除 ${comment.userName} 的这条评论吗？删除后无法恢复。`
  if (!(await confirmAction(message, '删除评论', { type: 'warning', confirmButtonText: '删除' }))) return
  try {
    await api(`/api/comments/${comment.id}`, { as: 'admin', method: 'DELETE' })
  } catch (error) {
    return fail(error)
  }
  ElMessage.success('已删除')
  total.value--
  reload()
}
</script>

<template>
  <div class="panel">
    <el-tabs v-model="tab">
      <el-tab-pane name="comments" :label="`游客评论（${total}）`">
        <div class="toolbar">
          <el-input v-model="keyword" placeholder="搜索展品、用户或评论内容" clearable :prefix-icon="Search" />
        </div>
        <el-table :data="rows" row-key="id" empty-text="暂无评论">
          <el-table-column label="展品" min-width="200">
            <template #default="{ row }">
              <div class="thumb-cell">
                <img class="thumb" :src="imageOf({ name: row.exhibitName, imageUrl: row.exhibitImageUrl })" alt="" />
                <span>{{ row.exhibitName }}</span>
              </div>
            </template>
          </el-table-column>
          <el-table-column prop="userName" label="用户" width="120" />
          <el-table-column prop="content" label="评论内容" min-width="260" />
          <el-table-column prop="createdAt" label="时间" width="150" />
          <el-table-column label="操作" width="80" fixed="right">
            <template #default="{ row }">
              <el-button link type="danger" @click="remove(row)">删除</el-button>
            </template>
          </el-table-column>
        </el-table>
      </el-tab-pane>

      <el-tab-pane name="feedback" :label="`游客反馈（${feedback.length}）`">
        <el-table :data="feedback" empty-text="暂无反馈">
          <el-table-column label="类型" width="90">
            <template #default="{ row }"><el-tag type="info">{{ row.type }}</el-tag></template>
          </el-table-column>
          <el-table-column prop="content" label="反馈内容" min-width="300" />
          <el-table-column label="联系方式" width="140">
            <template #default="{ row }">{{ row.contact || '未留' }}</template>
          </el-table-column>
          <el-table-column prop="createdAt" label="时间" width="150" />
        </el-table>
      </el-tab-pane>
    </el-tabs>
  </div>
</template>
