<script setup lang="ts">
import { nextTick, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import * as echarts from 'echarts/core'
import { BarChart, LineChart, PieChart } from 'echarts/charts'
import { GridComponent, LegendComponent, TitleComponent, TooltipComponent } from 'echarts/components'
import { CanvasRenderer } from 'echarts/renderers'
import type { ECharts, EChartsCoreOption } from 'echarts/core'

echarts.use([BarChart, LineChart, PieChart, GridComponent, LegendComponent, TitleComponent, TooltipComponent, CanvasRenderer])

const props = withDefaults(defineProps<{
  option: EChartsCoreOption
  height?: string
  loading?: boolean
  empty?: boolean
  emptyText?: string
}>(), { height: '300px', loading: false, empty: false, emptyText: '暂无统计数据' })

const el = ref<HTMLDivElement>()
let chart: ECharts | null = null
let observer: ResizeObserver | null = null

function render() {
  if (props.empty) return
  if (!el.value) return
  if (!chart) chart = echarts.init(el.value)
  chart.setOption(props.option, true)
  chart.resize()
}
function dispose() { chart?.dispose(); chart = null }
function resize() { chart?.resize() }

watch(() => [props.option, props.empty], async () => { await nextTick(); if (props.empty) { dispose(); return } render() }, { deep: true })
onMounted(async () => {
  await nextTick(); render()
  if (el.value) { observer = new ResizeObserver(() => resize()); observer.observe(el.value) }
})
onBeforeUnmount(() => { observer?.disconnect(); dispose() })
</script>

<template>
  <div class="chart-box" v-loading="loading" element-loading-text="正在加载图表">
    <div v-show="!empty" ref="el" class="chart-canvas" :style="{ height }" />
    <el-empty v-if="empty && !loading" :description="emptyText" :image-size="72" />
  </div>
</template>

<style scoped>
.chart-box { min-height: 180px; width: 100%; }
.chart-canvas { width: 100%; min-width: 0; }
</style>