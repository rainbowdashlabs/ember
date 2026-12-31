/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
<script lang="ts" setup>
import {ref} from 'vue'
import {useI18n} from 'vue-i18n'
import PrimaryButton from '@/components/button/PrimaryButton.vue'
import SecondaryButton from '@/components/button/SecondaryButton.vue'
import ButtonRow from '@/components/button/ButtonRow.vue'
import SelectInput from '@/components/input/select/SelectInput.vue'
import Modal from '@/components/feedback/Modal.vue'
import SubHeader from '@/components/typography/SubHeader.vue'
import FieldLabel from '@/components/typography/FieldLabel.vue'
import ToggleInput from '@/components/input/toggle/ToggleInput.vue'
import {useAsyncAction} from '@/composables/useAsyncAction'
import {publicHolidays, type GermanState} from '@/util/publicHolidays'
import FailureAlert from '@/components/feedback/FailureAlert.vue'

const {t} = useI18n()

const modelValue = defineModel<boolean>({required: true})

const emit = defineEmits<{
  import: [holidays: Array<{ name: string; startDate: string; endDate: string }>]
}>()

const holidayState = ref<GermanState>('NW')
const holidayYear = ref(String(new Date().getFullYear()))

const germanStates: {code: GermanState, name: string}[] = [
  {code: 'BW', name: 'Baden-Württemberg'},
  {code: 'BY', name: 'Bayern'},
  {code: 'BE', name: 'Berlin'},
  {code: 'BB', name: 'Brandenburg'},
  {code: 'HB', name: 'Bremen'},
  {code: 'HH', name: 'Hamburg'},
  {code: 'HE', name: 'Hessen'},
  {code: 'MV', name: 'Mecklenburg-Vorpommern'},
  {code: 'NI', name: 'Niedersachsen'},
  {code: 'NW', name: 'Nordrhein-Westfalen'},
  {code: 'RP', name: 'Rheinland-Pfalz'},
  {code: 'SL', name: 'Saarland'},
  {code: 'SN', name: 'Sachsen'},
  {code: 'ST', name: 'Sachsen-Anhalt'},
  {code: 'SH', name: 'Schleswig-Holstein'},
  {code: 'TH', name: 'Thüringen'},
]

const withSchoolHolidays = ref(true)
const withPublicHolidays = ref(true)

async function schoolHolidayPeriods() {
  const res = await fetch(`https://deutsche-schulferien-api.vercel.app/api/v2/${holidayYear.value}?states=${holidayState.value}`)
  if (!res.ok) throw new Error(`Holiday directory answered ${res.status}`)
  const data: Array<{ name_cp: string; start: string; end: string }> = await res.json()
  return data.map(h => ({
    name: h.name_cp,
    startDate: h.start.slice(0, 10),
    endDate: h.end.slice(0, 10),
  }))
}

function publicHolidayPeriods() {
  return publicHolidays(holidayState.value, Number(holidayYear.value)).map(holiday => ({
    name: t(`events.publicHoliday.${holiday.key}`),
    startDate: holiday.date,
    endDate: holiday.date,
  }))
}

/**
 * The school holidays come from a public directory outside Ember, so a failure here is that
 * service being unreachable and never a fault in Ember worth reporting. The alert shows which
 * service could not be reached and offers no report. The public holidays need no directory.
 */
const {running: loading, failure, run: importHolidays} = useAsyncAction(async () => {
  emit('import', [
    ...(withSchoolHolidays.value ? await schoolHolidayPeriods() : []),
    ...(withPublicHolidays.value ? publicHolidayPeriods() : []),
  ])
}, {formatError: () => t('events.importHolidaysUnreachable')})
</script>

<template>
  <Modal v-model="modelValue">
    <div class="space-y-4">
      <SubHeader>{{ t('events.importHolidaysTitle') }}</SubHeader>
      <p class="text-sm text-(--text-muted)">{{ t('events.importHolidaysHint') }}</p>

      <div class="space-y-1">
        <FieldLabel>{{ t('events.holidayState') }}</FieldLabel>
        <SelectInput v-model="holidayState">
          <option v-for="state in germanStates" :key="state.code" :value="state.code">{{ state.name }}</option>
        </SelectInput>
      </div>

      <div class="space-y-1">
        <FieldLabel>{{ t('events.holidayYear') }}</FieldLabel>
        <SelectInput v-model="holidayYear">
          <option v-for="y in [2024, 2025, 2026, 2027, 2028]" :key="y" :value="String(y)">{{ y }}</option>
        </SelectInput>
      </div>

      <div class="flex items-center gap-2">
        <ToggleInput v-model="withSchoolHolidays" data-testid="import-school-holidays"/>
        <FieldLabel>{{ t('events.schoolHolidays') }}</FieldLabel>
      </div>
      <div class="flex items-center gap-2">
        <ToggleInput v-model="withPublicHolidays" data-testid="import-public-holidays"/>
        <FieldLabel>{{ t('events.publicHolidays') }}</FieldLabel>
      </div>

      <FailureAlert :failure="failure" expected/>

      <ButtonRow pair align="end">
        <SecondaryButton @click="modelValue = false">{{ t('common.cancel') }}</SecondaryButton>
        <PrimaryButton :disabled="loading || (!withSchoolHolidays && !withPublicHolidays)" @click="importHolidays">
          {{ loading ? t('common.loading') : t('events.importHolidaysSubmit') }}
        </PrimaryButton>
      </ButtonRow>
    </div>
  </Modal>
</template>
