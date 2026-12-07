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

/**
 * The page that sets what a new letter template starts with, explained. The station's wording is the default;
 * the association's article asks for its own sentence on whose templates start with it.
 */
withDefaults(defineProps<{
  /** Whether the article is the association's. */
  association?: boolean
}>(), {association: false})

const {t} = useI18n()
</script>

<template>
  <HelpArticle :title="t('helpCenter.letterPageDefaults.title')" :subtitle="t('helpCenter.letterPageDefaults.subtitle')">
    <HelpSection :title="t('helpCenter.letterPageDefaults.whatIs')">
      <p>{{ association ? t('helpCenter.letterPageDefaults.whatIsAssociation') : t('helpCenter.letterPageDefaults.whatIsText') }}</p>
    </HelpSection>

    <HelpSection :title="t('helpCenter.letterPageDefaults.settingsTitle')">
      <p>{{ t('helpCenter.letterPageDefaults.settingsText') }}</p>
      <p>{{ t('helpCenter.letterPageDefaults.fontsText') }}</p>
    </HelpSection>

    <HelpSection :title="t('helpCenter.letterPageDefaults.reachTitle')">
      <p>{{ t('helpCenter.letterPageDefaults.reachText') }}</p>
    </HelpSection>

    <HelpTip>{{ t('helpCenter.letterPageDefaults.tip') }}</HelpTip>
  </HelpArticle>
</template>
