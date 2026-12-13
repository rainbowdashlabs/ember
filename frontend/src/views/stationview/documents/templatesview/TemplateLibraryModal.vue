/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {ref} from 'vue'
import {useI18n} from 'vue-i18n'
import BareButton from '@/components/button/BareButton.vue'
import ButtonRow from '@/components/button/ButtonRow.vue'
import PrimaryButton from '@/components/button/PrimaryButton.vue'
import SecondaryButton from '@/components/button/SecondaryButton.vue'
import InfoBadge from '@/components/badge/InfoBadge.vue'
import AsyncSection from '@/components/feedback/AsyncSection.vue'
import FailureAlert from '@/components/feedback/FailureAlert.vue'
import Modal from '@/components/feedback/Modal.vue'
import Spinner from '@/components/feedback/Spinner.vue'
import GeneratedPreview from '@/components/documents/GeneratedPreview.vue'
import MutedText from '@/components/typography/MutedText.vue'
import SubHeader from '@/components/typography/SubHeader.vue'
import type {DocumentTemplateResponse, LibraryEntry, PreviewResponse} from '@/api/generated/schema'
import {libraryEntries, loadLibraryEntry, previewLibraryEntry} from '@/api/templateLibrary'
import {useAsyncAction} from '@/composables/useAsyncAction'
import {useAsyncLoader} from '@/composables/useAsyncLoader'

/**
 * The template library: ready-made templates a station takes over as copies of its own. Choosing an entry draws it
 * with made-up values, so it shows what its documents will look like, once per entry while the library is open; a
 * choice made while another entry is still drawn is drawn right after it. Loading an entry makes the copy, which the
 * editor opens. An entry the reader may not load is shown but cannot be loaded, and one whose kind has a template in use
 * already is loaded archived, which the entry points out beforehand.
 */
const show = defineModel<boolean>({required: true})

const emit = defineEmits<{
  loaded: [template: DocumentTemplateResponse]
}>()

const {t} = useI18n()

const entries = ref<LibraryEntry[]>([])
const chosen = ref<LibraryEntry | null>(null)
const preview = ref<PreviewResponse | null>(null)

const {loading, failure} = useAsyncLoader(async (isCurrent) => {
  const read = await libraryEntries()
  if (isCurrent()) entries.value = read
})

const drawn = new Map<string, PreviewResponse>()

const drawing = useAsyncAction(async (entry: LibraryEntry) => {
  const read = drawn.get(entry.key) ?? await previewLibraryEntry(entry.key)
  drawn.set(entry.key, read)
  if (chosen.value?.key === entry.key) preview.value = read
}, {coalesce: true})

function choose(entry: LibraryEntry) {
  chosen.value = entry
  preview.value = drawn.get(entry.key) ?? null
  if (!preview.value) drawing.run(entry)
}

const taking = useAsyncAction(async (entry: LibraryEntry) => {
  const template = await loadLibraryEntry(entry.key)
  show.value = false
  emit('loaded', template)
})
</script>

<template>
  <Modal v-model="show" size="2xl" mobile-full data-testid="template-library">
    <div class="space-y-4">
      <SubHeader>{{ t('templateLibrary.title') }}</SubHeader>
      <MutedText tag="p">{{ t('templateLibrary.hint') }}</MutedText>
      <AsyncSection :loading="loading" :failure="failure">
        <div class="grid gap-4 lg:grid-cols-[18rem_1fr]">
          <ul class="space-y-2" data-testid="template-library-entries">
            <li v-for="entry in entries" :key="entry.key">
              <BareButton class="w-full rounded-lg border p-3 text-left"
                          :class="chosen?.key === entry.key ? 'border-primary' : 'border-(--border)'"
                          :aria-pressed="chosen?.key === entry.key" data-testid="template-library-entry"
                          @click="choose(entry)">
                <span class="block font-medium">{{ t(`templateLibrary.entry.${entry.key}.title`) }}</span>
                <MutedText tag="p" size="sm">{{ t(`templateLibrary.entry.${entry.key}.description`) }}</MutedText>
                <InfoBadge class="mt-1">{{ t(`documentTemplates.financeKindName.${entry.financeKind}`) }}</InfoBadge>
              </BareButton>
            </li>
          </ul>
          <div class="min-w-0 space-y-3">
            <FailureAlert :failure="drawing.failure.value ?? taking.failure.value"/>
            <MutedText v-if="!chosen" tag="p">{{ t('templateLibrary.choose') }}</MutedText>
            <template v-else>
              <MutedText v-if="!chosen.mayLoad" tag="p" data-testid="template-library-finance-only">
                {{ t('templateLibrary.financeOnly') }}
              </MutedText>
              <MutedText v-else-if="chosen.kindInUse" tag="p" data-testid="template-library-kind-in-use">
                {{ t('templateLibrary.kindInUse') }}
              </MutedText>
              <Spinner v-if="drawing.running.value"/>
              <GeneratedPreview v-if="preview" :preview="preview" :title="t('templateLibrary.previewTitle')"/>
            </template>
          </div>
        </div>
      </AsyncSection>
      <ButtonRow pair align="end">
        <SecondaryButton data-cancel @click="show = false">{{ t('common.cancel') }}</SecondaryButton>
        <PrimaryButton :icon="['fas', 'file-import']" :disabled="!chosen?.mayLoad || taking.running.value"
                       data-testid="template-library-load" @click="chosen && taking.run(chosen)">
          {{ t('templateLibrary.load') }}
        </PrimaryButton>
      </ButtonRow>
    </div>
  </Modal>
</template>
