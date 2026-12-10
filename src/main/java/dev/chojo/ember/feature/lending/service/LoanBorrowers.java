/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.lending.service;

import dev.chojo.ember.feature.lending.repository.LendingRepository;
import dev.chojo.ember.tracking.engine.GenericGdprDeleter;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * What happens to the loans of a borrower who is deleted.
 *
 * <p>A loan stays in the lending station's history after its borrower is gone: what was lent, when and
 * how it came back is the station's record. The person is not: a deleted member's name on their loans
 * is replaced by the same placeholder the deletion writes everywhere else, and the loans no longer point
 * at the member.
 */
@Singleton
public class LoanBorrowers {
    private static final Logger log = LoggerFactory.getLogger(LoanBorrowers.class);

    private final LendingRepository repository;

    @Inject
    public LoanBorrowers(LendingRepository repository) {
        this.repository = repository;
    }

    /**
     * Takes a member who is being deleted off the loans they borrowed, before anything else about them
     * is erased.
     *
     * @param memberId the member
     * @return how many loans named them
     */
    public int memberDeleted(int memberId) {
        int loans = repository.forgetBorrowingMember(memberId, GenericGdprDeleter.ANONYMIZE_TEXT);
        if (loans > 0) log.info("Took deleted member {} off {} loan(s) they borrowed", memberId, loans);
        return loans;
    }
}
