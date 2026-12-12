/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup>
import {useI18n} from 'vue-i18n'
import HelpArticle from '@/components/helpcenter/HelpArticle.vue'
import HelpSection from '@/components/helpcenter/HelpSection.vue'
import HelpTip from '@/components/helpcenter/HelpTip.vue'
import NeutralContainer from '@/components/container/NeutralContainer.vue'
import PrimaryButton from '@/components/button/PrimaryButton.vue'
import SecondaryButton from '@/components/button/SecondaryButton.vue'
import ButtonRow from '@/components/button/ButtonRow.vue'
import SubHeader from '@/components/typography/SubHeader.vue'
import SectionHeader from '@/components/typography/SectionHeader.vue'
import FieldLabel from '@/components/typography/FieldLabel.vue'
import GroupSharePickerHelp from '@/views/helpcenter/stationview/federationgroupshelp/GroupSharePickerHelp.vue'
import FederationPanel from '@/views/stationview/news/editview/FederationPanel.vue'
import {provideSampleGroups, SAMPLE_GROUP_UID, samplePartners} from '@/views/helpcenter/stationview/federationGroupSamples'

const {t} = useI18n()
const samplePartnerList = samplePartners(t)
provideSampleGroups(t)
</script>

<template>
  <HelpArticle :title="t('helpCenter.newsEdit.title')" :subtitle="t('helpCenter.newsEdit.subtitle')">
    <HelpSection :title="t('helpCenter.newsEdit.whatShown')">
      <p>{{ t('helpCenter.newsEdit.whatShownText') }}</p>
    </HelpSection>

    <HelpSection :title="t('helpCenter.newsEdit.titleField')">
      <p>{{ t('helpCenter.newsEdit.titleFieldText') }}</p>
    </HelpSection>

    <HelpSection :title="t('helpCenter.newsEdit.fromEventTitle')">
      <p>{{ t('helpCenter.newsEdit.fromEventText') }}</p>
      <p>{{ t('helpCenter.newsEdit.fromEventWideningText') }}</p>
    </HelpSection>

    <HelpSection :title="t('helpCenter.newsEdit.eventBlockTitle')">
      <p>{{ t('helpCenter.newsEdit.eventBlockText') }}</p>
    </HelpSection>

    <HelpSection :title="t('stationPages.editor.chooseNewsTeaser')">
      <p>{{ t('helpCenter.pages.contentTypeNewsTeaser') }}</p>
    </HelpSection>

    <HelpSection :title="t('helpCenter.newsEdit.contentTitle')">
      <p>{{ t('helpCenter.newsEdit.contentText') }}</p>
      <p>{{ t('helpCenter.newsEdit.markdownEditorText') }}</p>
    </HelpSection>

    <NeutralContainer class="space-y-4">
      <div class="space-y-1">
        <FieldLabel>{{ t('news.titleField') }}</FieldLabel>
        <div class="rounded-lg border border-bg-light-accent dark:border-bg-dark-accent px-3 py-2 text-sm">
          {{ t('helpCenter.sample.news.title') }}
        </div>
      </div>
      <div class="space-y-1">
        <div class="flex items-center justify-between">
          <FieldLabel>{{ t('news.content') }}</FieldLabel>
          <SecondaryButton>
            {{ t('news.showPreview') }}
          </SecondaryButton>
        </div>
        <div class="rounded-lg border border-bg-light-accent dark:border-bg-dark-accent px-3 py-2 text-sm min-h-[120px]">
          {{ t('helpCenter.sample.news.markdown') }}
        </div>
        <p class="text-xs text-(--text-muted)">{{ t('news.markdownHint') }}</p>
      </div>
    </NeutralContainer>

    <HelpSection :title="t('helpCenter.newsEdit.previewTitle')">
      <p>{{ t('helpCenter.newsEdit.previewText') }}</p>
    </HelpSection>

    <NeutralContainer class="space-y-2">
      <SubHeader>{{ t('news.preview') }}</SubHeader>
      <NeutralContainer class="prose prose-sm dark:prose-invert max-w-none">
        <p>{{ t('helpCenter.sample.news.lead') }} <strong>{{ t('helpCenter.sample.news.plan') }}</strong>{{ t('helpCenter.sample.news.check') }}</p>
        <SectionHeader>{{ t('helpCenter.sample.news.changes') }}</SectionHeader>
        <ul>
          <li>{{ t('helpCenter.sample.news.tuesday') }}</li>
          <li>{{ t('helpCenter.sample.news.friday') }}</li>
        </ul>
      </NeutralContainer>
    </NeutralContainer>

    <HelpSection :title="t('helpCenter.newsEdit.visibilityTitle')">
      <p>{{ t('helpCenter.newsEdit.visibilityText') }}</p>
      <p>{{ t('helpCenter.newsEdit.tagRestrictionsText') }}</p>
    </HelpSection>

    <NeutralContainer class="space-y-3">
      <SubHeader>{{ t('news.restrictToGroups') }}</SubHeader>
      <p class="text-xs text-(--text-muted)">{{ t('news.restrictHint') }}</p>
      <div class="flex flex-wrap gap-2">
        <span class="rounded-lg px-3 py-1.5 text-xs font-medium border border-primary bg-primary/10 text-primary ring-1 ring-primary/30">
          {{ t('helpCenter.sample.groups.supervisors') }}
        </span>
        <span class="rounded-lg px-3 py-1.5 text-xs font-medium border border-bg-light-accent dark:border-bg-dark-accent text-(--text-muted)">
          {{ t('helpCenter.sample.groups.beginners') }}
        </span>
        <span class="rounded-lg px-3 py-1.5 text-xs font-medium border border-bg-light-accent dark:border-bg-dark-accent text-(--text-muted)">
          {{ t('helpCenter.sample.groups.advanced') }}
        </span>
      </div>
    </NeutralContainer>

    <HelpSection :title="t('helpCenter.newsEdit.blocksTitle')">
      <p>{{ t('helpCenter.newsEdit.blocksText') }}</p>
      <p>{{ t('helpCenter.newsEdit.blocksOneWayText') }}</p>
    </HelpSection>

    <HelpSection :title="t('helpCenter.newsEdit.attachmentsTitle')">
      <p>{{ t('helpCenter.newsEdit.attachmentsText') }}</p>
      <p>{{ t('helpCenter.newsEdit.attachmentsTravelText') }}</p>
    </HelpSection>

    <NeutralContainer class="space-y-3">
      <SubHeader>{{ t('news.attachments') }}</SubHeader>
      <p class="text-xs text-(--text-muted)">{{ t('news.attachmentsHint') }}</p>
      <div class="flex items-center gap-2 rounded-lg border border-bg-light-accent dark:border-bg-dark-accent p-2">
        <font-awesome-icon :icon="['fas', 'paperclip']" class="w-3.5 h-3.5 text-(--text-muted)"/>
        <div class="flex-1 min-w-0">
          <p class="text-sm truncate">{{ t('helpCenter.sample.news.attachmentName') }}</p>
          <p class="text-xs text-(--text-muted)">248 KB</p>
        </div>
        <div class="rounded-lg border border-bg-light-accent dark:border-bg-dark-accent px-3 py-1.5 text-xs text-(--text-muted)">
          {{ t('helpCenter.sample.news.attachmentLabel') }}
        </div>
      </div>
    </NeutralContainer>

    <HelpSection :title="t('helpCenter.newsEdit.federationTitle')">
      <p>{{ t('helpCenter.newsEdit.federationText') }}</p>
    </HelpSection>

    <GroupSharePickerHelp>
      <FederationPanel
          :shared="true"
          scope="SPECIFIC"
          :partner-ids="[]"
          :group-uids="[SAMPLE_GROUP_UID]"
          visibility-role="MEMBER"
          :partners="samplePartnerList"
          can-federate
      />
    </GroupSharePickerHelp>

    <ButtonRow pair align="end">
      <SecondaryButton>{{ t('common.cancel') }}</SecondaryButton>
      <PrimaryButton>{{ t('common.save') }}</PrimaryButton>
    </ButtonRow>

    <HelpTip>{{ t('helpCenter.newsEdit.tip') }}</HelpTip>
  </HelpArticle>
</template>
