/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {onMounted, ref, watch} from 'vue'
import {useI18n} from 'vue-i18n'
import NeutralContainer from '@/components/container/NeutralContainer.vue'
import FailureAlert from '@/components/feedback/FailureAlert.vue'
import Alert from '@/components/feedback/Alert.vue'
import SectionHeader from '@/components/typography/SectionHeader.vue'
import FieldLabel from '@/components/typography/FieldLabel.vue'
import MutedText from '@/components/typography/MutedText.vue'
import ToggleInput from '@/components/input/toggle/ToggleInput.vue'
import SaveButton from '@/components/button/SaveButton.vue'
import {inventory} from '@/api'
import type {InventoryIdSetting} from '@/api/generated/schema'
import {describeFailure, type Failure} from '@/util/failure'

/**
 * Whether no id of a piece may appear twice across the whole instance. Before it is turned on, the
 * panel shows how many ids already are, since those stay and are only marked.
 */
const {t} = useI18n()

const setting = ref<InventoryIdSetting>({uniqueAcrossInstance: false, idsTakenTwice: 0})
const failure = ref<Failure | null>(null)
const saved = ref(false)

watch(() => setting.value.uniqueAcrossInstance, () => {
  saved.value = false
})

onMounted(async () => {
  try {
    setting.value = await inventory.getIdSetting()
  } catch (e) {
    failure.value = describeFailure(e, t)
  }
})

async function save() {
  saved.value = false
  failure.value = null
  try {
    setting.value = await inventory.setIdSetting(setting.value.uniqueAcrossInstance)
    saved.value = true
  } catch (e) {
    failure.value = describeFailure(e, t)
    throw e
  }
}
</script>

<template>
  <NeutralContainer class="space-y-4" data-testid="inventory-ids-panel">
    <SectionHeader>{{ t('adminSettings.inventoryIds.title') }}</SectionHeader>
    <MutedText tag="p" size="sm">{{ t('adminSettings.inventoryIds.hint') }}</MutedText>

    <FailureAlert :failure="failure"/>
    <Alert v-if="saved" variant="success">{{ t('adminSettings.inventoryIds.saved') }}</Alert>

    <div class="flex items-center justify-between gap-3">
      <FieldLabel>{{ t('adminSettings.inventoryIds.unique') }}</FieldLabel>
      <ToggleInput v-model="setting.uniqueAcrossInstance" :aria-label="t('adminSettings.inventoryIds.unique')"
                   data-testid="inventory-ids-unique"/>
    </div>

    <MutedText tag="p" size="sm" data-testid="inventory-ids-taken-twice">
      {{ setting.idsTakenTwice > 0
        ? t('adminSettings.inventoryIds.takenTwice', {count: setting.idsTakenTwice})
        : t('adminSettings.inventoryIds.noneTwice') }}
    </MutedText>

    <div class="flex justify-end">
      <SaveButton :action="save"/>
    </div>
  </NeutralContainer>
</template>
