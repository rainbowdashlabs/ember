/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup>
import {computed, ref, useId} from 'vue'
import {useI18n} from 'vue-i18n'
import ErrorBadge from '@/components/badge/ErrorBadge.vue'
import SecondaryBadge from '@/components/badge/SecondaryBadge.vue'
import SuccessBadge from '@/components/badge/SuccessBadge.vue'
import ButtonRow from '@/components/button/ButtonRow.vue'
import PrimaryButton from '@/components/button/PrimaryButton.vue'
import SecondaryButton from '@/components/button/SecondaryButton.vue'
import NeutralContainer from '@/components/container/NeutralContainer.vue'
import AppIcon from '@/components/display/AppIcon.vue'
import FailureAlert from '@/components/feedback/FailureAlert.vue'
import SignaturePad from '@/components/input/SignaturePad.vue'
import TextInput from '@/components/input/text/TextInput.vue'
import CheckboxInput from '@/components/input/toggle/CheckboxInput.vue'
import FieldLabel from '@/components/typography/FieldLabel.vue'
import MutedText from '@/components/typography/MutedText.vue'
import SubHeader from '@/components/typography/SubHeader.vue'
import * as manage from '@/api/publicRentalManage'
import type {GuestAgreementView} from '@/api/generated/schema'
import {useAsyncAction} from '@/composables/useAsyncAction'
import {useAsyncLoader} from '@/composables/useAsyncLoader'
import {downloadAuthed} from '@/util/downloadAuthed'
import {formatDateTime} from '@/util/format'
import {draftBase64, type SignatureDraft} from '@/util/signatureDraft'

/**
 * The rental agreement of a guest's loan as the mailed link opens it: its title, a badge for whether it is signed
 * or still needs a signature, and its PDF to download. While the guest may sign, the statement is a box to tick,
 * with the name to sign under and a signature drawn or typed on the screen; once signed, the agreement is read again.
 * The signature names the agreement as it was read. Where the station drew it again meanwhile, the refusal is shown
 * and the new agreement is read, with its statement to tick afresh. A loan without an agreement shows nothing.
 */
const props = defineProps<{
  token: string
}>()

/** The refusal when the agreement was drawn again after the guest opened it. */
const AGREEMENT_REDRAWN = 'X-225'

const {t} = useI18n()
const boxId = useId()
const nameId = useId()

const agreement = ref<GuestAgreementView | null>(null)
const confirmed = ref(false)
const signerName = ref('')
const draft = ref<SignatureDraft | null>(null)

const {failure, reload} = useAsyncLoader(async (isCurrent) => {
  const read = await manage.getGuestAgreement(props.token)
  if (isCurrent()) agreement.value = read
})

const signable = computed(() => confirmed.value && signerName.value.trim().length > 0 && draft.value != null)

const {run: signRead, running: signing, failure: signFailure} = useAsyncAction(async () => {
  if (!draft.value || !agreement.value) return
  await manage.signGuestAgreement(props.token, {
    documentId: agreement.value.documentId,
    signerName: signerName.value.trim(),
    confirmed: confirmed.value,
    picture: draftBase64(draft.value),
  })
  await reload()
})

async function sign() {
  await signRead()
  if (signFailure.value?.code !== AGREEMENT_REDRAWN) return
  confirmed.value = false
  await reload()
}

const {run: download, failure: downloadFailure} = useAsyncAction(
  () => downloadAuthed(manage.guestAgreementFileUrl(props.token)))
</script>

<template>
  <NeutralContainer v-if="agreement" class="space-y-3" data-testid="rental-manage-agreement">
    <div class="flex flex-wrap items-center justify-between gap-2">
      <SubHeader>{{ t('publicRentalManage.agreement.title') }}</SubHeader>
      <SuccessBadge v-if="agreement.signedAt" data-testid="rental-agreement-signed">
        <AppIcon :icon="['fas', 'file-signature']" class="mr-1"/>{{ t('publicRentalManage.agreement.signed') }}
      </SuccessBadge>
      <ErrorBadge v-else-if="agreement.required" data-testid="rental-agreement-required">
        <AppIcon :icon="['fas', 'signature']" class="mr-1"/>{{ t('publicRentalManage.agreement.required') }}
      </ErrorBadge>
      <SecondaryBadge v-else data-testid="rental-agreement-unsigned">{{ t('publicRentalManage.agreement.unsigned') }}</SecondaryBadge>
    </div>
    <p class="font-medium">{{ agreement.title }}</p>
    <MutedText v-if="agreement.signedAt" tag="p" size="sm" data-testid="rental-agreement-signed-by">
      {{ t('publicRentalManage.agreement.signedBy', {name: agreement.signerName ?? '', time: formatDateTime(agreement.signedAt)}) }}
    </MutedText>
    <MutedText v-else-if="agreement.required" tag="p" size="sm">{{ t('publicRentalManage.agreement.requiredHint') }}</MutedText>
    <FailureAlert :failure="downloadFailure"/>
    <ButtonRow>
      <SecondaryButton :icon="['fas', 'download']" data-testid="rental-agreement-download" @click="download()">
        {{ t('publicRentalManage.agreement.download') }}
      </SecondaryButton>
    </ButtonRow>
    <div v-if="agreement.canSign" class="space-y-3 border-t border-(--border) pt-3" data-testid="rental-agreement-signing">
      <FieldLabel inline :for="boxId" class="cursor-pointer">
        <CheckboxInput :id="boxId" v-model="confirmed" data-testid="rental-agreement-confirm"/>
        <span class="whitespace-pre-line">{{ agreement.statement }}</span>
      </FieldLabel>
      <div class="space-y-1">
        <FieldLabel :for="nameId">{{ t('publicRentalManage.agreement.name') }}</FieldLabel>
        <TextInput :id="nameId" v-model="signerName" autocomplete="name" class="w-full" data-testid="rental-agreement-name"/>
        <MutedText tag="p" size="sm">{{ t('publicRentalManage.agreement.nameHelp') }}</MutedText>
      </div>
      <SignaturePad v-model="draft" :signer="signerName.trim() || null"/>
      <FailureAlert :failure="signFailure"/>
      <ButtonRow align="end">
        <PrimaryButton :icon="['fas', 'file-signature']" :disabled="!signable || signing" data-testid="rental-agreement-sign"
                       @click="sign()">
          {{ t('publicRentalManage.agreement.sign') }}
        </PrimaryButton>
      </ButtonRow>
    </div>
  </NeutralContainer>
  <FailureAlert v-else :failure="failure"/>
</template>
