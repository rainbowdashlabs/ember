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
import SectionHeader from '@/components/typography/SectionHeader.vue'
import FieldLabel from '@/components/typography/FieldLabel.vue'
import PrimaryButton from '@/components/button/PrimaryButton.vue'
import SelectInput from '@/components/input/select/SelectInput.vue'
import TextInput from '@/components/input/text/TextInput.vue'
import ToggleInput from '@/components/input/toggle/ToggleInput.vue'
import MutedText from '@/components/typography/MutedText.vue'

const {t} = useI18n()
</script>

<template>
  <HelpArticle :title="t('helpCenter.managed.title')" :subtitle="t('helpCenter.managed.subtitle')">
    <HelpSection :title="t('helpCenter.managed.whatIs')">
      <p>{{ t('helpCenter.managed.whatIsText') }}</p>
    </HelpSection>

    <HelpSection :title="t('helpCenter.managed.howTo')">
      <p>{{ t('helpCenter.managed.step1') }}</p>
      <p>{{ t('helpCenter.managed.step2') }}</p>
      <p>{{ t('helpCenter.managed.step3') }}</p>
    </HelpSection>

    <HelpSection :title="t('helpCenter.managed.suggestTitle')">
      <p>{{ t('helpCenter.managed.suggestText') }}</p>
    </HelpSection>

    <HelpSection :title="t('helpCenter.managed.accessTitle')">
      <p>{{ t('helpCenter.managed.accessText') }}</p>
      <p>{{ t('helpCenter.managed.accessUsernameText') }}</p>
      <p>{{ t('helpCenter.managed.accessLoginText') }}</p>
      <p>{{ t('helpCenter.managed.accessPasswordText') }}</p>
      <p>{{ t('helpCenter.managed.accessMessagesText') }}</p>
    </HelpSection>

    <NeutralContainer class="space-y-4">
      <SectionHeader>{{ t('profileManaged.title') }}</SectionHeader>
      <div class="space-y-1">
        <FieldLabel>{{ t('profileManaged.selectMember') }}</FieldLabel>
        <SelectInput model-value="1">
          <option value="" disabled>{{ t('profileManaged.selectMemberPlaceholder') }}</option>
          <option value="1">{{ t('helpCenter.sample.people.lenaMustermann') }}</option>
          <option value="2">{{ t('helpCenter.sample.people.timMustermann') }}</option>
        </SelectInput>
      </div>
    </NeutralContainer>

    <NeutralContainer class="space-y-4">
      <SectionHeader>{{ t('profileManaged.access.title') }}</SectionHeader>
      <MutedText tag="p" size="sm">{{ t('profileManaged.access.hint') }}</MutedText>
      <div class="space-y-1">
        <FieldLabel>{{ t('profileManaged.access.email') }}</FieldLabel>
        <TextInput model-value="lena@beispiel.de"/>
        <MutedText tag="p" size="sm">{{ t('profileManaged.access.emailHint') }}</MutedText>
      </div>
      <div class="space-y-1 border-t border-(--border) pt-4">
        <FieldLabel>{{ t('profileManaged.access.username') }}</FieldLabel>
        <TextInput model-value="lena.mustermann"/>
        <MutedText tag="p" size="sm">{{ t('profileManaged.access.usernameHint') }}</MutedText>
      </div>
      <div class="flex items-start justify-between gap-4 border-t border-(--border) pt-4">
        <div>
          <FieldLabel>{{ t('profileManaged.access.login') }}</FieldLabel>
          <MutedText tag="p" size="sm">{{ t('profileManaged.access.loginHint') }}</MutedText>
        </div>
        <ToggleInput :model-value="true" :aria-label="t('profileManaged.access.login')"/>
      </div>
      <div class="flex items-start justify-between gap-4 border-t border-(--border) pt-4">
        <div>
          <FieldLabel>{{ t('profileManaged.access.messages') }}</FieldLabel>
          <MutedText tag="p" size="sm">{{ t('profileManaged.access.messagesHint') }}</MutedText>
        </div>
        <ToggleInput :model-value="false" :aria-label="t('profileManaged.access.messages')"/>
      </div>
      <div class="space-y-1 border-t border-(--border) pt-4">
        <FieldLabel>{{ t('profileManaged.access.password') }}</FieldLabel>
        <TextInput type="password" model-value="geheim"/>
        <MutedText tag="p" size="sm">{{ t('profileManaged.access.passwordHint') }}</MutedText>
      </div>
      <PrimaryButton>{{ t('profile.save') }}</PrimaryButton>
    </NeutralContainer>

    <NeutralContainer class="space-y-4">
      <SectionHeader>{{ t('profileManaged.fields') }}</SectionHeader>
      <div class="space-y-1">
        <FieldLabel>
          {{ t('helpCenter.sample.members.phoneNumber') }} <span class="text-error">*</span>
        </FieldLabel>
        <TextInput model-value="0170 1234567"/>
      </div>
      <div class="space-y-1">
        <FieldLabel>
          {{ t('helpCenter.exampleFields.birthday') }} <span class="text-error">*</span>
        </FieldLabel>
        <TextInput model-value="22.07.2015"/>
      </div>
      <div class="space-y-1">
        <FieldLabel>
          {{ t('helpCenter.exampleFields.clothingSize') }}
        </FieldLabel>
        <TextInput model-value="140"/>
      </div>
      <div class="space-y-1">
        <FieldLabel>
          {{ t('helpCenter.sample.members.age') }} <MutedText class="ml-1">({{ t('profile.readonlyHint') }})</MutedText>
        </FieldLabel>
        <TextInput model-value="10" disabled/>
      </div>
      <PrimaryButton>{{ t('profile.save') }}</PrimaryButton>
    </NeutralContainer>

    <HelpTip>{{ t('helpCenter.managed.tip') }}</HelpTip>
  </HelpArticle>
</template>
