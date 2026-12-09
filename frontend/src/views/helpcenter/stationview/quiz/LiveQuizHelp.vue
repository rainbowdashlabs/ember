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
import BulletList from '@/components/typography/BulletList.vue'

/** The live quiz on the projector: starting it from a catalog, and how phones join it with the code. */
const {t} = useI18n()
</script>

<template>
  <HelpArticle :title="t('helpCenter.quizLive.title')" :subtitle="t('helpCenter.quizLive.subtitle')">
    <HelpSection :title="t('helpCenter.quizLive.whatTitle')">
      <p>{{ t('helpCenter.quizLive.whatText') }}</p>
    </HelpSection>
    <HelpSection :title="t('helpCenter.quizLive.startTitle')">
      <BulletList>
        <li>{{ t('helpCenter.quizLive.startStep') }}</li>
        <li>{{ t('helpCenter.quizLive.scopeStep') }}</li>
        <li>{{ t('helpCenter.quizLive.timeStep') }}</li>
      </BulletList>
    </HelpSection>
    <HelpSection :title="t('helpCenter.quizLive.joinTitle')">
      <p>{{ t('helpCenter.quizLive.joinText') }}</p>
      <HelpTip>{{ t('helpCenter.quizLive.tip') }}</HelpTip>
    </HelpSection>
    <HelpSection :title="t('helpCenter.quizLive.endTitle')">
      <p>{{ t('helpCenter.quizLive.endText') }}</p>
    </HelpSection>
  </HelpArticle>
</template>
