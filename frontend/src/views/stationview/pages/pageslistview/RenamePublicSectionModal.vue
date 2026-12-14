/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup>
import {ref, watch} from 'vue'
import {useI18n} from 'vue-i18n'
import PrimaryButton from '@/components/button/PrimaryButton.vue'
import SecondaryButton from '@/components/button/SecondaryButton.vue'
import ButtonRow from '@/components/button/ButtonRow.vue'
import TextInput from '@/components/input/text/TextInput.vue'
import SubHeader from '@/components/typography/SubHeader.vue'
import MutedText from '@/components/typography/MutedText.vue'
import Modal from '@/components/feedback/Modal.vue'
import FailureAlert from '@/components/feedback/FailureAlert.vue'
import type {PublicSectionResponse} from '@/api/generated/schema'
import type {Failure} from '@/util/failure'
import {publicSectionName} from '@/util/publicSections'

/**
 * Gives a built-in page of the public site its own name. An empty name gives it its default name back, which the
 * field shows as its placeholder.
 */
const props = defineProps<{
  entry: PublicSectionResponse | null
  failure: Failure | null
}>()

const emit = defineEmits<{
  save: [entry: PublicSectionResponse, title: string]
  close: []
}>()

const {t} = useI18n()
const title = ref('')

watch(() => props.entry, entry => { title.value = entry?.title ?? '' }, {immediate: true})

function setOpen(open: boolean) {
  if (!open) emit('close')
}
</script>

<template>
  <Modal :model-value="props.entry != null" @update:model-value="setOpen">
    <form v-if="props.entry" class="space-y-4" data-testid="rename-public-section" @submit.prevent="emit('save', props.entry, title)">
      <SubHeader>{{ t('stationPages.sections.rename') }}</SubHeader>
      <div>
        <FormLabel>{{ t('stationPages.editor.titleLabel') }}</FormLabel>
        <TextInput v-model="title" :placeholder="publicSectionName(props.entry.section, null, t)" :maxlength="100"/>
        <MutedText tag="p" size="sm" class="mt-1">{{ t('stationPages.sections.renameHint') }}</MutedText>
      </div>
      <FailureAlert :failure="props.failure"/>
      <ButtonRow pair align="end">
        <SecondaryButton type="button" @click="emit('close')">{{ t('common.cancel') }}</SecondaryButton>
        <PrimaryButton type="submit">{{ t('common.save') }}</PrimaryButton>
      </ButtonRow>
    </form>
  </Modal>
</template>
