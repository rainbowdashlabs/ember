/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {AgentToolset} from '@/api/generated/schema'
import {ColumnTypes, enumOptions, type TableColumn} from '@/components/table/tableColumn'
import type {Translate} from '@/util/failure'
import type {MemberTotal} from './agentUsage'

/** The columns of the usage table: who, which kind of task, how many runs and tokens. */
export function usageColumns(t: Translate): TableColumn<MemberTotal>[] {
    return [
        {
            key: 'member', label: t('agent.usage.member'), type: ColumnTypes.TEXT, pinned: true,
            value: total => total.memberName ?? t('agent.usage.deletedMember'),
        },
        {
            key: 'toolset', label: t('agent.usage.task'), type: ColumnTypes.ENUM, value: total => total.toolset,
            options: enumOptions(Object.values(AgentToolset), value => t(`agent.toolsets.${value}`)),
        },
        {key: 'runs', label: t('agent.usage.runs'), type: ColumnTypes.NUMBER, value: total => total.runs, align: 'right'},
        {
            key: 'inputTokens', label: t('agent.usage.inputTokens'), type: ColumnTypes.NUMBER,
            value: total => total.inputTokens, align: 'right',
        },
        {
            key: 'outputTokens', label: t('agent.usage.outputTokens'), type: ColumnTypes.NUMBER,
            value: total => total.outputTokens, align: 'right',
        },
    ]
}
