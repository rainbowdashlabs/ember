/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {useI18n} from 'vue-i18n'
import type {ReportableHolder} from '@/api/generated/schema'
import {getHolderReport} from '@/api/finance'
import {useAsyncAction} from '@/composables/useAsyncAction'
import {saveBlob} from '@/util/saveBlob'
import {yearReportName} from './yearClose'

/**
 * Downloads the year report of a holder over every account and fund it holds, saved under the holder's name and the
 * year. The server draws it only for a reader who reads all of them.
 */
export function useHolderReport() {
    const {t} = useI18n()
    return useAsyncAction(async (holder: ReportableHolder, year: number) => {
        await saveBlob(await getHolderReport(holder.id, year), yearReportName(holder.name, t('finance.yearClose.fileWord'), year, 'report'))
    })
}
