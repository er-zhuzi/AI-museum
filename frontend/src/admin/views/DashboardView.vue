<script setup>
import { computed, ref, watch } from 'vue'
import { api } from '@/shared/api'
import { useRemote } from '@/shared/utils'
import BaseChart from '../components/BaseChart.vue'
import { fail } from '../confirm'

const shareRange = ref('month')
const trendRange = ref('day')

const dashboard = (name, query) => api(`/api/admin/dashboard/${name}`, { as: 'admin', query })

const { data: summary } = useRemote(() => dashboard('summary'), null, fail)
const { data: share, reload: reloadShare } = useRemote(
  async () => (await dashboard('hall-share', { range: shareRange.value })).items,
  [],
  fail,
)
const { data: trend, reload: reloadTrend } = useRemote(
  async () => (await dashboard('trend', { granularity: trendRange.value })).items,
  [],
  fail,
)
watch(shareRange, reloadShare)
watch(trendRange, reloadTrend)

const cards = computed(() => [
  { label: '今日点击量', value: summary.value?.todayVisits },
  { label: '本月点击量', value: summary.value?.monthVisits },
  { label: '本年点击量', value: summary.value?.yearVisits },
  { label: '注册用户', value: summary.value?.visitorCount },
])

const pieOption = computed(() => ({
  color: ['#9e2b25', '#c59a55', '#3f7d6e', '#5b6f95'],
  tooltip: { trigger: 'item', formatter: '{b}<br />{c} 次（{d}%）' },
  legend: { bottom: 0 },
  series: [
    {
      type: 'pie',
      radius: ['40%', '64%'],
      center: ['50%', '45%'],
      label: { formatter: '{d}%' },
      percentPrecision: 1,
      minShowLabelAngle: 1,
      // 一次点击都没有时显示空心圆，而不是平均分成几块
      data: share.value.some(item => item.count)
        ? share.value.map(item => ({ name: item.hallName, value: item.count }))
        : [],
    },
  ],
}))

const lineOption = computed(() => ({
  color: ['#9e2b25'],
  tooltip: { trigger: 'axis', valueFormatter: value => `${value.toLocaleString()} 次` },
  grid: { left: 64, right: 24, top: 20, bottom: 36 },
  xAxis: { type: 'category', boundaryGap: false, data: trend.value.map(point => point.label) },
  yAxis: { type: 'value' },
  series: [
    {
      type: 'line',
      symbolSize: 6,
      areaStyle: { opacity: 0.1 },
      data: trend.value.map(point => point.count),
    },
  ],
}))
</script>

<template>
  <div class="cards">
    <div v-for="card in cards" :key="card.label" class="panel stat">
      <span>{{ card.label }}</span>
      <strong>{{ card.value?.toLocaleString() ?? '-' }}</strong>
    </div>
  </div>

  <div class="charts">
    <section class="panel share">
      <header>
        <h3>各展厅点击量占比</h3>
        <el-radio-group v-model="shareRange" size="small">
          <el-radio-button value="year">本年</el-radio-button>
          <el-radio-button value="month">本月</el-radio-button>
          <el-radio-button value="day">本日</el-radio-button>
        </el-radio-group>
      </header>
      <BaseChart :option="pieOption" />
    </section>

    <section class="panel trend">
      <header>
        <h3>全部点击量</h3>
        <el-radio-group v-model="trendRange" size="small">
          <el-radio-button value="year">按年</el-radio-button>
          <el-radio-button value="month">按月</el-radio-button>
          <el-radio-button value="day">按日</el-radio-button>
        </el-radio-group>
      </header>
      <BaseChart :option="lineOption" />
    </section>
  </div>

  <p>历史点击量含模拟数据</p>
</template>

<style scoped>
.cards {
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(180px, 1fr));
  gap: 16px;
  margin-bottom: 16px;
}

p {
  color: #909399;
  font-size: 13px;
}

.charts {
  display: flex;
  flex-wrap: wrap;
  gap: 16px;
}

.share {
  flex: 1 1 340px;
  min-width: 0;
}

.trend {
  flex: 2 1 460px;
  min-width: 0;
}

header {
  display: flex;
  flex-wrap: wrap;
  justify-content: space-between;
  align-items: center;
  gap: 8px;
  margin-bottom: 8px;
}
</style>
