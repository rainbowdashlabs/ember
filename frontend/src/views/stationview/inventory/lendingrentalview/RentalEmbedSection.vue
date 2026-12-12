/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {computed} from 'vue'
import {useI18n} from 'vue-i18n'
import NeutralContainer from '@/components/container/NeutralContainer.vue'
import ButtonRow from '@/components/button/ButtonRow.vue'
import IconButton from '@/components/button/IconButton.vue'
import SecondaryButton from '@/components/button/SecondaryButton.vue'
import CodeSnippet from '@/components/display/CodeSnippet.vue'
import TextInput from '@/components/input/text/TextInput.vue'
import MutedText from '@/components/typography/MutedText.vue'
import SubHeader from '@/components/typography/SubHeader.vue'
import {useFlashMessage} from '@/composables/useFlashMessage'
import {embedSnippet, isEmbedOrigin, MAX_EMBED_ORIGINS} from './rentalSettingsDraft'

/**
 * The sites that may show the catalog in a frame, and the snippet such a site puts in its page. A site not listed
 * here cannot frame the catalog, so the snippet only works on the sites listed.
 */
const props = defineProps<{
  stationUid: string
}>()

const origins = defineModel<string[]>({required: true})

const {t} = useI18n()
const {message, flash} = useFlashMessage(2000)

const origin = computed(() => (typeof window === 'undefined' ? '' : window.location.origin))
const snippet = computed(() => embedSnippet(origin.value, props.stationUid, t('lendingRental.embedFrameTitle')))
const copied = computed(() => message.value !== '')
const tooMany = computed(() => origins.value.filter(entry => entry.trim() !== '').length > MAX_EMBED_ORIGINS)

function change(index: number, value: string) {
  origins.value = origins.value.map((entry, i) => (i === index ? value : entry))
}

function add() {
  origins.value = [...origins.value, '']
}

function remove(index: number) {
  origins.value = origins.value.filter((_, i) => i !== index)
}

function copy() {
  void navigator.clipboard.writeText(snippet.value).then(() => flash(snippet.value))
}
</script>

<template>
  <NeutralContainer class="space-y-3">
    <SubHeader>{{ t('lendingRental.embedTitle') }}</SubHeader>
    <MutedText tag="p">{{ t('lendingRental.embedHint') }}</MutedText>
    <ul class="space-y-2" data-testid="rental-origins">
      <li v-for="(entry, index) in origins" :key="index" class="space-y-1">
        <div class="flex items-center gap-2">
          <TextInput :model-value="entry" class="flex-1" :placeholder="t('lendingRental.embedOriginPlaceholder')"
                     data-testid="rental-origin" @update:model-value="change(index, $event ?? '')"/>
          <IconButton :icon="['fas', 'trash']" class="text-error hover:bg-error/15"
                      :label="t('lendingRental.embedOriginRemove', {origin: entry})" @click="remove(index)"/>
        </div>
        <p v-if="entry.trim() && !isEmbedOrigin(entry)" class="text-sm text-error" data-testid="rental-origin-invalid">
          {{ t('lendingRental.embedOriginInvalid') }}
        </p>
      </li>
    </ul>
    <p v-if="tooMany" class="text-sm text-error" data-testid="rental-origins-too-many">
      {{ t('lendingRental.embedOriginsTooMany', {max: MAX_EMBED_ORIGINS}) }}
    </p>
    <ButtonRow>
      <SecondaryButton :icon="['fas', 'plus']" data-testid="rental-origin-add" @click="add">
        {{ t('lendingRental.embedOriginAdd') }}
      </SecondaryButton>
    </ButtonRow>
    <template v-if="stationUid">
      <MutedText tag="p">{{ t('lendingRental.embedSnippetHint') }}</MutedText>
      <CodeSnippet block class="whitespace-pre-wrap break-all" data-testid="rental-snippet">{{ snippet }}</CodeSnippet>
      <ButtonRow align="end">
        <SecondaryButton :icon="['fas', 'copy']" data-testid="rental-snippet-copy" @click="copy">
          {{ copied ? t('lendingRental.embedCopied') : t('lendingRental.embedCopy') }}
        </SecondaryButton>
      </ButtonRow>
    </template>
  </NeutralContainer>
</template>
