<script setup>
import { reactive, ref, watch } from 'vue'
import { ElMessage } from 'element-plus'
import { Plus, Search } from '@element-plus/icons-vue'
import { api } from '@/shared/api'
import { coverOf, getArticle, getNews } from '@/shared/catalog'
import { useRemote } from '@/shared/utils'
import ImagePicker from '../components/ImagePicker.vue'
import { confirmAction, fail } from '../confirm'

const keyword = ref('')
const { data: results, reload } = useRemote(() => getNews(keyword.value.trim()), [], fail)
watch(keyword, reload)

const open = ref(false)
const editing = ref(null)
const form = reactive({ title: '', summary: '', body: '', coverImageUrl: '' })
const uploading = ref(false)
const saving = ref(false)

async function edit(article = null) {
  let content = []
  if (article) {
    // 列表里没有正文，编辑前取详情
    try {
      content = (await getArticle(article.id)).content
    } catch (error) {
      return fail(error)
    }
  }
  editing.value = article
  Object.assign(form, {
    title: article?.title ?? '',
    summary: article?.summary ?? '',
    body: content.join('\n'),
    coverImageUrl: article?.coverImageUrl ?? '',
  })
  open.value = true
}

async function save() {
  const title = form.title.trim()
  const summary = form.summary.trim()
  const content = form.body.trim()
  if (!title || !summary || !content) return ElMessage.warning('请填写标题、摘要和正文')
  if (!form.coverImageUrl) return ElMessage.warning('请上传封面图片')
  saving.value = true
  try {
    await api(editing.value ? `/api/admin/news/${editing.value.id}` : '/api/admin/news', {
      as: 'admin',
      method: editing.value ? 'PUT' : 'POST',
      body: { title, summary, content, coverImageUrl: form.coverImageUrl },
    })
  } catch (error) {
    return fail(error)
  } finally {
    saving.value = false
  }
  open.value = false
  ElMessage.success(editing.value ? '已保存' : '已发布')
  reload()
}

async function remove(article) {
  const message = `删除「${article.title}」后游客端将不再显示。`
  if (!(await confirmAction(message, '删除宣传内容', { type: 'warning', confirmButtonText: '删除' }))) return
  try {
    await api(`/api/admin/news/${article.id}`, { as: 'admin', method: 'DELETE' })
  } catch (error) {
    return fail(error)
  }
  ElMessage.success('已删除')
  reload()
}
</script>

<template>
  <div class="panel">
    <div class="toolbar">
      <el-input v-model="keyword" placeholder="搜索标题、摘要" clearable :prefix-icon="Search" />
      <el-button class="push" type="primary" round :icon="Plus" @click="edit()">发布内容</el-button>
    </div>
    <el-table :data="results" row-key="id" empty-text="暂无内容">
      <el-table-column label="封面" width="80">
        <template #default="{ row }"><img class="thumb" :src="coverOf(row)" alt="" /></template>
      </el-table-column>
      <el-table-column prop="title" label="标题" min-width="180" />
      <el-table-column prop="summary" label="摘要" min-width="240" />
      <el-table-column prop="publishedDate" label="发布日期" width="120" />
      <el-table-column label="操作" width="120" fixed="right">
        <template #default="{ row }">
          <el-button link type="primary" @click="edit(row)">编辑</el-button>
          <el-button link type="danger" @click="remove(row)">删除</el-button>
        </template>
      </el-table-column>
    </el-table>
  </div>

  <el-dialog v-model="open" :title="editing ? '编辑内容' : '发布内容'" width="min(640px, 94vw)" top="6vh" :close-on-click-modal="false">
    <el-form label-position="top" @submit.prevent>
      <el-form-item label="标题" required>
        <el-input v-model="form.title" maxlength="40" />
      </el-form-item>
      <el-form-item label="摘要" required>
        <el-input v-model="form.summary" maxlength="60" />
      </el-form-item>
      <el-form-item label="封面" required>
        <ImagePicker v-model="form.coverImageUrl" v-model:uploading="uploading" hint="点击上传封面图片" />
      </el-form-item>
      <el-form-item label="正文" required>
        <el-input v-model="form.body" type="textarea" :autosize="{ minRows: 6, maxRows: 12 }" placeholder="每行一段" />
      </el-form-item>
    </el-form>
    <template #footer>
      <el-button @click="open = false">取消</el-button>
      <el-button type="primary" :disabled="uploading" :loading="saving" @click="save">
        {{ editing ? '保存' : '发布' }}
      </el-button>
    </template>
  </el-dialog>
</template>
