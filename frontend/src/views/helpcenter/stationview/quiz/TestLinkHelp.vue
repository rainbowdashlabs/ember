/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup>
import {useI18n} from 'vue-i18n'
import HelpArticle from '@/components/helpcenter/HelpArticle.vue'
import HelpSection from '@/components/helpcenter/HelpSection.vue'
import BulletList from '@/components/typography/BulletList.vue'

/** The page that shows a test's link and QR code on its own, for a projector while the test runs. */
const {t} = useI18n()
</script>

<template>
  <HelpArticle :title="t('helpCenter.quizTestLink.title')" :subtitle="t('helpCenter.quizTestLink.subtitle')">
    <HelpSection :title="t('helpCenter.quizTestLink.whatTitle')">
      <p>{{ t('helpCenter.quizTestLink.whatText') }}</p>
      <BulletList class="mt-2">
        <li>{{ t('helpCenter.quizTestLink.openStep') }}</li>
        <li>{{ t('helpCenter.quizTestLink.showStep') }}</li>
        <li>{{ t('helpCenter.quizTestLink.manageStep') }}</li>
      </BulletList>
    </HelpSection>
  </HelpArticle>
</template>
