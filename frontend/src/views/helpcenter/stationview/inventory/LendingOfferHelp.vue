/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup>
import {computed} from 'vue'
import {useI18n} from 'vue-i18n'
import HelpArticle from '@/components/helpcenter/HelpArticle.vue'
import HelpSection from '@/components/helpcenter/HelpSection.vue'
import HelpTip from '@/components/helpcenter/HelpTip.vue'
import NeutralContainer from '@/components/container/NeutralContainer.vue'
import {CapabilityType, type OfferProduct} from '@/api/generated/schema'
import OfferCard from '@/views/stationview/inventory/lendingofferview/OfferCard.vue'
import GroupTargetList from '@/components/input/GroupTargetList.vue'
import SelectInput from '@/components/input/select/SelectInput.vue'
import {provideSampleGroups, SAMPLE_GROUP_UID, sampleShareGroups} from '@/views/helpcenter/stationview/federationGroupSamples'

const {t} = useI18n()
const shareGroups = sampleShareGroups(t)
provideSampleGroups(t)

const sample = computed<OfferProduct>(() => ({
  inventoryId: 1, name: 'Funkgeräte', description: 'Handfunkgeräte für Übungen.', pictureKey: null, icon: null, color: null,
  homogeneous: false, pieceCount: 14, share: {grant: 'GRANT', scope: 'ALL_PARTNERS', partnerIds: [], groups: []}, offered: true, visible: null,
  kinds: [
    {artId: 1, name: 'FuG 8b', description: '', pictureKey: null, pieceCount: 10, share: null, visible: null},
    {artId: 2, name: 'Koffer', description: '', pictureKey: null, pieceCount: 2, share: {grant: 'WITHHOLD', scope: 'ALL_PARTNERS', partnerIds: [], groups: []}, visible: null},
  ],
  pieces: [],
  sets: [
    {setId: 1, name: t('helpCenter.inventoryLendingOffer.sampleSet'), description: '', pictureKey: null, position: 0,
      parts: [{artId: 1, itemId: null, quantity: 4}, {artId: 2, itemId: null, quantity: 1}], offered: false, visible: null},
  ],
}))
</script>

<template>
  <HelpArticle :title="t('helpCenter.inventoryLendingOffer.title')" :subtitle="t('helpCenter.inventoryLendingOffer.subtitle')">
    <HelpSection :title="t('helpCenter.inventoryLendingOffer.whatIs')">
      <p>{{ t('helpCenter.inventoryLendingOffer.whatIsText') }}</p>
      <p>{{ t('helpCenter.inventoryLendingOffer.shareText') }}</p>
    </HelpSection>
    <HelpSection :title="t('helpCenter.inventoryLendingOffer.levelsTitle')">
      <p>{{ t('helpCenter.inventoryLendingOffer.levelsText') }}</p>
      <p>{{ t('helpCenter.inventoryLendingOffer.levelsText2') }}</p>
    </HelpSection>
    <HelpSection :title="t('helpCenter.inventoryLendingOffer.termsTitle')">
      <p>{{ t('helpCenter.inventoryLendingOffer.termsText') }}</p>
      <p>{{ t('helpCenter.inventoryLendingOffer.termsText2') }}</p>
      <p>{{ t('helpCenter.inventoryLendingOffer.publicTermsText') }}</p>
    </HelpSection>
    <HelpSection :title="t('helpCenter.inventoryLendingOffer.howTo')">
      <p>{{ t('helpCenter.inventoryLendingOffer.textText') }}</p>
      <p>{{ t('helpCenter.inventoryLendingOffer.bulkText') }}</p>
      <p>{{ t('helpCenter.inventoryLendingOffer.viewAsText') }}</p>
      <p>{{ t('helpCenter.inventoryLendingOffer.setsText') }}</p>
    </HelpSection>
    <HelpSection :title="t('helpCenter.inventoryLendingOffer.exampleTitle')">
      <NeutralContainer>
        <OfferCard :product="sample" :selected="new Set()" :editable="false" readonly/>
      </NeutralContainer>
    </HelpSection>
    <HelpSection :title="t('helpCenter.federationGroupShare.pickerTitle')">
      <p>{{ t('helpCenter.federationGroupShare.lendingGroupsText') }}</p>
      <p>{{ t('helpCenter.federationGroupShare.lendingRulesText') }}</p>
      <NeutralContainer>
        <GroupTargetList :model-value="[SAMPLE_GROUP_UID]" :groups="shareGroups" :capability="CapabilityType.INVENTORY_LEND">
          <template #row>
            <SelectInput model-value="" class="w-full">
              <option value="">{{ t('lendingShare.groupGrantInherit') }}</option>
              <option value="GRANT">{{ t('lendingShare.grantValues.GRANT') }}</option>
              <option value="WITHHOLD">{{ t('lendingShare.grantValues.WITHHOLD') }}</option>
            </SelectInput>
          </template>
        </GroupTargetList>
      </NeutralContainer>
    </HelpSection>
    <HelpTip>{{ t('helpCenter.inventoryLendingOffer.tip') }}</HelpTip>
  </HelpArticle>
</template>
