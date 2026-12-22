/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { useI18n } from 'vue-i18n'
import FieldLabel from '@/components/typography/FieldLabel.vue'
import FieldHint from '@/components/typography/FieldHint.vue'
import EmptyHint from '@/components/typography/EmptyHint.vue'
import FailureAlert from '@/components/feedback/FailureAlert.vue'
import WikiDocumentPicker from '@/components/agent/WikiDocumentPicker.vue'
import type { PickedDocument } from '@/components/agent/pickedDocuments'
import { agent } from '@/api'
import type { ConventionResponse } from '@/api/generated/schema'
import { describeFailure, type Failure } from '@/util/failure'

/**
 * The writing-rules document the wiki writer preselects for the organisation: picking one saves it at once, taking it
 * out clears it. Each run may still choose another or none.
 */
const { t } = useI18n()
const picked = ref<PickedDocument[]>([])
const loaded = ref(false)
const failure = ref<Failure | null>(null)

function show(convention: ConventionResponse) {
  picked.value = convention.ref && convention.title
    ? [{ref: convention.ref, title: convention.title, stationName: null}]
    : []
}

async function change(next: PickedDocument[]) {
  picked.value = next
  failure.value = null
  try {
    show(await agent.setWikiConvention(next[0]?.ref ?? null))
  } catch (e: unknown) {
    failure.value = describeFailure(e, t)
  }
}

onMounted(async () => {
  try {
    show(await agent.getWikiConvention())
    loaded.value = true
  } catch (e: unknown) {
    failure.value = describeFailure(e, t)
  }
})
</script>

<template>
  <div class="space-y-2" data-testid="wiki-convention-setting">
    <FieldLabel>{{ t('agent.wiki.defaultConvention') }}</FieldLabel>
    <FieldHint>{{ t('agent.wiki.defaultConventionHint') }}</FieldHint>
    <FailureAlert :failure="failure"/>
    <EmptyHint v-if="loaded && picked.length === 0">{{ t('agent.wiki.noDefaultConvention') }}</EmptyHint>
    <WikiDocumentPicker :model-value="picked" single @update:model-value="change" />
  </div>
</template>
