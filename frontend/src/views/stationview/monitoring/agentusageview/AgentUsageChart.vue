/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import { computed } from 'vue'
import { useI18n } from 'vue-i18n'
import { use } from 'echarts/core'
import { CanvasRenderer } from 'echarts/renderers'
import { BarChart, LineChart } from 'echarts/charts'
import { GridComponent, LegendComponent, TooltipComponent } from 'echarts/components'
import VChart from 'vue-echarts'
import { useThemePaint } from '@/composables/useThemePaint'
import { bottomLegend, cartesianGrid, chartTextColor } from '@/util/chartLayout'
import { monthName } from '@/util/format'
import type { MonthTotal } from './agentUsage'

use([CanvasRenderer, BarChart, LineChart, GridComponent, LegendComponent, TooltipComponent])

/** The agent's use per month: the tokens sent and received as stacked bars, the runs as a line on its own axis. */
const props = defineProps<{
  months: readonly MonthTotal[]
}>()

const { t } = useI18n()
const { dark } = useThemePaint()

function label(month: string): string {
  const [year, number] = month.split('-')
  return `${monthName(Number(number))} ${year}`
}

const option = computed(() => {
  const color = chartTextColor(dark.value)
  const axis = { axisLabel: { color }, axisLine: { lineStyle: { color } } }
  return {
    tooltip: { trigger: 'axis' },
    legend: bottomLegend(color),
    grid: { ...cartesianGrid({ legend: true, axisName: true, left: 60 }), right: 50 },
    xAxis: { type: 'category', data: props.months.map(month => label(month.month)), ...axis },
    yAxis: [
      { type: 'value', name: t('agent.usage.tokens'), ...axis },
      { type: 'value', name: t('agent.usage.runs'), minInterval: 1, ...axis },
    ],
    series: [
      { name: t('agent.usage.inputTokens'), type: 'bar', stack: 'tokens', data: props.months.map(month => month.inputTokens), color: '#73CEFF' },
      { name: t('agent.usage.outputTokens'), type: 'bar', stack: 'tokens', data: props.months.map(month => month.outputTokens), color: '#3694FF' },
      { name: t('agent.usage.runs'), type: 'line', yAxisIndex: 1, data: props.months.map(month => month.runs), color: '#FF6421' },
    ],
  }
})
</script>

<template>
  <VChart :option="option" autoresize style="height: 320px" data-testid="agent-usage-chart" />
</template>
