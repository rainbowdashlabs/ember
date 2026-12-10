/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {ref, watch} from 'vue'
import {useI18n} from 'vue-i18n'
import Modal from '@/components/feedback/Modal.vue'
import SubHeader from '@/components/typography/SubHeader.vue'
import MutedText from '@/components/typography/MutedText.vue'
import PrimaryButton from '@/components/button/PrimaryButton.vue'
import SecondaryButton from '@/components/button/SecondaryButton.vue'
import ButtonRow from '@/components/button/ButtonRow.vue'
import FederationSharePicker from '@/components/input/FederationSharePicker.vue'
import {federation} from '@/api'
import {ShareScope, type CapabilityType, type PartnerResponse, type ShareAudience} from '@/api/generated/schema'
import type {ShareAudienceChoice} from '@/composables/useShareAudiences'

/**
 * Who one entry of a list is shared with: nobody, every partner, or chosen federation groups and partners. Opening
 * it reads the partners and starts from the entry's current audience; saving hands the choice to the list.
 */
const props = defineProps<{
  name: string
  capability: CapabilityType
  audience: ShareAudience | undefined
  busy?: boolean
}>()

const show = defineModel<boolean>({required: true})

const emit = defineEmits<{
  save: [choice: ShareAudienceChoice]
}>()

const {t} = useI18n()

const partners = ref<PartnerResponse[]>([])
const shared = ref(false)
const scope = ref<string>(ShareScope.ALL_PARTNERS)
const partnerIds = ref<number[]>([])
const groupUids = ref<string[]>([])

watch(show, async open => {
  if (!open) return
  shared.value = props.audience !== undefined
  scope.value = props.audience?.scope ?? ShareScope.ALL_PARTNERS
  partnerIds.value = [...(props.audience?.partnerIds ?? [])]
  groupUids.value = [...(props.audience?.groupUids ?? [])]
  try {
    partners.value = await federation.listPartners()
  } catch {
    partners.value = []
  }
}, {immediate: true})

function save() {
  const specific = scope.value === ShareScope.SPECIFIC
  emit('save', {
    shared: shared.value,
    scope: specific ? ShareScope.SPECIFIC : ShareScope.ALL_PARTNERS,
    partnerIds: specific ? partnerIds.value : [],
    groupUids: specific ? groupUids.value : [],
  })
}
</script>

<template>
  <Modal v-model="show" size="lg">
    <div class="space-y-4" data-testid="share-audience-modal">
      <SubHeader>{{ t('groupShare.dialogTitle') }}</SubHeader>
      <MutedText tag="p">{{ name }}</MutedText>
      <FederationSharePicker
          v-model:shared="shared"
          v-model:scope="scope"
          v-model:partner-ids="partnerIds"
          v-model:group-uids="groupUids"
          :partners="partners"
          :capability="capability"
      />
      <ButtonRow pair align="end">
        <SecondaryButton data-cancel @click="show = false">{{ t('common.cancel') }}</SecondaryButton>
        <PrimaryButton :disabled="busy" data-testid="share-audience-save" @click="save">{{ t('common.save') }}</PrimaryButton>
      </ButtonRow>
    </div>
  </Modal>
</template>
