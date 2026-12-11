/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup>
import { useI18n } from 'vue-i18n'
import HelpArticle from '@/components/helpcenter/HelpArticle.vue'
import HelpSection from '@/components/helpcenter/HelpSection.vue'
import BulletList from '@/components/typography/BulletList.vue'
import HelpTip from '@/components/helpcenter/HelpTip.vue'
import NeutralContainer from '@/components/container/NeutralContainer.vue'
import SectionHeader from '@/components/typography/SectionHeader.vue'
import SubHeader from '@/components/typography/SubHeader.vue'
import PrimaryButton from '@/components/button/PrimaryButton.vue'
import SecondaryButton from '@/components/button/SecondaryButton.vue'
import DeleteButton from '@/components/button/DeleteButton.vue'
import SuccessBadge from '@/components/badge/SuccessBadge.vue'
import SecondaryBadge from '@/components/badge/SecondaryBadge.vue'
import PrimaryBadge from '@/components/badge/PrimaryBadge.vue'
import InfoBadge from '@/components/badge/InfoBadge.vue'
import ErrorBadge from '@/components/badge/ErrorBadge.vue'
import TextInput from '@/components/input/text/TextInput.vue'
import TextAreaInput from '@/components/input/text/TextAreaInput.vue'
import SelectInput from '@/components/input/select/SelectInput.vue'
import ToggleInput from '@/components/input/toggle/ToggleInput.vue'
import FieldLabel from '@/components/typography/FieldLabel.vue'
import MutedText from '@/components/typography/MutedText.vue'
import CodeSnippet from '@/components/display/CodeSnippet.vue'

const { t } = useI18n()

/** Two fields of a list as their cards show them: a required number, and a choice with its answers. */
const sampleFields = [
  {name: t('helpCenter.sample.members.age'), type: 'NUMBER', required: true, options: ''},
  {
    name: t('helpCenter.sample.members.experience'),
    type: 'CHOICE',
    required: false,
    options: t('helpCenter.sample.members.experienceOptions'),
  },
]
</script>

<template>
  <HelpArticle :title="t('helpCenter.waitingList.title')" :subtitle="t('helpCenter.waitingList.subtitle')">
    <HelpSection :title="t('helpCenter.waitingList.whatIs')">
      <p>{{ t('helpCenter.waitingList.whatIsText') }}</p>
    </HelpSection>

    <HelpSection :title="t('helpCenter.waitingList.badgeTitle')">
      <p>{{ t('helpCenter.waitingList.badgeText') }}</p>
    </HelpSection>

    <HelpSection :title="t('helpCenter.waitingList.howTo')">
      <p>{{ t('helpCenter.waitingList.step1') }}</p>
      <p>{{ t('helpCenter.waitingList.step2') }}</p>
      <p>{{ t('helpCenter.waitingList.step3') }}</p>
      <p>{{ t('helpCenter.waitingList.step4') }}</p>
    </HelpSection>

    <HelpSection :title="t('helpCenter.waitingList.overviewExampleTitle')">
      <NeutralContainer class="space-y-3">
        <SectionHeader>{{ t('waitingList.title') }}</SectionHeader>
        <NeutralContainer class="space-y-2">
          <div class="flex items-center justify-between">
            <span class="font-medium">{{ t('helpCenter.sample.members.waitingList') }}</span>
            <SecondaryBadge>3 {{ t('waitingList.entries') }}</SecondaryBadge>
          </div>
          <p class="text-sm text-(--text-muted)">{{ t('helpCenter.waitingList.exampleDesc') }}</p>
        </NeutralContainer>
        <PrimaryButton>{{ t('waitingList.createList') }}</PrimaryButton>
      </NeutralContainer>
    </HelpSection>

    <HelpSection :title="t('helpCenter.waitingList.entriesTitle')">
      <p>{{ t('helpCenter.waitingList.entriesText') }}</p>
    </HelpSection>

    <HelpSection :title="t('helpCenter.waitingList.agesTitle')">
      <p>{{ t('helpCenter.waitingList.agesText') }}</p>
      <BulletList>
        <li>{{ t('helpCenter.waitingList.agesField') }}</li>
        <li>{{ t('helpCenter.waitingList.agesRegister') }}</li>
        <li>{{ t('helpCenter.waitingList.agesJoin') }}</li>
      </BulletList>
      <p class="mt-2 text-sm">{{ t('helpCenter.waitingList.agesConvert') }}</p>
    </HelpSection>

    <HelpSection :title="t('helpCenter.waitingList.statusTitle')">
      <NeutralContainer class="space-y-2">
        <div class="flex items-center gap-3 flex-wrap">
          <SecondaryBadge>{{ t('waitingList.status_WAITING') }}</SecondaryBadge>
          <InfoBadge>{{ t('waitingList.status_INVITED') }}</InfoBadge>
          <PrimaryBadge>{{ t('waitingList.status_TESTING') }}</PrimaryBadge>
          <SuccessBadge>{{ t('waitingList.status_JOINED') }}</SuccessBadge>
          <ErrorBadge>{{ t('waitingList.status_WITHDRAWN') }}</ErrorBadge>
        </div>
        <p class="text-sm text-(--text-muted)">{{ t('helpCenter.waitingList.statusFlowText') }}</p>
        <p class="text-sm text-(--text-muted)">{{ t('helpCenter.waitingList.statusAccountText') }}</p>
        <p class="text-sm text-(--text-muted)">{{ t('helpCenter.waitingList.trialGuardiansText') }}</p>
      </NeutralContainer>
    </HelpSection>

    <HelpSection :title="t('helpCenter.waitingList.invitationTitle')">
      <p>{{ t('helpCenter.waitingList.invitationText') }}</p>
      <ul class="list-disc list-inside mt-2 space-y-1">
        <li>{{ t('helpCenter.waitingList.invitationComing') }}</li>
        <li>{{ t('helpCenter.waitingList.invitationDate') }}</li>
        <li>{{ t('helpCenter.waitingList.invitationNo') }}</li>
      </ul>
      <p class="mt-2 text-sm">{{ t('helpCenter.waitingList.invitationStays') }}</p>
      <p class="mt-2 text-sm">{{ t('helpCenter.waitingList.invitationReminder') }}</p>
      <p class="mt-2 text-sm">{{ t('helpCenter.waitingList.invitationDatesGone') }}</p>
    </HelpSection>

    <HelpSection :title="t('helpCenter.waitingList.messagesTitle')">
      <p>{{ t('helpCenter.waitingList.messagesText') }}</p>
      <ul class="list-disc list-inside mt-2 space-y-1">
        <li>{{ t('helpCenter.waitingList.messagesOtherDates') }}</li>
        <li>{{ t('helpCenter.waitingList.messagesTrial') }}</li>
        <li>{{ t('helpCenter.waitingList.messagesWithdraw') }}</li>
      </ul>
      <p class="mt-2 text-sm">{{ t('helpCenter.waitingList.messagesNoMail') }}</p>
    </HelpSection>

    <HelpSection :title="t('helpCenter.waitingList.createEntryTitle')">
      <p>{{ t('helpCenter.waitingList.createEntryText') }}</p>
      <NeutralContainer class="space-y-4 mt-2">
        <div class="grid gap-4 sm:grid-cols-2">
          <div class="space-y-1">
            <FieldLabel>{{ t('waitingList.firstname') }} <span class="text-error">*</span></FieldLabel>
            <TextInput :model-value="''" :placeholder="t('waitingList.firstnamePlaceholder')"/>
          </div>
          <div class="space-y-1">
            <FieldLabel>{{ t('waitingList.lastname') }}</FieldLabel>
            <TextInput :model-value="''" :placeholder="t('waitingList.lastnamePlaceholder')"/>
          </div>
        </div>
        <div class="space-y-2">
          <FieldLabel>{{ t('waitingList.guardians') }} <span class="text-error">*</span></FieldLabel>
          <NeutralContainer class="space-y-2">
            <span class="text-sm font-medium">{{ t('waitingList.guardian') }} 1</span>
            <div class="grid gap-2 sm:grid-cols-3">
              <TextInput :model-value="''" :placeholder="t('waitingList.guardianNamePlaceholder')"/>
              <TextInput :model-value="''" :placeholder="t('waitingList.guardianEmailPlaceholder')"/>
              <TextInput :model-value="''" :placeholder="t('waitingList.guardianPhonePlaceholder')"/>
            </div>
          </NeutralContainer>
        </div>
        <div class="space-y-1">
          <FieldLabel>{{ t('waitingList.notes') }}</FieldLabel>
          <TextAreaInput :model-value="''" :placeholder="t('waitingList.notesPlaceholder')"/>
        </div>
      </NeutralContainer>
    </HelpSection>

    <HelpSection :title="t('helpCenter.waitingList.entryDetailTitle')">
      <p>{{ t('helpCenter.waitingList.entryDetailText') }}</p>
      <NeutralContainer class="space-y-3 mt-2">
        <div class="flex items-center gap-2">
          <SubHeader>{{ t('helpCenter.sample.people.maxMueller') }}</SubHeader>
          <SecondaryBadge>{{ t('waitingList.status_WAITING') }}</SecondaryBadge>
        </div>
        <div class="text-sm text-(--text-muted) flex flex-wrap gap-4">
          <span>{{ t('waitingList.score') }}: <span class="font-mono font-medium">9.6</span></span>
          <span>{{ t('waitingList.createdAt') }}: 01.03.2026, 10:00</span>
        </div>
      </NeutralContainer>
    </HelpSection>

    <HelpSection :title="t('helpCenter.waitingList.fieldEditorTitle')">
      <p>{{ t('helpCenter.waitingList.fieldEditorText') }}</p>
      <NeutralContainer class="space-y-3 mt-2">
        <div class="flex items-center justify-between">
          <SubHeader>{{ t('waitingList.fields') }}</SubHeader>
          <SecondaryButton :icon="['fas', 'plus']" disabled>{{ t('waitingList.addField') }}</SecondaryButton>
        </div>
        <div class="space-y-2">
          <div v-for="sample in sampleFields" :key="sample.name" class="rounded border border-(--border) p-3 space-y-3">
            <div class="grid grid-cols-1 sm:grid-cols-[1fr_auto_auto] gap-2 items-end">
              <div class="space-y-1">
                <FieldLabel>{{ t('waitingList.fieldName') }}</FieldLabel>
                <TextInput :model-value="sample.name" disabled/>
              </div>
              <div class="space-y-1 sm:w-56">
                <FieldLabel>{{ t('fieldTypes.type') }}</FieldLabel>
                <SelectInput :model-value="sample.type" disabled>
                  <option :value="sample.type">{{ t(`fieldTypes.label.${sample.type}`) }}</option>
                </SelectInput>
              </div>
              <DeleteButton class="justify-self-end" disabled/>
            </div>
            <MutedText v-if="sample.options" tag="p" size="sm">
              {{ t('questionSettings.options') }}: {{ sample.options }}
            </MutedText>
            <div class="flex items-center gap-2 text-sm">
              <ToggleInput :model-value="sample.required" disabled/>
              <span>{{ t('questionSettings.required') }}</span>
            </div>
          </div>
        </div>
        <PrimaryButton disabled>{{ t('waitingList.saveFields') }}</PrimaryButton>
      </NeutralContainer>
    </HelpSection>

    <HelpSection :title="t('helpCenter.waitingList.invites')">
      <p>{{ t('helpCenter.waitingList.invitesText') }}</p>
    </HelpSection>

    <HelpSection :title="t('helpCenter.waitingList.scoring')">
      <p>{{ t('helpCenter.waitingList.scoringText') }}</p>
    </HelpSection>

    <HelpSection :title="t('helpCenter.waitingList.formulaSyntax')">
      <NeutralContainer class="space-y-4">
        <div class="space-y-3 text-sm">
          <div>
            <span class="font-medium">{{ t('helpCenter.waitingList.fieldRef') }}</span>
            <p class="text-(--text-muted)">{{ t('helpCenter.waitingList.fieldRefText') }}</p>
            <CodeSnippet block class="mt-1">{{ t('helpCenter.sample.members.ageReference') }}</CodeSnippet>
          </div>

          <div>
            <span class="font-medium">{{ t('helpCenter.waitingList.examples') }}</span>
            <div class="mt-1 space-y-2">
              <div>
                <CodeSnippet block>{{ t('helpCenter.sample.members.ageDoubled') }}</CodeSnippet>
                <MutedText tag="p" class="mt-1">{{ t('helpCenter.waitingList.example1') }}</MutedText>
              </div>
              <div>
                <CodeSnippet block>{{ t('helpCenter.sample.members.ageConditional') }}</CodeSnippet>
                <MutedText tag="p" class="mt-1">{{ t('helpCenter.waitingList.example3') }}</MutedText>
              </div>
            </div>
          </div>

          <div>
            <span class="font-medium">{{ t('helpCenter.waitingList.compare') }}</span>
            <p class="text-(--text-muted)">{{ t('helpCenter.waitingList.compareText') }}</p>
            <CodeSnippet block class="mt-1">{{ t('helpCenter.sample.members.textCompare') }}</CodeSnippet>
          </div>

          <div>
            <span class="font-medium">{{ t('helpCenter.waitingList.generatedFields') }}</span>
            <p class="text-(--text-muted)">{{ t('helpCenter.waitingList.generatedFieldsText') }}</p>
            <div class="mt-1 space-y-1 text-xs">
              <div class="flex items-center gap-2">
                <CodeSnippet>{{ t('helpCenter.sample.members.waitDaysField') }}</CodeSnippet>
                <span class="text-(--text-muted)">{{ t('helpCenter.waitingList.waitDays') }}</span>
              </div>
              <div class="flex items-center gap-2">
                <CodeSnippet>{{ t('helpCenter.sample.members.birthdayAgeField') }}</CodeSnippet>
                <span class="text-(--text-muted)">{{ t('helpCenter.waitingList.ageField') }}</span>
              </div>
            </div>
          </div>
        </div>
      </NeutralContainer>
    </HelpSection>

    <HelpSection :title="t('helpCenter.waitingList.confirmation')">
      <p>{{ t('helpCenter.waitingList.confirmationText') }}</p>
    </HelpSection>

    <HelpSection :title="t('helpCenter.waitingList.noMailTitle')">
      <p>{{ t('helpCenter.waitingList.noMailText') }}</p>
      <BulletList>
        <li>{{ t('helpCenter.waitingList.noMailRegistration') }}</li>
        <li>{{ t('helpCenter.waitingList.noMailInvitation') }}</li>
        <li>{{ t('helpCenter.waitingList.noMailConfirmation') }}</li>
      </BulletList>
      <p class="mt-2 text-sm">{{ t('helpCenter.waitingList.noMailWhere') }}</p>
    </HelpSection>

    <HelpSection :title="t('helpCenter.waitingList.groupsTitle')">
      <p>{{ t('helpCenter.waitingList.groupsText') }}</p>
      <p>{{ t('helpCenter.waitingList.groupsRuleText') }}</p>
    </HelpSection>

    <HelpTip>{{ t('helpCenter.waitingList.tip') }}</HelpTip>
  </HelpArticle>
</template>
