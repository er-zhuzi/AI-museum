<script setup>
import { computed, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { showToast } from 'vant'
import {
  buyPoints,
  currentUser as user,
  loadProfile,
  RECHARGE_AMOUNTS,
  redeemCode,
  REWARDS,
  signIn,
} from '@/shared/users'
import { POINTS_PER_YUAN } from '@/shared/wallet'
import { fail, goBack } from '../nav'

const router = useRouter()
if (!user.value) router.replace('/me')
loadProfile().catch(fail)

const signed = computed(() => user.value?.signedToday)
const draft = ref('')
const paying = ref(false)
const recharge = reactive({ open: false, amount: RECHARGE_AMOUNTS[0], channel: '微信支付' })

async function sign() {
  try {
    showToast(await signIn())
  } catch (error) {
    fail(error)
    loadProfile().catch(fail)
  }
}

async function confirmRecharge() {
  if (paying.value) return
  paying.value = true
  try {
    const points = await buyPoints(recharge.amount, recharge.channel)
    recharge.open = false
    showToast(`充值成功，积分 +${points}`)
  } catch (error) {
    fail(error)
  } finally {
    paying.value = false
  }
}

async function redeem() {
  try {
    await redeemCode(draft.value)
    draft.value = ''
    showToast(`兑换成功，积分 +${REWARDS.invite}`)
  } catch (error) {
    fail(error)
  }
}
</script>

<template>
  <div v-if="user" class="view">
    <van-nav-bar title="积分管理" left-arrow @click-left="goBack(router, '/me')" />
    <div class="scroll">
      <div class="points">
        <small>我的积分</small>
        <strong>{{ user.points }}</strong>
        <div class="actions">
          <van-button size="small" round :disabled="signed" @click="sign">
            {{ signed ? '今日已签到' : `每日签到 +${REWARDS.signIn}` }}
          </van-button>
          <van-button class="buy" size="small" round @click="recharge.open = true">充值</van-button>
        </div>
      </div>

      <h2 class="section">推广换积分</h2>

      <div class="invite">
        <span>邀请好友注册，双方各得 {{ REWARDS.invite }} 积分</span>
        <strong>{{ user.inviteCode }}</strong>
        <p :class="{ used: user.inviteUsed }">{{ user.inviteUsed ? '已被他人使用' : '有效邀请码' }}</p>
      </div>

      <div class="redeem">
        <van-field v-model="draft" maxlength="8" placeholder="请输入有效邀请码" @keydown.enter="redeem" />
        <van-button type="primary" round block @click="redeem">积分兑换</van-button>
      </div>
    </div>

    <van-popup v-model:show="recharge.open" position="bottom" round>
      <div class="recharge">
        <header>
          <strong>积分充值</strong>
          <van-icon name="cross" @click="recharge.open = false" />
        </header>
        <div class="amounts">
          <button
            v-for="amount in RECHARGE_AMOUNTS"
            :key="amount"
            :class="{ active: recharge.amount === amount }"
            @click="recharge.amount = amount"
          >
            <strong>¥{{ amount }}</strong>
            <small>{{ amount * POINTS_PER_YUAN }} 积分</small>
          </button>
        </div>
        <van-radio-group v-model="recharge.channel" direction="horizontal">
          <van-radio name="微信支付">微信支付</van-radio>
        </van-radio-group>
        <van-button type="primary" round block :loading="paying" @click="confirmRecharge">确认充值</van-button>
        <p>演示环境，不会真实扣款</p>
      </div>
    </van-popup>
  </div>
</template>

<style scoped>
.points,
.invite,
.redeem {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 10px;
  margin-top: 14px;
  padding: 20px;
  border-radius: 16px;
}

.points {
  color: #fff6e3;
  background: linear-gradient(145deg, #b4362d, #7d1d19);
}

.points strong {
  font-size: 40px;
}

.actions {
  display: flex;
  gap: 12px;
}

.actions .van-button {
  min-width: 112px;
}

.actions .buy {
  border-color: rgba(255, 246, 227, 0.7);
  color: inherit;
  background: transparent;
}

.section {
  display: flex;
  align-items: center;
  gap: 12px;
  margin: 22px 0 0;
  color: var(--red);
  font-size: 16px;
  letter-spacing: 2px;
}

.section::before,
.section::after {
  content: '';
  flex: 1;
  border-top: 1px solid var(--line);
}

.invite,
.redeem {
  align-items: stretch;
  border: 1px solid var(--line);
  text-align: center;
  background: var(--card);
}

.invite span {
  color: var(--muted);
  font-size: 13px;
}

.invite strong {
  color: var(--red);
  font-size: 26px;
  letter-spacing: 4px;
}

.invite p {
  margin: 0;
  padding: 10px;
  border-radius: 22px;
  color: #2f8f4e;
  font-size: 14px;
  background: rgba(47, 143, 78, 0.12);
}

.invite p.used {
  color: var(--muted);
  background: rgba(139, 125, 107, 0.14);
}

.redeem .van-field {
  border: 1px solid var(--line);
  border-radius: 12px;
}

.redeem .van-field::after {
  display: none;
}

.recharge {
  display: flex;
  flex-direction: column;
  gap: 16px;
  padding: 16px 18px 20px;
  background: var(--paper);
}

.recharge header {
  display: flex;
  justify-content: space-between;
  align-items: center;
  font-family: var(--serif);
  font-size: 17px;
}

.amounts {
  display: grid;
  grid-template-columns: repeat(3, 1fr);
  gap: 10px;
}

.amounts button {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 4px;
  padding: 14px 0;
  border: 1px solid var(--line);
  border-radius: 12px;
  background: var(--card);
}

.amounts button.active {
  border-color: var(--red);
  color: var(--red);
  background: rgba(158, 43, 37, 0.06);
}

.amounts strong {
  font-size: 20px;
}

.amounts small {
  color: var(--muted);
  font-size: 12px;
}

.recharge .van-radio-group {
  justify-content: center;
  gap: 12px;
}

.recharge p {
  margin: -6px 0 0;
  color: var(--muted);
  font-size: 12px;
  text-align: center;
}
</style>
