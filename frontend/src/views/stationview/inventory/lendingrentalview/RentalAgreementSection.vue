/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {computed, ref, useId} from 'vue'
import {useI18n} from 'vue-i18n'
import ButtonRow from '@/components/button/ButtonRow.vue'
import SaveButton from '@/components/button/SaveButton.vue'
import NeutralContainer from '@/components/container/NeutralContainer.vue'
import Alert from '@/components/feedback/Alert.vue'
import AsyncSection from '@/components/feedback/AsyncSection.vue'
import FailureAlert from '@/components/feedback/FailureAlert.vue'
import SelectInput from '@/components/input/select/SelectInput.vue'
import ToggleSetting from '@/components/input/toggle/ToggleSetting.vue'
import AppLink from '@/components/navigation/AppLink.vue'
import LibraryLoadButton from '@/components/documents/LibraryLoadButton.vue'
import FieldLabel from '@/components/typography/FieldLabel.vue'
import MutedText from '@/components/typography/MutedText.vue'
import SubHeader from '@/components/typography/SubHeader.vue'
import * as rental from '@/api/lendingRental'
import {TemplateFinanceKind, type AgreementSettingsView, type DocumentTemplateResponse} from '@/api/generated/schema'
import {useAsyncLoader} from '@/composables/useAsyncLoader'
import {describeFailure, type Failure} from '@/util/failure'

/**
 * Which template the rental agreement of a guest loan is drawn from, and whether the gear is handed out only once the
 * guest has signed it. Only a rental agreement template with a signature line for the borrower can be chosen; one
 * without that line is listed but cannot be picked. Where no template can be chosen, a hint leads to the document
 * templates, where a template of the kind rental agreement is made, and for an editor of templates to the library's
 * rental agreement, which once loaded is chosen at once.
 */
const {t} = useI18n()
const templateFieldId = useId()

const TEMPLATES_ROUTE = '/org/documents/templates'

const view = ref<AgreementSettingsView | null>(null)
const templateId = ref<number | null>(null)
const signedBeforeHandout = ref(false)
const saveFailure = ref<Failure | null>(null)

function adopt(read: AgreementSettingsView) {
  view.value = read
  templateId.value = read.templateId
  signedBeforeHandout.value = read.signedBeforeHandout
}

const {loading, failure} = useAsyncLoader(async (isCurrent) => {
  const read = await rental.getRentalAgreementSettings()
  if (isCurrent()) adopt(read)
})

async function takeLoaded(template: DocumentTemplateResponse) {
  saveFailure.value = null
  try {
    adopt(await rental.getRentalAgreementSettings())
    templateId.value = template.id
  } catch (e) {
    saveFailure.value = describeFailure(e, t)
  }
}

const choosable = computed(() => (view.value?.templates ?? []).some(template => template.asksBorrowerToSign))

async function save() {
  saveFailure.value = null
  try {
    adopt(await rental.saveRentalAgreementSettings({
      templateId: templateId.value,
      signedBeforeHandout: templateId.value != null && signedBeforeHandout.value,
    }))
  } catch (e) {
    saveFailure.value = describeFailure(e, t)
    throw e
  }
}
</script>

<template>
  <NeutralContainer class="space-y-3" data-testid="rental-agreement">
    <SubHeader>{{ t('lendingRental.agreementTitle') }}</SubHeader>
    <MutedText tag="p">{{ t('lendingRental.agreementHint') }}</MutedText>
    <AsyncSection :loading="loading" :failure="failure">
      <div v-if="view" class="space-y-3">
        <Alert v-if="!choosable" variant="info" data-testid="rental-agreement-no-template">
          <p>{{ t('lendingRental.agreementNoTemplate') }}</p>
          <AppLink :href="TEMPLATES_ROUTE" :icon="['fas', 'file-signature']">{{ t('lendingRental.agreementToTemplates') }}</AppLink>
          <LibraryLoadButton :kind="TemplateFinanceKind.RENTAL_AGREEMENT" class="mt-2" @loaded="takeLoaded"/>
        </Alert>
        <div class="space-y-1">
          <FieldLabel :for="templateFieldId">{{ t('lendingRental.agreementTemplate') }}</FieldLabel>
          <SelectInput :id="templateFieldId" v-model="templateId" class="w-full" data-testid="rental-agreement-template">
            <option :value="null">{{ t('lendingRental.agreementNone') }}</option>
            <option v-for="template in view.templates" :key="template.id" :value="template.id"
                    :disabled="!template.asksBorrowerToSign">
              {{ template.asksBorrowerToSign ? template.name : t('lendingRental.agreementUnsignable', {name: template.name}) }}
            </option>
          </SelectInput>
        </div>
        <ToggleSetting v-model="signedBeforeHandout" :label="t('lendingRental.agreementBeforeHandout')"
                       :hint="t('lendingRental.agreementBeforeHandoutHint')" :disabled="templateId == null"
                       data-testid="rental-agreement-before-handout"/>
        <FailureAlert :failure="saveFailure"/>
        <ButtonRow align="end">
          <SaveButton :action="save" data-testid="rental-agreement-save">{{ t('lendingRental.agreementSave') }}</SaveButton>
        </ButtonRow>
      </div>
    </AsyncSection>
  </NeutralContainer>
</template>
