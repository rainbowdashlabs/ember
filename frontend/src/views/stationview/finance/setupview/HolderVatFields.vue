/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script setup lang="ts">
import {useI18n} from 'vue-i18n'
import FieldLabel from '@/components/typography/FieldLabel.vue'
import LabelledField from '@/components/input/LabelledField.vue'
import TextAreaInput from '@/components/input/text/TextAreaInput.vue'
import SelectionToggleButton from '@/components/button/SelectionToggleButton.vue'
import type {HolderFormDraft} from './holderDraft'

/**
 * Whether a holder is liable to VAT, as a choice of two, and the note its invoices print about VAT. A holder that is
 * not liable, a small business or one exempt, charges no VAT and prints the note instead, so the note is needed before
 * it issues its first invoice. A liable holder sets a rate per position and needs no note.
 */
const draft = defineModel<HolderFormDraft>({required: true})

const {t} = useI18n()
const CHOICES = [false, true] as const
</script>

<template>
  <div class="space-y-2" data-testid="finance-holder-vat">
    <FieldLabel>{{ t('finance.holder.vatLiability') }}</FieldLabel>
    <div class="flex flex-wrap gap-2" role="radiogroup" :aria-label="t('finance.holder.vatLiability')">
      <SelectionToggleButton v-for="liable in CHOICES" :key="String(liable)" size="md" :selected="draft.vatLiable === liable"
                             role="radio" :aria-checked="draft.vatLiable === liable"
                             :data-testid="`finance-holder-vat-${liable ? 'liable' : 'not-liable'}`" @toggle="draft.vatLiable = liable">
        {{ t(liable ? 'finance.holder.vatLiable' : 'finance.holder.vatNotLiable') }}
      </SelectionToggleButton>
    </div>
  </div>
  <LabelledField help-as-hint :label="t('finance.holder.vatNote')"
                 :help="t(draft.vatLiable ? 'finance.setup.holders.vatNoteHelp' : 'finance.setup.holders.vatNoteNeededHelp')"
                 :hint="draft.vatLiable">
    <TextAreaInput v-model="draft.vatNote" :rows="2" data-testid="finance-holder-vat-note"/>
  </LabelledField>
</template>
