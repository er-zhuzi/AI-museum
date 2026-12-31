<script setup>
import { reactive, ref, watch } from 'vue'
import { ElMessage } from 'element-plus'
import { MagicStick } from '@element-plus/icons-vue'
import { generateGuide } from '@/shared/ai'
import { api } from '@/shared/api'
import { getExhibit, getHalls, STYLES } from '@/shared/catalog'
import { getWallet } from '@/shared/wallet'
import { confirmAction, fail } from '../confirm'
import ImagePicker from './ImagePicker.vue'

const open = defineModel({ type: Boolean })
// item 为空时是添加展品
const props = defineProps({ item: { type: Object, default: null } })
const emit = defineEmits(['saved'])

const empty = { name: '', hallId: '', guideNormal: '', guideKids: '', guideEn: '', imageUrl: '' }
const required = { name: '展品名称', hallId: '所属展厅', guideNormal: '普通讲解', guideKids: '少儿讲解', guideEn: '英语讲解' }
const form = reactive({ ...empty })
const generating = ref('') // 正在生成的那一段：'kids' 或 'en'
const generated = reactive({ kids: false, en: false })
const loading = ref(false) // 正在读取要修改的展品
const uploading = ref(false)
const saving = ref(false)
const halls = ref([])
const price = ref(null)

watch(open, async value => {
  if (!value) return
  Object.assign(form, empty)
  Object.assign(generated, { kids: false, en: false })
  getHalls()
    .then(items => (halls.value = items))
    .catch(fail)
  getWallet()
    .then(wallet => (price.value = wallet.prices.generate))
    .catch(fail)
  const { item } = props
  if (!item) return
  loading.value = true
  try {
    const detail = await getExhibit(item.id)
    // 读取期间可能已经换了一件
    if (props.item === item) Object.assign(form, Object.fromEntries(Object.keys(empty).map(key => [key, detail[key]])))
  } catch (error) {
    fail(error)
    open.value = false
  } finally {
    loading.value = false
  }
})

async function generate({ key, field, label }) {
  if (!form.name.trim() || !form.hallId || !form.guideNormal.trim()) {
    return ElMessage.warning('请先填写展品名称、所属展厅和普通讲解')
  }
  if (form[field]) {
    const message = `生成的内容会覆盖现有的${label}，是否继续？`
    if (!(await confirmAction(message, 'AI 一键生成', { confirmButtonText: '继续' }))) return
  }
  generating.value = key
  try {
    form[field] = await generateGuide(key, form)
    generated[key] = true
  } catch (error) {
    fail(error)
  } finally {
    generating.value = ''
  }
}

async function save() {
  if (!form.imageUrl) return ElMessage.warning('请上传展品图片')
  const missing = Object.keys(required).find(key => !form[key].trim())
  if (missing) return ElMessage.warning(`请填写${required[missing]}`)
  saving.value = true
  try {
    await api(props.item ? `/api/admin/exhibits/${props.item.id}` : '/api/admin/exhibits', {
      as: 'admin',
      method: props.item ? 'PUT' : 'POST',
      body: { ...form, name: form.name.trim() },
    })
  } catch (error) {
    return fail(error)
  } finally {
    saving.value = false
  }
  open.value = false
  emit('saved')
  ElMessage.success('已保存')
}
</script>

<template>
  <el-dialog
    v-model="open"
    :title="item ? '修改展品' : '添加展品'"
    width="min(920px, 94vw)"
    top="5vh"
    :close-on-click-modal="false"
    :close-on-press-escape="!generating"
    :show-close="!generating"
  >
    <el-form label-position="top" class="editor" @submit.prevent>
      <div class="basic">
        <el-form-item label="展品图片" required>
          <ImagePicker v-model="form.imageUrl" v-model:uploading="uploading" hint="点击上传展品图片" />
        </el-form-item>
        <el-form-item label="展品名称" required>
          <el-input v-model="form.name" maxlength="30" />
        </el-form-item>
        <el-form-item label="所属展厅" required>
          <el-select v-model="form.hallId" placeholder="请选择展厅">
            <el-option v-for="hall in halls" :key="hall.id" :label="hall.name" :value="hall.id" />
          </el-select>
        </el-form-item>
      </div>

      <div class="guides">
        <!-- 标题旁放了按钮的两项用 for="" 把标题渲染成 div，避免按钮嵌在 label 里 -->
        <el-form-item v-for="style in STYLES" :key="style.key" :for="style.key === 'normal' ? undefined : ''" required>
          <template #label>
            {{ style.label }}
            <template v-if="style.key !== 'normal'">
              <el-button
                type="primary"
                size="small"
                plain
                :icon="MagicStick"
                :loading="generating === style.key"
                :disabled="loading || (!!generating && generating !== style.key)"
                @click="generate(style)"
              >
                AI 一键生成{{ style.label }}
              </el-button>
              <small>根据普通讲解生成 · ¥{{ price?.toFixed(2) ?? '-' }} / 次</small>
            </template>
          </template>
          <el-input v-model="form[style.field]" :aria-label="style.label" type="textarea" :autosize="{ minRows: 5, maxRows: 8 }" />
          <p v-if="generated[style.key]">以下是 AI 生成内容，请核对后保存</p>
        </el-form-item>
      </div>
    </el-form>

    <template #footer>
      <el-button :disabled="!!generating" @click="open = false">取消</el-button>
      <el-button type="primary" :disabled="!!generating || loading || uploading" :loading="saving" @click="save">
        保存
      </el-button>
    </template>
  </el-dialog>
</template>

<style scoped>
.editor {
  display: flex;
  flex-wrap: wrap;
  gap: 24px;
  max-height: 72vh;
  overflow-y: auto;
  padding-right: 4px;
}

.basic {
  flex: 1 1 260px;
}

.guides {
  flex: 2 1 360px;
}

.el-select {
  width: 100%;
}

.guides .el-button {
  margin-left: 12px;
}

small {
  margin-left: 8px;
  color: #909399;
}

p {
  width: 100%;
  margin: 8px 0 0;
  padding: 8px 12px;
  border-radius: 6px;
  color: #8a5a00;
  font-size: 13px;
  line-height: 1.5;
  background: #fdf3dc;
}
</style>
