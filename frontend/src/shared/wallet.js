// 博物馆钱包，扣费和记账都在后端
import { ref } from 'vue'
import { api } from './api'

export const POINTS_PER_YUAN = 500

// 别处动了钱包时加一，钱包页据此刷新
export const walletChanged = ref(0)

export const getWallet = () => api('/api/admin/wallet', { as: 'admin' })
