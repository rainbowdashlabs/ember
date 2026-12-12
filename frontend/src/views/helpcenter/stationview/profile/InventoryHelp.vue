/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup>
import {computed, ref} from 'vue'
import AttachmentsPanel from '@/components/attachments/AttachmentsPanel.vue'
import BorrowedGearSection from '@/components/inventory/BorrowedGearSection.vue'
import {sampleMemberDocuments, sampleReader} from '@/views/helpcenter/stationview/inventory/documentsSample'
import {useI18n} from 'vue-i18n'
import HelpArticle from '@/components/helpcenter/HelpArticle.vue'
import HelpSection from '@/components/helpcenter/HelpSection.vue'
import HelpTip from '@/components/helpcenter/HelpTip.vue'
import HelpRoleToggle from '@/components/helpcenter/HelpRoleToggle.vue'
import type {HelpPerspective} from '@/components/helpcenter/HelpRoleToggle.vue'
import SectionHeader from '@/components/typography/SectionHeader.vue'
import SubHeader from '@/components/typography/SubHeader.vue'
import PrimaryButton from '@/components/button/PrimaryButton.vue'
import SecondaryButton from '@/components/button/SecondaryButton.vue'
import ButtonRow from '@/components/button/ButtonRow.vue'
import SelectInput from '@/components/input/select/SelectInput.vue'
import InventoryItemCard from '@/views/stationview/inventory/InventoryItemCard.vue'
import Modal from '@/components/feedback/Modal.vue'
import ExchangeReasonPicker from '@/components/movement/ExchangeReasonPicker.vue'
import {
  ItemCustody,
  ItemOwner,
  MovementState,
  StationPermission,
  StepActor,
  type BorrowedGearItem,
  type InventorySize,
  type MyInventoryItem,
} from '@/api/generated/schema'

const {t} = useI18n()
const myDocuments = computed(() => sampleReader(sampleMemberDocuments(t), t))

/** Two loans: one running, one past its last day. */
const borrowedSample = computed<BorrowedGearItem[]>(() => [
  {itemId: 1, inventoryId: 1, name: t('helpCenter.inventoryMy.borrowedSampleTent'), internalId: 'Z-3', inventoryName: t('helpCenter.inventoryMy.borrowedSampleTents'),
    icon: 'tent', color: null, loanId: 1, until: '2026-12-20', overdue: false},
  {itemId: 2, inventoryId: 2, name: t('helpCenter.inventoryMy.borrowedSampleLamp'), internalId: null, inventoryName: t('helpCenter.inventoryMy.borrowedSampleLamps'),
    icon: 'lightbulb', color: null, loanId: 2, until: '2026-12-08', overdue: true},
])

const perspectives: HelpPerspective[] = [
  {key: 'member', label: t('helpCenter.roles.member'), permissions: [StationPermission.USER]},
  {key: 'memberManager', label: t('helpCenter.roles.memberManager'), permissions: [StationPermission.MEMBER_GUARDIAN]},
]
const activeView = ref('')
const showExchangeModal = ref(false)

const DEMO_SIZES = ['S', 'M', 'L', 'XL'].map((label, position) =>
    ({id: position + 1, inventoryId: 1, label, position} as InventorySize))
const demoNewSizeId = ref<number | null>(2)
const demoReason = ref('')

/** The fields a member's own piece carries when nothing about it is out of the ordinary. */
function dummyPiece(piece: Partial<MyInventoryItem> & Pick<MyInventoryItem, 'id' | 'inventoryId' | 'inventoryName' | 'name'>): MyInventoryItem {
  return {
    internalId: null, inventoryHomogeneous: true, sizeId: null, sizeName: null, lostAt: null,
    custody: ItemCustody.WITH_MEMBER, movement: null, ownerKind: ItemOwner.STATION,
    ownerClusterId: null, lostNote: null, lostNoteBy: null, icon: null, color: null, lastContainerId: null, ...piece,
  }
}

const dummyHelm = dummyPiece({
  id: 1, inventoryId: 1, inventoryName: 'Helme', name: 'Helm #12',
  sizeName: 'M', sizeId: 2, internalId: 'HLM-2024-012',
})
/**
 * A piece with something running on it shows the last step that happened, in the chain's own words,
 * and whose turn it is now.
 */
const dummyJackeOnItsWay = dummyPiece({
  id: 2, inventoryId: 2, inventoryName: 'Jacken', name: 'Einsatzjacke #7',
  sizeName: 'L', sizeId: 3, internalId: 'JCK-2023-007',
  movement: {
    id: 1, state: MovementState.OPEN, reachedStepLabel: 'Tausch angefordert',
    currentStepActor: StepActor.STATION, ownerKind: ItemOwner.STATION, ownerName: null,
  },
})
const dummyStiefel = dummyPiece({
  id: 3, inventoryId: 3, inventoryName: 'Stiefel', name: 'Stiefel #3',
  sizeName: '42', sizeId: 4, lostAt: '2026-03-01T00:00:00Z', custody: ItemCustody.LOST,
})
</script>

<template>
  <HelpArticle :title="t('helpCenter.inventoryMy.title')" :subtitle="t('helpCenter.inventoryMy.subtitle')">
    <HelpSection :title="t('helpCenter.inventoryMy.whatIs')">
      <p>{{ t('helpCenter.inventoryMy.whatIsText') }}</p>
    </HelpSection>

    <HelpRoleToggle v-model="activeView" :perspectives="perspectives"/>

    <template v-if="activeView === 'memberManager'">
      <div class="flex items-center justify-between flex-wrap gap-2">
        <SectionHeader>{{ t('profile.inventory') }}</SectionHeader>
        <SelectInput model-value="self" class="w-48 text-sm">
          <option value="self">{{ t('profile.myInventorySelf') }}</option>
          <option value="1">{{ t('helpCenter.sample.people.lenaMustermann') }}</option>
          <option value="2">{{ t('helpCenter.sample.people.timMustermann') }}</option>
        </SelectInput>
      </div>
    </template>

    <div class="space-y-6">
      <div>
        <div class="flex items-center justify-between mb-2">
          <SubHeader>{{ t('helpCenter.sample.equipment.helmets') }}</SubHeader>
          <span class="text-sm text-(--text-muted)">1 / 1</span>
        </div>
        <div class="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-3 gap-2">
          <InventoryItemCard :item="dummyHelm" :show-exchange-button="true" @request-exchange="showExchangeModal = true"/>
        </div>
      </div>

      <div>
        <div class="flex items-center justify-between mb-2">
          <SubHeader>{{ t('helpCenter.sample.equipment.jackets') }}</SubHeader>
          <span class="text-sm text-(--text-muted)">1 / 1</span>
        </div>
        <div class="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-3 gap-2">
          <InventoryItemCard :item="dummyJackeOnItsWay" :show-exchange-button="true"/>
        </div>
      </div>

      <div>
        <div class="flex items-center justify-between mb-2">
          <SubHeader>{{ t('helpCenter.sample.equipment.boots') }}</SubHeader>
          <span class="text-sm text-(--text-muted)">
            1 / 1
            <span class="text-error">{{ t('helpCenter.sample.equipment.oneMissing') }}</span>
          </span>
        </div>
        <div class="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-3 gap-2">
          <InventoryItemCard :item="dummyStiefel" :show-exchange-button="false"/>
        </div>
      </div>
    </div>

    <HelpSection :title="t('helpCenter.inventoryMy.exchangeTitle')">
      <p>{{ t('helpCenter.inventoryMy.exchangeText') }}</p>
    </HelpSection>

    <HelpSection :title="t('helpCenter.inventoryMy.runningTitle')">
      <p>{{ t('helpCenter.inventoryMy.runningText') }}</p>
    </HelpSection>

    <HelpSection :title="t('helpCenter.inventoryMy.withdrawTitle')">
      <p>{{ t('helpCenter.inventoryMy.withdrawText') }}</p>
    </HelpSection>

    <HelpSection :title="t('helpCenter.inventoryMy.documentsTitle')">
      <p>{{ t('helpCenter.inventoryMy.documentsText') }}</p>
      <AttachmentsPanel :reader="myDocuments" :title="t('inventory.documents.dialogTitle', {name: t('helpCenter.inventoryMy.documentsSampleName')})"/>
    </HelpSection>

    <HelpSection :title="t('helpCenter.inventoryMy.borrowedTitle')">
      <p>{{ t('helpCenter.inventoryMy.borrowedText') }}</p>
      <p>{{ t('helpCenter.inventoryMy.overdueText') }}</p>
      <BorrowedGearSection :items="borrowedSample"/>
    </HelpSection>

    <HelpSection :title="t('helpCenter.inventoryMy.lostTitle')">
      <p>{{ t('helpCenter.inventoryMy.lostText') }}</p>
      <p>{{ t('helpCenter.inventoryMy.lostNoteText') }}</p>
      <p>{{ t('helpCenter.inventoryMy.lostReplacementText') }}</p>
    </HelpSection>

    <Modal v-model="showExchangeModal">
      <div class="space-y-3">
        <SectionHeader>{{ t('profile.requestExchange') }}</SectionHeader>
        <p class="text-sm">{{ t('helpCenter.sample.equipment.helmetNumber12') }}</p>
        <ExchangeReasonPicker
            v-model:new-size-id="demoNewSizeId"
            v-model:text="demoReason"
            :sizes="DEMO_SIZES"
            :current-size-id="2"
        />
        <ButtonRow pair align="end">
          <SecondaryButton @click="showExchangeModal = false">{{ t('common.cancel') }}</SecondaryButton>
          <PrimaryButton disabled>{{ t('profile.submitExchange') }}</PrimaryButton>
        </ButtonRow>
      </div>
    </Modal>

    <HelpTip>{{ t('helpCenter.inventoryMy.tip') }}</HelpTip>
  </HelpArticle>
</template>
