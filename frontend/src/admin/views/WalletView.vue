<script setup>
import { computed, reactive, ref, watch } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Download } from '@element-plus/icons-vue'
import { api, apiFetch } from '@/shared/api'
import { useRemote } from '@/shared/utils'
import { getWallet, walletChanged } from '@/shared/wallet'
import { fail } from '../confirm'

const PAGE_SIZE = 10
const page = ref(1)

const { data: wallet, reload: reloadWallet } = useRemote(getWallet, null, fail)
const { data: bills, reload: reloadBills } = useRemote(
  () => api('/api/admin/wallet/bills', { as: 'admin', query: { page: page.value, pageSize: PAGE_SIZE } }),
  { total: 0, items: [] },
  fail,
)
watch(page, reloadBills)

// 钱包有变动时回到第一页看最新记录
function refresh() {
  reloadWallet()
  if (page.value === 1) reloadBills()
  else page.value = 1
}
watch(walletChanged, refresh)

const priceList = computed(() => [
  ['游客注册', wallet.value?.prices.register],
  ['游客邀请', wallet.value?.prices.invite],
  ['游客签到', wallet.value?.prices.signIn],
  ['生成讲解', wallet.value?.prices.generate],
])

const MIN_AMOUNT = 0.01
const MAX_AMOUNT = 100000

// amount 是输入框里的文字；notice 记录金额被改过的原因，下次点确认时要先提示
const recharge = reactive({ open: false, amount: '100.00', notice: '', channel: '微信支付' })
const paying = ref(false)

// 档位按钮和输入框共用同一个金额
const preset = computed({
  get: () => Number(recharge.amount),
  set: value => Object.assign(recharge, { amount: value.toFixed(2), notice: '' }),
})

// 只能输入数字和一个小数点
function typeAmount(value) {
  if (!/^\d*\.?\d*$/.test(value)) return
  recharge.amount = value
  recharge.notice = ''
}

// 保留两位小数，多余的位数直接去掉，不四舍五入
function formatAmount() {
  const typed = parseFloat(recharge.amount)
  if (Number.isNaN(typed)) {
    recharge.amount = ''
    return
  }
  // 按文字截断，用乘除法会有浮点误差
  const [yuan, decimals = ''] = recharge.amount.split('.')
  const amount = Math.min(Math.max(Number(`${yuan}.${decimals.slice(0, 2)}`), MIN_AMOUNT), MAX_AMOUNT)
  if (amount !== typed) {
    if (typed > MAX_AMOUNT) recharge.notice = `单次最多充值 ¥${MAX_AMOUNT}`
    else if (/[1-9]/.test(decimals.slice(2))) recharge.notice = '最多只能输入小数点后两位'
    else recharge.notice = `最低充值 ¥${MIN_AMOUNT}`
  }
  recharge.amount = amount.toFixed(2)
}

async function confirmRecharge() {
  formatAmount()
  if (recharge.notice) {
    // 实际金额和输入的不一样，这次只提示，核对后再点一次才充值
    ElMessageBox.alert(`${recharge.notice}。金额已调整为 ¥${recharge.amount}，核对后请再次点击“确认充值”。`, '请核对充值金额', {
      type: 'warning',
      confirmButtonText: '知道了',
    }).catch(() => {})
    recharge.notice = ''
    return
  }
  if (!recharge.amount) return ElMessage.warning('请输入充值金额')
  if (paying.value) return
  paying.value = true
  try {
    await api('/api/admin/wallet/recharge', {
      as: 'admin',
      method: 'POST',
      body: { amount: Number(recharge.amount), channel: recharge.channel },
    })
  } catch (error) {
    return fail(error)
  } finally {
    paying.value = false
  }
  recharge.open = false
  refresh()
  ElMessage.success('充值成功（演示）')
}

async function exportBills() {
  try {
    const response = await apiFetch('/api/admin/wallet/bills/export', { as: 'admin' })
    const name = response.headers.get('Content-Disposition')?.match(/filename\*=UTF-8''([^;]+)/i)?.[1]
    const link = document.createElement('a')
    link.href = URL.createObjectURL(await response.blob())
    link.download = name ? decodeURIComponent(name) : '消费记录.csv'
    link.click()
    // 立刻释放的话，部分浏览器还没开始下载
    setTimeout(() => URL.revokeObjectURL(link.href), 1000)
  } catch (error) {
    fail(error)
  }
}
</script>

<template>
  <div class="summary">
    <div class="panel stat">
      <header>
        <span>账户余额</span>
        <el-button type="primary" size="small" round @click="recharge.open = true">充值</el-button>
      </header>
      <strong class="balance">¥ {{ wallet?.balance.toFixed(2) ?? '-' }}</strong>
    </div>

    <div class="panel stat">
      <header>
        <span>可分配积分</span>
        <span>¥0.01 = 5 积分</span>
      </header>
      <strong>{{ wallet?.allocatablePoints.toLocaleString() ?? '-' }}</strong>
    </div>

    <div class="panel prices">
      <header>收费标准（每次）</header>
      <dl>
        <div v-for="[label, price] in priceList" :key="label">
          <dt>{{ label }}</dt>
          <dd>¥{{ price?.toFixed(2) ?? '-' }}</dd>
        </div>
      </dl>
    </div>
  </div>

  <div class="panel">
    <header class="records">
      <h3>消费记录</h3>
      <el-button :icon="Download" @click="exportBills">导出账单</el-button>
    </header>
    <el-table :data="bills.items" empty-text="暂无记录">
      <el-table-column prop="occurredAt" label="时间" width="150" />
      <el-table-column label="类型" width="100">
        <template #default="{ row }">
          <el-tag :type="row.amount > 0 ? 'success' : 'info'">{{ row.type }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column prop="detail" label="说明" min-width="180" show-overflow-tooltip />
      <el-table-column label="金额（元）" width="100" align="right" fixed="right">
        <template #default="{ row }">
          <span :class="{ income: row.amount > 0 }">{{ row.amount > 0 ? '+' : '' }}{{ row.amount.toFixed(2) }}</span>
        </template>
      </el-table-column>
      <el-table-column label="余额（元）" width="100" align="right" fixed="right">
        <template #default="{ row }">{{ row.balanceAfter.toFixed(2) }}</template>
      </el-table-column>
    </el-table>
    <el-pagination
      v-model:current-page="page"
      :page-size="PAGE_SIZE"
      :total="bills.total"
      layout="total, prev, pager, next"
    />
  </div>

  <el-dialog v-model="recharge.open" title="账户充值" width="min(480px, 94vw)" @open="recharge.notice = ''">
    <el-form label-width="80px" @submit.prevent>
      <el-form-item label="充值金额">
        <el-radio-group v-model="preset">
          <el-radio-button v-for="amount in [50, 100, 200, 500]" :key="amount" :value="amount">¥{{ amount }}</el-radio-button>
        </el-radio-group>
      </el-form-item>
      <el-form-item label="其他金额">
        <el-input
          :model-value="recharge.amount"
          class="amount"
          inputmode="decimal"
          input-style="text-align: center"
          @input="typeAmount"
          @blur="formatAmount"
          @keydown.enter="formatAmount"
        />
      </el-form-item>
      <el-form-item label="支付方式">
        <el-radio-group v-model="recharge.channel">
          <el-radio value="微信支付">微信支付</el-radio>
        </el-radio-group>
      </el-form-item>
    </el-form>
    <template #footer>
      <small>演示环境，不会真实扣款</small>
      <el-button @click="recharge.open = false">取消</el-button>
      <el-button type="primary" :loading="paying" @click="confirmRecharge">确认充值</el-button>
    </template>
  </el-dialog>
</template>

<style scoped>
.summary {
  display: flex;
  flex-wrap: wrap;
  gap: 16px;
  margin-bottom: 16px;
}

.stat {
  flex: 1 1 220px;
}

.prices {
  flex: 2 1 420px;
}

header {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 8px;
  min-height: 24px;
}

.balance {
  color: var(--el-color-primary);
}

.prices header,
dt {
  color: #909399;
  font-size: 13px;
}

dl {
  display: grid;
  grid-template-columns: repeat(4, 1fr);
  margin: 12px 0 0;
}

dl div + div {
  padding-left: 16px;
  border-left: 1px solid #ebeef5;
}

dd {
  margin: 8px 0 0;
  font-size: 18px;
  font-weight: 600;
}

.records {
  margin-bottom: 12px;
}

.amount {
  width: 150px;
}

.income {
  color: #2f8f4e;
}

small {
  margin-right: 16px;
  color: #909399;
}
</style>
