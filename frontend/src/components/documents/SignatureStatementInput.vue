/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup>
import {computed, useTemplateRef} from 'vue'
import {useI18n} from 'vue-i18n'
import LabelledField from '@/components/input/LabelledField.vue'
import PlaceholderChipInput from '@/components/input/placeholdertext/PlaceholderChipInput.vue'
import {SignatureRole} from '@/api/generated/schema'

/**
 * What the signer of a signature line or a PDF signature field confirms. The statement is shown on the
 * signing screen and bound into the signature, so it is the declaration the signer makes. Left empty,
 * the field asks for the default statement of its signer in the template's language, which the input
 * shows as its placeholder: a guardian's names the member and declares custody of them, a borrower's agrees to
 * the rental agreement.
 *
 * <p>Whether one guardian or each guardian signs is the signer picked beside it. What the statement does sits
 * behind a hint by the label, since the input stands in narrow editor panels; a statement that is too long is
 * shown under it.
 *
 * <p>A statement takes placeholders, shown as chips ({@link PlaceholderChipInput}) and filled in from the member's
 * values when the document is generated. The surface puts its placeholder picker in the {@code tools} slot under the
 * statement, so the text keeps the full width of a narrow block. The slot is handed {@code append}, which puts a
 * placeholder where the cursor was in the statement, or at its end where nobody has clicked into it yet.
 */
const statement = defineModel<string | null | undefined>({required: true})

const props = defineProps<{
  /** Who signs, which decides the default statement. */
  role: SignatureRole | null | undefined
}>()

const {t} = useI18n()

/** The longest statement the server keeps. */
const MAX_STATEMENT = 500

const GUARDIANS: readonly SignatureRole[] = [
  SignatureRole.GUARDIAN_1,
  SignatureRole.GUARDIAN_2,
  SignatureRole.EACH_GUARDIAN,
  SignatureRole.ANY_GUARDIAN,
]

const defaultStatement = computed(() => {
  if (props.role === SignatureRole.ISSUER) return t('documentTemplates.statement.default.issuer')
  if (props.role === SignatureRole.BORROWER) return t('documentTemplates.statement.default.borrower')
  if (props.role && GUARDIANS.includes(props.role)) return t('documentTemplates.statement.default.guardian')
  return t('documentTemplates.statement.default.own')
})

const input = useTemplateRef<InstanceType<typeof PlaceholderChipInput>>('input')

function append(key: string) {
  input.value?.insert(key)
}

const tooLong = computed(() => (statement.value ?? '').length > MAX_STATEMENT)
</script>

<template>
  <LabelledField :label="t('documentTemplates.statement.label')" hint help-as-hint
                 :help="t('documentTemplates.statement.help')"
                 :error="tooLong ? t('documentTemplates.statement.tooLong', {max: MAX_STATEMENT}) : undefined">
    <div class="space-y-2">
      <PlaceholderChipInput ref="input" :model-value="statement ?? ''" multiline :prompt="defaultStatement" class="w-full min-h-20"
                            :aria-label="t('documentTemplates.statement.label')"
                            test-id="signature-statement" @update:model-value="value => statement = value"/>
      <slot name="tools" :append="append"/>
    </div>
  </LabelledField>
</template>
