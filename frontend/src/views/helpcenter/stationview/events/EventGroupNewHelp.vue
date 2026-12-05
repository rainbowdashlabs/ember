/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup>
import HelpWizardTip from '@/components/helpcenter/HelpWizardTip.vue'
import {computed} from 'vue'
import {useI18n} from 'vue-i18n'
import HelpArticle from '@/components/helpcenter/HelpArticle.vue'
import HelpSection from '@/components/helpcenter/HelpSection.vue'
import HelpTip from '@/components/helpcenter/HelpTip.vue'
import NeutralContainer from '@/components/container/NeutralContainer.vue'
import FieldLabel from '@/components/typography/FieldLabel.vue'
import MutedText from '@/components/typography/MutedText.vue'
import TextInput from '@/components/input/text/TextInput.vue'
import NumberInput from '@/components/input/number/NumberInput.vue'
import EventGroupTemplateStart from '@/views/stationview/events/eventgroupeditview/EventGroupTemplateStart.vue'
import type {EventTemplate} from '@/api/generated/schema'

const {t} = useI18n()

const templates = computed(() => [{id: 1, name: t('helpCenter.eventGroupNew.exampleTemplate')}] as EventTemplate[])
</script>

<template>
  <HelpArticle :title="t('helpCenter.eventGroupNew.title')" :subtitle="t('helpCenter.eventGroupNew.subtitle')">
    <HelpWizardTip wizard-help="help-event-group-wizard"/>
    <HelpSection :title="t('helpCenter.eventGroupNew.whatIs')">
      <p>{{ t('helpCenter.eventGroupNew.whatIsText') }}</p>
    </HelpSection>
    <HelpSection :title="t('helpCenter.eventGroupNew.howTo')">
      <p>{{ t('helpCenter.eventGroupNew.step1') }}</p>
      <p>{{ t('helpCenter.eventGroupNew.step2') }}</p>
      <NeutralContainer class="space-y-2">
        <FieldLabel>{{ t('eventGroups.name') }}</FieldLabel>
        <TextInput :model-value="t('helpCenter.eventGroups.exampleName')"/>
        <MutedText tag="p" size="sm">{{ t('eventGroups.setsHint') }}</MutedText>
        <div class="flex items-center gap-2">
          <TextInput :model-value="t('eventGroups.defaultSet')" class="flex-1"/>
          <NumberInput :model-value="1" class="w-24"/>
        </div>
      </NeutralContainer>
      <p>{{ t('helpCenter.eventGroupNew.step3') }}</p>
    </HelpSection>
    <HelpSection :title="t('helpCenter.eventGroupNew.templateTitle')">
      <p>{{ t('helpCenter.eventGroupNew.templateText') }}</p>
      <EventGroupTemplateStart :templates="templates" :left-out="[t('helpCenter.eventGroupNew.exampleLeftOut')]" :present="[]" :files="[]"/>
    </HelpSection>
    <HelpTip>{{ t('helpCenter.eventGroupNew.tip') }}</HelpTip>
  </HelpArticle>
</template>
