/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {useI18n} from 'vue-i18n'
import NeutralContainer from '@/components/container/NeutralContainer.vue'
import SectionHeader from '@/components/typography/SectionHeader.vue'
import StationModuleToggle from '@/components/modules/StationModuleToggle.vue'
import {STATION_MODULE_OPTIONS, moduleRuns, parentAllows} from '@/data/stationModules'
import {StationModule} from '@/api/generated/schema'

/**
 * Every module of the station with its switch. A module the cluster switched off is shown as locked
 * rather than simply off, and shows who locked it. A part of a module sits under it and is shown off,
 * and cannot be switched, while the module itself is off. Finance, once on, links those who set it up to its setup,
 * where the checklist shows what is still to do.
 */
const props = defineProps<{
  disabledModules: ReadonlySet<StationModule>
  clusterDenied: ReadonlySet<StationModule>
  clusterName: string | null
  saving: boolean
  /** Whether the reader sets up the finances, who alone gets the link to their setup. */
  setsUpFinances?: boolean
}>()

const emit = defineEmits<{
  toggle: [module: StationModule]
}>()

const {t} = useI18n()

function isOn(key: StationModule): boolean {
  return !props.disabledModules.has(key) && !props.clusterDenied.has(key)
}

function isModuleEnabled(key: StationModule): boolean {
  return moduleRuns(key, isOn)
}

function waitsForParent(key: StationModule): boolean {
  return !parentAllows(key, isOn)
}

function linksToSetup(key: StationModule): boolean {
  return !!props.setsUpFinances && key === StationModule.FINANCE && isModuleEnabled(key)
}
</script>

<template>
  <NeutralContainer class="space-y-4">
    <SectionHeader>{{ t('stationManage.modulesTitle') }}</SectionHeader>
    <p class="text-sm text-(--text-muted)">{{ t('stationManage.modulesHint') }}</p>
    <div class="space-y-3">
      <StationModuleToggle
          v-for="mod in STATION_MODULE_OPTIONS"
          :key="mod.value"
          :module="mod"
          :model-value="isModuleEnabled(mod.value)"
          :disabled="saving || clusterDenied.has(mod.value) || waitsForParent(mod.value)"
          @update:model-value="emit('toggle', mod.value)"
      >
        <span v-if="clusterDenied.has(mod.value)" class="ml-2 text-xs text-(--text-muted)">
          <font-awesome-icon :icon="['fas', 'lock']" class="mr-1 h-3 w-3"/>
          {{ t('stationManage.moduleClusterLocked', {cluster: clusterName ?? ''}) }}
        </span>
        <span v-else-if="waitsForParent(mod.value)" class="ml-2 text-xs text-(--text-muted)">
          {{ t('stationManage.modulePartNeedsModule') }}
        </span>
        <RouterLink v-else-if="linksToSetup(mod.value)" :to="{name: 'finance-setup'}" data-testid="module-finance-setup"
                    class="ml-2 text-xs text-(--link) hover:underline">
          {{ t('stationManage.moduleFinanceSetup') }}
        </RouterLink>
      </StationModuleToggle>
    </div>
  </NeutralContainer>
</template>
