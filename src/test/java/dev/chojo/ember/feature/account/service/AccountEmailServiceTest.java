/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.account.service;

import dev.chojo.ember.api.auth.InstanceUserType;
import dev.chojo.ember.api.refusal.MemberRefusal;
import dev.chojo.ember.api.refusal.RefusalResponse;
import dev.chojo.ember.feature.account.entity.Account;
import dev.chojo.ember.feature.account.entity.TokenType;
import dev.chojo.ember.feature.mail.service.EmailService;
import dev.chojo.ember.feature.mail.service.MailLocaleService;
import dev.chojo.ember.feature.system.repository.ApplicationSettingRepository;
import dev.chojo.ember.repository.RepositoryTestBase;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;

/**
 * Writing an address onto somebody else's account.
 *
 * <p>The point is that it lands at once. Both callers that reach this, a guardian and an
 * administrator putting a wrong address right, are acting for somebody who cannot confirm from the
 * address being replaced.
 */
class AccountEmailServiceTest extends RepositoryTestBase {

    private static AccountEmailService service;
    private static Account account;
    private static Account other;

    @BeforeAll
    static void setup() {
        service = new AccountEmailService(
                accountRepo,
                new MailLocaleService(accountRepo, new ApplicationSettingRepository()),
                mock(EmailService.class));
        account = accountRepo.create("wrong-address@test.com", "Anna", "Adresse");
        other = accountRepo.create("taken@test.com", "Otto", "Anders");
    }

    @AfterAll
    static void cleanup() {
        accountRepo.delete(account.id());
        accountRepo.delete(other.id());
    }

    @Test
    void theAddressLandsAtOnce() {
        assertTrue(service.setEmail(account.id(), "  Right-Address@Test.com "));

        assertEquals(
                "right-address@test.com",
                accountRepo.findById(account.id()).orElseThrow().email(),
                "trimmed and folded to lower case, which is how an address is compared");
    }

    /** A link mailed to the old address would otherwise verify the new one. */
    @Test
    void theLinksMailedToTheOldAddressStopWorking() {
        var expires = Instant.now().plusSeconds(600);
        accountRepo.createToken(account.id(), "old-address-setup", TokenType.SET_PASSWORD, expires);
        accountRepo.createToken(account.id(), "old-address-reset", TokenType.RESET_PASSWORD, expires);
        accountRepo.createToken(account.id(), "old-address-verify", TokenType.VERIFY_EMAIL, expires);

        service.setEmail(account.id(), "fresh-address@test.com");

        assertTrue(accountRepo.findToken("old-address-setup").isEmpty());
        assertTrue(accountRepo.findToken("old-address-reset").isEmpty());
        assertTrue(accountRepo.findToken("old-address-verify").isEmpty());
    }

    @Test
    void theSameAddressAgainChangesNothing() {
        service.setEmail(account.id(), "settled@test.com");

        assertFalse(service.setEmail(account.id(), "SETTLED@test.com"), "nothing to write and nobody to tell");
    }

    @Test
    void anAddressThatIsNotOneIsRefused() {
        var refused = assertThrows(RefusalResponse.class, () -> service.setEmail(account.id(), "no-at-sign"));
        assertEquals(MemberRefusal.ADDRESS_NOT_GOOD_ON_ADDRESS_WRITE, refused.refusal());
    }

    @Test
    void anAddressAnotherAccountHasIsRefused() {
        var refused = assertThrows(RefusalResponse.class, () -> service.setEmail(account.id(), other.email()));
        assertEquals(MemberRefusal.ADDRESS_TAKEN_ON_ADDRESS_WRITE, refused.refusal());
    }

    /**
     * One administrator puts another one's address right, which is the way out for an account whose
     * own address cannot be written to. Nothing about the target's standing is asked: the caller has
     * already been let this far, and an administrator is not a lesser account than any other.
     */
    @Test
    void oneAccountWritesAnothersAddress() {
        var target = accountRepo.create("stranded-" + UUID.randomUUID() + "@ember.local", "Stranded", "Admin", true);
        accountRepo.setInstanceUserType(target.id(), InstanceUserType.ADMINISTRATOR);
        String wanted = "rescued-" + UUID.randomUUID() + "@test.com";

        assertTrue(service.setEmailFor(account.id(), target.id(), wanted));

        assertEquals(wanted, accountRepo.findById(target.id()).orElseThrow().email());
        accountRepo.delete(target.id());
    }

    /**
     * The same call on one's own account is refused, whoever is making it. Writing an address without
     * confirming it is a takeover in one step, and a stolen session is all it would take.
     */
    @Test
    void nobodyWritesTheirOwnAddressThisWay() {
        accountRepo.setInstanceUserType(account.id(), InstanceUserType.ADMINISTRATOR);
        String before = accountRepo.findById(account.id()).orElseThrow().email();

        var refused = assertThrows(
                RefusalResponse.class, () -> service.setEmailFor(account.id(), account.id(), "self-service@test.com"));
        assertEquals(MemberRefusal.OWN_ADDRESS_NOT_WRITTEN_UNCONFIRMED, refused.refusal());

        assertEquals(before, accountRepo.findById(account.id()).orElseThrow().email());
        accountRepo.setInstanceUserType(account.id(), InstanceUserType.USER);
    }

    /** Shaped like an address, but nothing can be delivered to it, which is the whole objection. */
    @Test
    void aMadeUpAddressIsRefused() {
        assertEquals(
                AccountEmailService.AddressProblem.UNREACHABLE,
                service.problemWith(account.id(), "somebody@made.local"));
        assertThrows(RefusalResponse.class, () -> service.setEmail(account.id(), "somebody@made.local"));
    }
}
