/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {computed} from 'vue'
import {useI18n} from 'vue-i18n'
import BaseBadge from '@/components/badge/BaseBadge.vue'
import {RowState} from '@/api/generated/schema'

/** Where a row of an import stands against the station's members, as a pill coloured by how sure it is. */
const props = defineProps<{
  state: RowState
}>()

const {t} = useI18n()

const background = computed(() => {
  switch (props.state) {
    case RowState.PRESENT:
      return 'bg-success/70'
    case RowState.MAYBE_SAME:
    case RowState.POSSIBLE:
    case RowState.KNOWN:
    case RowState.KNOWN_NOT_ASKABLE:
      return 'bg-warning/70'
    case RowState.FORMER:
      return 'bg-secondary/70'
    default:
      return 'bg-info/70'
  }
})
</script>

<template>
  <BaseBadge :bg-class="background" data-testid="row-state" :data-state="state">
    {{ t(`memberImport.state.${state}`) }}
  </BaseBadge>
</template>
