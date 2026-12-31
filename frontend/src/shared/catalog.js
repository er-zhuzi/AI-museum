// 展厅、藏品、宣传内容的查询和配图
import { api } from './api'

// field 是藏品详情里对应的讲解字段
export const STYLES = [
  { key: 'normal', field: 'guideNormal', label: '普通讲解', lang: 'zh-CN' },
  { key: 'kids', field: 'guideKids', label: '少儿讲解', lang: 'zh-CN' },
  { key: 'en', field: 'guideEn', label: '英语讲解', lang: 'en-US' },
]

const placeholder = name =>
  `data:image/svg+xml,${encodeURIComponent(
    `<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 400 300"><rect width="400" height="300" fill="#efe6d4"/><text x="200" y="160" font-size="28" fill="#9c8561" text-anchor="middle">${name}</text></svg>`,
  )}`

export const imageOf = item => item.imageUrl || placeholder(item.name)
// 展厅和宣传内容的封面
export const coverOf = item => item.coverUrl || item.coverImageUrl || placeholder(item.name ?? '宣传内容')

const items = response => response.items

export const getHalls = () => api('/api/halls').then(items)
export const getHallExhibits = (hallId, keyword) =>
  api(`/api/halls/${encodeURIComponent(hallId)}/exhibits`, { query: { keyword } })
export const searchExhibits = keyword => api('/api/exhibits', { query: { keyword } }).then(items)
// visit 只在游客点藏品进入或扫码打开时传 true，后端据此记一次点击量
export const getExhibit = (id, visit) =>
  api(`/api/exhibits/${encodeURIComponent(id)}`, visit ? { as: 'visitor', query: { visit: 1 } } : {})
export const getNews = keyword => api('/api/news', { query: { keyword } }).then(items)
export const getArticle = id => api(`/api/news/${encodeURIComponent(id)}`)
