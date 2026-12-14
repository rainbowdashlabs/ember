/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {computed, ref} from 'vue'
import {usePublicSectionTitle} from '@/composables/usePublicSectionTitle'
import {PublicSection} from '@/api/generated/schema'
import {useI18n} from 'vue-i18n'
import Spinner from '@/components/feedback/Spinner.vue'
import FailureAlert from '@/components/feedback/FailureAlert.vue'
import EmptyState from '@/components/feedback/EmptyState.vue'
import ViewContent from '@/components/layout/ViewContent.vue'
import WaitlistSuccessPanel from './publicwaitlistview/WaitlistSuccessPanel.vue'
import WaitlistSelector from './publicwaitlistview/WaitlistSelector.vue'
import WaitlistFormHeader from './publicwaitlistview/WaitlistFormHeader.vue'
import WaitlistRegistrationForm from './publicwaitlistview/WaitlistRegistrationForm.vue'
import type {GuardianInput} from '@/api/waitingList'
import type {PublicWaitlistSummary, PublicWaitlistFormResponse, WaitingListField} from '@/api/generated/schema'
import {waitingList} from '@/api'
import {useAsyncLoader} from '@/composables/useAsyncLoader'
import {useAsyncAction} from '@/composables/useAsyncAction'
import {socialMeta, stationLogoImage, titleWithStation, useAbsoluteUrl} from '@/util/socialMeta'
import {usePublicStationAddress} from '@/composables/usePublicStationAddress'

const {t} = useI18n()
const ownTitle = usePublicSectionTitle(PublicSection.WAITING_LIST)
const {station, stationUid} = usePublicStationAddress()
const headTitle = computed(() => titleWithStation(ownTitle.value ?? t('publicStation.waitlist'), station.value?.name))
const absoluteUrl = useAbsoluteUrl()

useHead(computed(() => {
  const info = station.value
  return {
    title: headTitle.value,
    meta: info
        ? socialMeta({
          title: headTitle.value,
          description: t('publicStation.meta.waitlist', {station: info.name}),
          imageUrl: absoluteUrl(stationLogoImage(info)),
        })
        : [],
  }
}))

const lists = ref<PublicWaitlistSummary[]>([])
const selectedListId = ref<number | null>(null)
const form = ref<PublicWaitlistFormResponse | null>(null)

const firstname = ref('')
const lastname = ref('')
const email = ref('')
const notes = ref('')
const guardians = ref<GuardianInput[]>([{firstname: '', lastname: '', email: '', phone: ''}])
const fieldValues = ref<Record<number, string>>({})
const submitted = ref(false)

function addGuardian() {
  guardians.value = [...guardians.value, {firstname: '', lastname: '', email: '', phone: ''}]
}

function removeGuardian(index: number) {
  guardians.value = guardians.value.filter((_, i) => i !== index)
}

const {loading, failure: listsFailure} = useAsyncLoader(async () => {
  lists.value = await waitingList.listPublicWaitlists(stationUid.value)
  const [onlyList] = lists.value
  if (lists.value.length === 1 && onlyList) {
    selectedListId.value = onlyList.id
    await loadForm()
  }
})

const {loading: loadingForm, failure: formFailure, reload: fetchForm} = useAsyncLoader(async (isCurrent) => {
  const fetched = await waitingList.getPublicWaitlistForm(stationUid.value, selectedListId.value as number)
  if (!isCurrent()) return
  form.value = fetched
  fieldValues.value = {}
}, {autoLoad: false})

async function loadForm() {
  if (!selectedListId.value) return
  await fetchForm()
}

async function selectList(id: number) {
  selectedListId.value = id
  await loadForm()
}

function setFieldValue(field: WaitingListField, value: string) {
  fieldValues.value[field.id] = value
}

function clearSelection() {
  form.value = null
  selectedListId.value = null
}

const consentAccepted = ref(false)
const consentVersion = ref('')
const privacyVersion = ref('')
const tosVersion = ref('')

const canSubmit = computed(() => {
  if (!firstname.value.trim()) return false
  if (!form.value) return false
  if (form.value.sendsMail && !email.value.trim()) return false
  if (!consentAccepted.value) return false
  for (const f of form.value.fields) {
    if (f.required && !fieldValues.value[f.id]?.trim()) return false
  }
  return true
})

const {running: submitting, failure: submitFailure, run: submit} = useAsyncAction(async () => {
  if (!selectedListId.value || !canSubmit.value) return
  const guardianData = guardians.value
      .filter(g => g.firstname.trim() || g.email.trim())
      .map(g => ({firstname: g.firstname.trim(), lastname: g.lastname.trim(), email: g.email.trim(), phone: g.phone.trim()}))
  const values: Record<number, unknown> = {}
  for (const [k, v] of Object.entries(fieldValues.value)) {
    if (v) values[Number(k)] = v
  }
  await waitingList.submitPublicRegistration(stationUid.value, selectedListId.value, {
    firstname: firstname.value.trim(),
    lastname: lastname.value.trim(),
    email: email.value.trim(),
    guardians: guardianData,
    values,
    notes: notes.value.trim() || undefined,
    consentVersion: consentVersion.value,
    privacyVersion: privacyVersion.value,
    tosVersion: tosVersion.value,
  })
  submitted.value = true
})

/**
 * The one failure to show, in the order that leaves the reader something to act on. A registration
 * that could not be sent is the thing they were last doing, so it wins over anything the page failed
 * to fetch behind it.
 */
const failure = computed(() => submitFailure.value ?? formFailure.value ?? listsFailure.value)
</script>

<template>
  <ViewContent :title="ownTitle ?? t('pages.public-waitlist.title')" :subtitle="t('pages.public-waitlist.subtitle')">
    <div class="max-w-2xl mx-auto space-y-6">
      <Spinner v-if="loading" size="lg"/>
      <FailureAlert :failure="failure"/>

      <WaitlistSuccessPanel v-if="submitted" :confirmed-by-mail="form?.sendsMail ?? true"/>

      <template v-if="!loading && !submitted">
        <EmptyState v-if="lists.length === 0">{{ t('waitingList.publicRegistration.noLists') }}</EmptyState>

        <WaitlistSelector
            v-if="lists.length > 1 && !form"
            :lists="lists"
            @select="selectList"
        />

        <Spinner v-if="loadingForm" size="lg"/>
        <template v-if="form && !loadingForm">
          <WaitlistFormHeader
              :list-name="form.listName"
              :list-description="form.listDescription"
              :show-back="lists.length > 1"
              @back="clearSelection"
          />
          <WaitlistRegistrationForm
              :form="form"
              v-model:firstname="firstname"
              v-model:lastname="lastname"
              v-model:email="email"
              v-model:notes="notes"
              :guardians="guardians"
              :field-values="fieldValues"
              v-model:consent-accepted="consentAccepted"
              v-model:consent-version="consentVersion"
              v-model:privacy-version="privacyVersion"
              v-model:tos-version="tosVersion"
              :can-submit="canSubmit"
              :submitting="submitting"
              @add-guardian="addGuardian"
              @remove-guardian="removeGuardian"
              @set-field="setFieldValue"
              @submit="submit"
          />
        </template>
      </template>
    </div>
  </ViewContent>
</template>
