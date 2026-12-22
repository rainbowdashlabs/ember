/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import { ref, watch } from 'vue'
import { useI18n } from 'vue-i18n'
import SecondaryButton from '@/components/button/SecondaryButton.vue'
import FailureAlert from '@/components/feedback/FailureAlert.vue'
import MutedText from '@/components/typography/MutedText.vue'
import { agent } from '@/api'
import { describeFailure, type Failure } from '@/util/failure'

/**
 * Saves the convention picked on the start page as the station's preselection for every later run, or clears it
 * when none is picked. Offered to whoever manages the wiki.
 */
const props = defineProps<{
  /** The picked convention as a ref, or null for none. */
  conventionRef: string | null
}>()

const { t } = useI18n()
const saving = ref(false)
const saved = ref(false)
const failure = ref<Failure | null>(null)

watch(() => props.conventionRef, () => {
  saved.value = false
})

async function save() {
  saving.value = true
  failure.value = null
  try {
    await agent.setWikiConvention(props.conventionRef)
    saved.value = true
  } catch (e: unknown) {
    failure.value = describeFailure(e, t)
  } finally {
    saving.value = false
  }
}
</script>

<template>
  <div class="space-y-1">
    <SecondaryButton :icon="['fas', 'star']" :disabled="saving" data-testid="wiki-convention-default" @click="save">
      {{ t('agent.wiki.saveDefault') }}
    </SecondaryButton>
    <MutedText v-if="saved" tag="p">{{ t('agent.wiki.defaultSaved') }}</MutedText>
    <FailureAlert :failure="failure"/>
  </div>
</template>
