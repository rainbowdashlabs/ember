/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup>
import {ref} from 'vue'
import {useI18n} from 'vue-i18n'
import HelpArticle from '@/components/helpcenter/HelpArticle.vue'
import HelpSection from '@/components/helpcenter/HelpSection.vue'
import HelpTip from '@/components/helpcenter/HelpTip.vue'
import TabBar from '@/components/navigation/TabBar.vue'
import NeutralContainer from '@/components/container/NeutralContainer.vue'
import FieldLabel from '@/components/typography/FieldLabel.vue'
import QuestionValueDisplay from '@/components/display/QuestionValueDisplay.vue'
import FieldsPanel from '@/views/stationview/manage/membersconfig/FieldsPanel.vue'
import AudiencesPanel from '@/views/stationview/manage/membersconfig/AudiencesPanel.vue'
import TemplateButtons from '@/views/stationview/manage/membersconfig/TemplateButtons.vue'
import FieldSetsPanel from '@/views/stationview/manage/membersconfig/FieldSetsPanel.vue'
import ExpiryDateFields from '@/views/stationview/manage/membersconfig/fieldmodal/ExpiryDateFields.vue'
import SuggestionSettings from '@/views/stationview/manage/membersconfig/fieldmodal/SuggestionSettings.vue'
import {STATION_ROLES} from '@/composables/useFieldsConfig'
import {FieldCareAccess, FieldType} from '@/api/generated/schema'
import {expirySettingsOf, type ExpirySettings} from '@/util/expiry'
import LabelledField from '@/components/input/LabelledField.vue'
import SelectInput from '@/components/input/select/SelectInput.vue'
import MultiSelectDropdown from '@/components/input/select/MultiSelectDropdown.vue'
import IconButton from '@/components/button/IconButton.vue'
import Alert from '@/components/feedback/Alert.vue'
import SecondaryButton from '@/components/button/SecondaryButton.vue'
import {DEMO_AUDIENCE_COUNT, DEMO_FIELDS, DEMO_SETS, demoAudiences, demoExpiryDates} from './fixtures'

const {t} = useI18n()

const demoSuggestable = ref(true)
const demoDocumentRequired = ref(true)
const demoDocumentHint = ref(t('helpCenter.membersConfig.suggestionsHintSample'))

const activeTab = ref('MEMBER')
const tabs = STATION_ROLES.map(role => ({key: role, label: t(`membersConfig.roles.${role}`)}))

const selectedField = DEMO_FIELDS[1] ?? null
const audiences = demoAudiences(t)
const unaskedRoles = STATION_ROLES.filter(role => !audiences.some(audience => audience.target.role === role))
const noneChecked = new Set<number>()
const expirySettings = ref<ExpirySettings>(expirySettingsOf({warnFromDays: 90, reminderDays: [90, 30]}))
const expiryDates = demoExpiryDates()
/** Two groups looking after the Juleica date: one writing it, one only reading it and not yet allowed to list members. */
const caretakerRows = [
  {group: t('helpCenter.membersConfig.caretakersGroupA'), access: FieldCareAccess.EDIT, unlisted: false},
  {group: t('helpCenter.membersConfig.caretakersGroupB'), access: FieldCareAccess.READ, unlisted: true},
]
const caretakerGroups = caretakerRows.map(row => row.group)
const caretakerOptions = caretakerGroups.map(group => ({value: group, label: group}))
</script>

<template>
  <HelpArticle :title="t('helpCenter.membersConfig.title')" :subtitle="t('helpCenter.membersConfig.subtitle')">
    <HelpSection :title="t('helpCenter.membersConfig.whatIs')">
      <p>{{ t('helpCenter.membersConfig.whatIsText') }}</p>
      <p>{{ t('helpCenter.membersConfig.whatIsText2') }}</p>
    </HelpSection>

    <HelpSection :title="t('helpCenter.membersConfig.byRoleTitle')">
      <p>{{ t('helpCenter.membersConfig.byRoleText') }}</p>
      <p>{{ t('helpCenter.membersConfig.roleTrial') }}</p>
      <p>{{ t('helpCenter.membersConfig.roleMember') }}</p>
      <p>{{ t('helpCenter.membersConfig.roleGuardian') }}</p>
      <p>{{ t('helpCenter.membersConfig.roleTeam') }}</p>
      <p>{{ t('helpCenter.membersConfig.roleStationManager') }}</p>
      <p>{{ t('helpCenter.membersConfig.roleGroup') }}</p>
    </HelpSection>

    <div class="grid gap-6 lg:grid-cols-2 items-start">
      <FieldsPanel :fields="DEMO_FIELDS" :selected-id="selectedField?.id ?? null" :audience-count="DEMO_AUDIENCE_COUNT"
                   :checked-ids="noneChecked" :roles="STATION_ROLES" :groups="[]" :sets="DEMO_SETS"/>
      <AudiencesPanel :field="selectedField" :audiences="audiences" :unasked-roles="unaskedRoles" :unasked-groups="[]"/>
    </div>

    <HelpSection :title="t('helpCenter.membersConfig.audiencesTitle')">
      <p>{{ t('helpCenter.membersConfig.audiencesText') }}</p>
    </HelpSection>

    <HelpSection :title="t('helpCenter.membersConfig.nobodyTitle')">
      <p>{{ t('helpCenter.membersConfig.nobodyText') }}</p>
    </HelpSection>

    <TabBar v-model="activeTab" :tabs="tabs"/>

    <HelpSection :title="t('helpCenter.membersConfig.templatesTitle')">
      <p>{{ t('helpCenter.membersConfig.templatesText') }}</p>
    </HelpSection>

    <NeutralContainer class="space-y-3">
      <FieldLabel hint>{{ t('membersConfig.templates') }}</FieldLabel>
      <TemplateButtons/>
    </NeutralContainer>

    <HelpSection :title="t('helpCenter.membersConfig.optionsTitle')">
      <p>{{ t('helpCenter.membersConfig.optRequired') }}</p>
      <p>{{ t('helpCenter.membersConfig.optReadonly') }}</p>
      <p>{{ t('helpCenter.membersConfig.optNotify') }}</p>
      <p>{{ t('helpCenter.membersConfig.optOverview') }}</p>
      <p>{{ t('helpCenter.membersConfig.optKeep') }}</p>
    </HelpSection>

    <HelpSection :title="t('helpCenter.membersConfig.typesTitle')">
      <p>{{ t('helpCenter.membersConfig.typeText') }}</p>
      <p>{{ t('helpCenter.membersConfig.typeNumber') }}</p>
      <p>{{ t('helpCenter.membersConfig.typeDate') }}</p>
      <p>{{ t('helpCenter.membersConfig.typeBirthDate') }}</p>
      <p>{{ t('helpCenter.membersConfig.typeExpiryDate') }}</p>
      <p>{{ t('helpCenter.membersConfig.typeBoolean') }}</p>
      <p>{{ t('helpCenter.membersConfig.typeEnum') }}</p>
      <p>{{ t('helpCenter.membersConfig.typeGender') }}</p>
      <p>{{ t('helpCenter.membersConfig.typeAge') }}</p>
      <p>{{ t('helpCenter.membersConfig.typeSection') }}</p>
    </HelpSection>

    <HelpSection :title="t('helpCenter.membersConfig.expiryTitle')">
      <p>{{ t('helpCenter.membersConfig.expiryStates') }}</p>
      <p>{{ t('helpCenter.membersConfig.expiryReminders') }}</p>
      <p>{{ t('helpCenter.membersConfig.expiryRecipients') }}</p>
      <p>{{ t('helpCenter.membersConfig.expiryFilter') }}</p>
    </HelpSection>

    <HelpSection :title="t('helpCenter.membersConfig.setsTitle')">
      <p>{{ t('helpCenter.membersConfig.setsText') }}</p>
      <p>{{ t('helpCenter.membersConfig.setsTogether') }}</p>
      <p>{{ t('helpCenter.membersConfig.setsHeading') }}</p>
    </HelpSection>

    <FieldSetsPanel :sets="DEMO_SETS" :fields="DEMO_FIELDS"/>

    <HelpSection :title="t('helpCenter.membersConfig.shownIfTitle')">
      <p>{{ t('helpCenter.membersConfig.shownIfText') }}</p>
      <p>{{ t('helpCenter.membersConfig.shownIfScope') }}</p>
      <p>{{ t('helpCenter.membersConfig.shownIfRules') }}</p>
    </HelpSection>

    <HelpSection :title="t('helpCenter.membersConfig.suggestionsTitle')">
      <p>{{ t('helpCenter.membersConfig.suggestionsText') }}</p>
      <p>{{ t('helpCenter.membersConfig.suggestionsDocument') }}</p>
      <NeutralContainer>
        <SuggestionSettings v-model:suggestable="demoSuggestable" v-model:document-required="demoDocumentRequired"
                            v-model:document-hint="demoDocumentHint"/>
      </NeutralContainer>
    </HelpSection>

    <HelpSection :title="t('helpCenter.membersConfig.caretakersTitle')">
      <p>{{ t('helpCenter.membersConfig.caretakersText') }}</p>
      <p>{{ t('helpCenter.membersConfig.caretakersPrivacy') }}</p>
      <p>{{ t('helpCenter.membersConfig.caretakersLimit') }}</p>
      <NeutralContainer>
        <LabelledField :label="t('membersConfig.caretakers.label')" :help="t('membersConfig.caretakers.hint')"
                       help-as-hint>
          <div class="space-y-2">
            <div v-for="row in caretakerRows" :key="row.group" class="space-y-1">
              <div class="flex items-center gap-2">
                <span class="min-w-0 flex-1 truncate">{{ row.group }}</span>
                <SelectInput :model-value="row.access"
                             :aria-label="t('membersConfig.caretakers.accessOf', {group: row.group})">
                  <option :value="FieldCareAccess.READ">{{ t('membersConfig.caretakers.read') }}</option>
                  <option :value="FieldCareAccess.EDIT">{{ t('membersConfig.caretakers.edit') }}</option>
                </SelectInput>
                <IconButton :icon="['fas', 'trash']" :label="t('membersConfig.caretakers.remove', {group: row.group})"/>
              </div>
              <Alert v-if="row.unlisted" variant="info">
                <div class="space-y-2">
                  <p>{{ t('membersConfig.caretakers.unlisted') }}</p>
                  <SecondaryButton :icon="['fas', 'plus']">{{ t('membersConfig.caretakers.grantList') }}</SecondaryButton>
                </div>
              </Alert>
            </div>
            <MultiSelectDropdown :model-value="caretakerGroups" :options="caretakerOptions"
                                 :placeholder="t('membersConfig.caretakers.choose')"/>
          </div>
        </LabelledField>
      </NeutralContainer>
    </HelpSection>

    <NeutralContainer class="space-y-4">
      <ExpiryDateFields v-model="expirySettings" caretakers/>
      <div class="space-y-1">
        <FieldLabel>{{ t('fieldTypes.label.EXPIRY_DATE') }}</FieldLabel>
        <p v-for="date in expiryDates" :key="date" class="text-sm">
          <QuestionValueDisplay :value="date" :field-type="FieldType.EXPIRY_DATE" :config="{warnFromDays: 90}"/>
        </p>
      </div>
    </NeutralContainer>

    <HelpSection :title="t('helpCenter.membersConfig.layoutTitle')">
      <p>{{ t('helpCenter.membersConfig.layoutText') }}</p>
      <p>{{ t('helpCenter.membersConfig.layoutPreview') }}</p>
    </HelpSection>

    <HelpTip>{{ t('helpCenter.membersConfig.tip') }}</HelpTip>
  </HelpArticle>
</template>
