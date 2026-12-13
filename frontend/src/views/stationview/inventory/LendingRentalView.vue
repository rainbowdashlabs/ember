/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {computed, ref} from 'vue'
import {useI18n} from 'vue-i18n'
import AsyncSection from '@/components/feedback/AsyncSection.vue'
import ConfirmDeleteModal from '@/components/feedback/ConfirmDeleteModal.vue'
import FailureAlert from '@/components/feedback/FailureAlert.vue'
import ViewContent from '@/components/layout/ViewContent.vue'
import ButtonRow from '@/components/button/ButtonRow.vue'
import SaveButton from '@/components/button/SaveButton.vue'
import {fromCompletion, type MemberOption} from '@/components/input/select/memberOption'
import * as rental from '@/api/lendingRental'
import * as stationMembers from '@/api/stationMembers'
import {useAsyncLoader} from '@/composables/useAsyncLoader'
import {useConfirmAction} from '@/composables/useConfirmAction'
import {useSession} from '@/composables/useSession'
import {describeFailure, type Failure} from '@/util/failure'
import RentalOpenSection from './lendingrentalview/RentalOpenSection.vue'
import RentalTermsSection from './lendingrentalview/RentalTermsSection.vue'
import RentalLimitsSection from './lendingrentalview/RentalLimitsSection.vue'
import RentalNotifySection from './lendingrentalview/RentalNotifySection.vue'
import RentalEmbedSection from './lendingrentalview/RentalEmbedSection.vue'
import RentalQuestionsSection from './lendingrentalview/RentalQuestionsSection.vue'
import RentalInvoicingSection from './lendingrentalview/RentalInvoicingSection.vue'
import RentalAgreementSection from './lendingrentalview/RentalAgreementSection.vue'
import {StationModule} from '@/api/generated/schema'
import {rentalFieldChangeOf, rentalFieldDraftOf, type RentalFieldDraft} from './lendingrentalview/rentalFieldDraft'
import {embedOriginsFit, rentalSettingsChangeOf, rentalSettingsDraftOf, type RentalSettingsDraft} from './lendingrentalview/rentalSettingsDraft'

/**
 * How the station rents gear out to the public: whether the rental is open, the terms and the privacy notice
 * guests agree to, the limits of a request, who hears of a new request, the sites that may show the catalog, and
 * the questions every guest answers, and the rental agreement guests sign. Saving the settings writes all of them at
 * once; the questions and the rental agreement are saved on their own.
 */
const {t} = useI18n()
const {sessionInfo, isModuleEnabled} = useSession()
const stationUid = computed(() => sessionInfo.value?.stationId ?? '')

const draft = ref<RentalSettingsDraft | null>(null)
const canOpen = ref(false)
const longestRetentionDays = ref(0)
const fields = ref<RentalFieldDraft[]>([])
const members = ref<MemberOption[]>([])
const saveFailure = ref<Failure | null>(null)

async function loadFields() {
  const read = await rental.listRentalFields()
  fields.value = [...read].sort((a, b) => a.position - b.position).map(rentalFieldDraftOf)
}

const {loading, failure} = useAsyncLoader(async (isCurrent) => {
  const [view, completions] = await Promise.all([
    rental.getRentalSettings(),
    stationMembers.listCompletions().catch(() => []),
    loadFields(),
  ])
  if (!isCurrent()) return
  draft.value = rentalSettingsDraftOf(view.settings)
  canOpen.value = view.canOpen
  longestRetentionDays.value = view.longestRetentionDays
  members.value = completions.map(fromCompletion)
})

/** Whether the server would take the settings as they stand, so saving is offered only then. */
const savable = computed(() => draft.value != null
  && embedOriginsFit(draft.value.embedOrigins)
  && (draft.value.guestRetentionDays == null
    || (draft.value.guestRetentionDays >= 1 && draft.value.guestRetentionDays <= longestRetentionDays.value)))

async function saveSettings() {
  if (!draft.value) return
  saveFailure.value = null
  try {
    const view = await rental.saveRentalSettings(rentalSettingsChangeOf(draft.value))
    draft.value = rentalSettingsDraftOf(view.settings)
    canOpen.value = view.canOpen
    longestRetentionDays.value = view.longestRetentionDays
  } catch (e) {
    saveFailure.value = describeFailure(e, t)
    throw e
  }
}

async function saveFields() {
  saveFailure.value = null
  try {
    const ids: number[] = []
    for (const field of fields.value) {
      const change = rentalFieldChangeOf(field)
      if (field.id == null) {
        ids.push((await rental.createRentalField(change)).id)
      } else {
        await rental.updateRentalField(field.id, change)
        ids.push(field.id)
      }
    }
    await rental.orderRentalFields(ids)
    await loadFields()
  } catch (e) {
    saveFailure.value = describeFailure(e, t)
    throw e
  }
}

const removal = useConfirmAction<RentalFieldDraft>({
  onConfirm: field => rental.deleteRentalField(field.id!),
  onSuccess: field => {
    fields.value = fields.value.filter(existing => existing !== field)
  },
  failure: saveFailure,
})

function removeField(index: number) {
  const field = fields.value[index]
  if (!field) return
  if (field.id == null) {
    fields.value = fields.value.filter((_, i) => i !== index)
    return
  }
  removal.request(field)
}
</script>

<template>
  <ViewContent :title="t('pages.inventory-lending-rental.title')" :subtitle="t('pages.inventory-lending-rental.subtitle')">
    <AsyncSection :loading="loading" :failure="failure">
      <div v-if="draft" class="space-y-6">
        <RentalOpenSection v-model="draft.enabled" :can-open="canOpen"/>
        <RentalTermsSection v-model:terms-text="draft.termsText" v-model:privacy-link="draft.privacyLink"/>
        <RentalLimitsSection v-model:notice-days="draft.noticeDays" v-model:longest-days="draft.longestDays"
                             v-model:horizon-months="draft.horizonMonths" v-model:default-max-per-request="draft.defaultMaxPerRequest"
                             v-model:guest-retention-days="draft.guestRetentionDays" v-model:deposit-cap="draft.depositCap"
                             :longest-retention-days="longestRetentionDays"/>
        <RentalNotifySection v-model:notify="draft.notify" v-model:member-ids="draft.notifyMemberIds" :members="members"/>
        <RentalEmbedSection v-model="draft.embedOrigins" :station-uid="stationUid"/>
        <FailureAlert :failure="saveFailure"/>
        <ButtonRow align="end">
          <SaveButton :action="saveSettings" :disabled="!savable" data-testid="rental-settings-save">{{ t('lendingRental.save') }}</SaveButton>
        </ButtonRow>
        <RentalQuestionsSection v-model="fields" :save-fields="saveFields" @delete="removeField"/>
        <RentalAgreementSection/>
        <RentalInvoicingSection v-if="isModuleEnabled(StationModule.FINANCE)"/>
      </div>
    </AsyncSection>
    <ConfirmDeleteModal v-model="removal.show.value" :title="t('lendingRental.questionDeleteTitle')"
                        :message="t('lendingRental.questionDeleteConfirm', {name: removal.target.value?.name ?? ''})"
                        @confirm="removal.confirm"/>
  </ViewContent>
</template>
