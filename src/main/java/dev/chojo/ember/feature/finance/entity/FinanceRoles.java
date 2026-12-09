/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.entity;

/**
 * What a member does in the finances of their station, so the screens offer only the pages where they have
 * something: no data, only the roles the finance services check on every request.
 *
 * @param readsAccount        whether they read or keep the books of at least one account, of the station or
 *                            shared by a partner station
 * @param readsStationAccount whether they read or keep the books of at least one account of the station itself or
 *                            of a fund of one, which the dues plans are paid into
 * @param keepsBooks          whether they keep the books of at least one account of the station itself, which
 *                            the inbox, the reimbursements, the address book and the issued documents take
 * @param ownsBudget          whether they own a budget, of the station or given to it by a partner station
 * @param readsBudgetPlan     whether the budget plan shows them anything by their roles: as a finance manager,
 *                            an owner, a reader of an account, or as somebody allowed to read a plan the station
 *                            opens to its members
 * @param keepsFundBooks      whether they keep the books of a fund of a station account they do not keep as a
 *                            whole, which takes them to the invoices and dues of that fund
 * @param sortsInbox          whether they sort the invoices in the inbox without an account: as a finance manager or a
 *                            keeper of the books of a whole account of the station
 * @param worksReimbursements whether they sort or handle the reimbursements members file: as somebody sorting the
 *                            inbox or a keeper of the books of an account or a fund
 */
public record FinanceRoles(
        boolean readsAccount,
        boolean readsStationAccount,
        boolean keepsBooks,
        boolean ownsBudget,
        boolean readsBudgetPlan,
        boolean keepsFundBooks,
        boolean sortsInbox,
        boolean worksReimbursements) {}
