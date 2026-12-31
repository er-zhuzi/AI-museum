<script setup>
import { onBeforeUnmount, onMounted, ref, watch } from 'vue'
import * as echarts from 'echarts/core'
import { LineChart, PieChart } from 'echarts/charts'
import { GridComponent, LegendComponent, TooltipComponent } from 'echarts/components'
import { CanvasRenderer } from 'echarts/renderers'

echarts.use([LineChart, PieChart, GridComponent, LegendComponent, TooltipComponent, CanvasRenderer])

const props = defineProps({ option: { type: Object, required: true } })
const box = ref(null)
let chart
let observer

onMounted(() => {
  chart = echarts.init(box.value)
  chart.setOption(props.option)
  observer = new ResizeObserver(() => chart.resize())
  observer.observe(box.value)
})

watch(() => props.option, option => chart?.setOption(option, true))

onBeforeUnmount(() => {
  observer?.disconnect()
  chart?.dispose()
})
</script>

<template>
  <div ref="box" class="chart"></div>
</template>

<style scoped>
.chart {
  width: 100%;
  height: 340px;
}
</style>
