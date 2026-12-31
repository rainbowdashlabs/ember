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
import LabelledField from '@/components/input/LabelledField.vue'
import TextInput from '@/components/input/text/TextInput.vue'
import Modal from '@/components/feedback/Modal.vue'
import FailureAlert from '@/components/feedback/FailureAlert.vue'
import SubHeader from '@/components/typography/SubHeader.vue'
import MutedText from '@/components/typography/MutedText.vue'
import {events} from '@/api'
import {useAsyncAction} from '@/composables/useAsyncAction'

/** Adds a calendar whose breaks are kept in step from then on. It is fetched at once, so a wrong address shows here. */
const open = defineModel<boolean>({required: true})

const emit = defineEmits<{
  subscribed: []
}>()

const {t} = useI18n()

const name = ref('')
const address = ref('')

watch(open, () => {
  name.value = ''
  address.value = ''
  clearError()
})

/** The page reads its breaks again even where the dialog was closed meanwhile: the server adds the calendar all the same. */
const {running, failure, run: subscribe, clearError} = useAsyncAction(async () => {
  await events.subscribeBreakCalendar({name: name.value.trim(), address: address.value.trim()})
  open.value = false
  emit('subscribed')
})
</script>

<template>
  <Modal v-model="open">
    <div class="space-y-4">
      <SubHeader>{{ t('events.breakCalendars.subscribe') }}</SubHeader>
      <MutedText tag="p" size="sm">{{ t('events.breakCalendars.subscribeHint') }}</MutedText>

      <LabelledField :label="t('events.breakCalendars.name')">
        <TextInput v-model="name" :maxlength="100" :placeholder="t('events.breakCalendars.namePlaceholder')"/>
      </LabelledField>
      <LabelledField :label="t('events.breakCalendars.address')">
        <TextInput v-model="address" :maxlength="2000" placeholder="https://"/>
      </LabelledField>

      <FailureAlert :failure="failure"/>

      <ButtonRow pair align="end">
        <SecondaryButton :disabled="running" @click="open = false">{{ t('common.cancel') }}</SecondaryButton>
        <PrimaryButton
            :disabled="running || !name.trim() || !address.trim()"
            data-testid="break-calendar-subscribe"
            @click="subscribe"
        >
          {{ running ? t('events.breakCalendars.fetching') : t('events.breakCalendars.subscribe') }}
        </PrimaryButton>
      </ButtonRow>
    </div>
  </Modal>
</template>
