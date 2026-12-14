/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.lending.service;

import dev.chojo.ember.api.refusal.FederationRefusal;
import dev.chojo.ember.api.refusal.RefusalResponse;
import dev.chojo.ember.conf.file.elements.Lending;
import dev.chojo.ember.feature.lending.repository.LendingSettingsRepository;
import dev.chojo.ember.feature.lending.repository.RentalSettingsRepository;
import dev.chojo.ember.feature.lending.service.RentalSettingsService.FieldChange;
import dev.chojo.ember.feature.lending.service.RentalSettingsService.SettingsChange;
import dev.chojo.ember.feature.mail.service.EmailService;
import dev.chojo.ember.feature.question.FieldType;
import dev.chojo.ember.feature.station.entity.Station;
import dev.chojo.ember.repository.RepositoryTestBase;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.function.Executable;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** How a station rents gear out to the public, and the questions it asks its guests. */
class RentalSettingsServiceTest extends RepositoryTestBase {

    private static RentalSettingsService service;
    private static EmailService mail;
    private static Station station;
    private static Station other;
    private static int ownMember;
    private static int foreignMember;

    @BeforeAll
    static void setup() {
        mail = mock(EmailService.class);
        service = new RentalSettingsService(
                new RentalSettingsRepository(),
                stationMemberRepo,
                mail,
                new Lending(),
                new LendingPeriods(new LendingSettingsRepository()));
        station = stationRepo.create("RentalStation");
        other = stationRepo.create("RentalOther");
        ownMember = stationMemberRepo
                .create(
                        station.id(),
                        accountRepo.create("rental-own@test.com", "Ole", "Own").id())
                .id();
        foreignMember = stationMemberRepo
                .create(
                        other.id(),
                        accountRepo
                                .create("rental-foreign@test.com", "Fia", "Foreign")
                                .id())
                .id();
    }

    @BeforeEach
    void canSend() {
        when(mail.canStationSend(anyInt())).thenReturn(true);
    }

    @AfterAll
    static void cleanup() {
        stationRepo.delete(station.id());
        stationRepo.delete(other.id());
    }

    private static SettingsChange change(
            Boolean enabled, String privacy, List<Integer> notify, List<String> origins, Integer retention) {
        return new SettingsChange(
                enabled, "  Bitte sauber zurückgeben.  ", privacy, 3, 7, 6, 20, notify, origins, retention, null);
    }

    private static void refused(FederationRefusal refusal, Executable call) {
        assertEquals(refusal, assertThrows(RefusalResponse.class, call).refusal());
    }

    @Test
    void aStationWithoutSettingsRentsNothingOut() {
        var settings = service.settings(other.id());
        assertFalse(settings.enabled());
        assertEquals(12, settings.horizonMonths());
        assertEquals(10, settings.defaultMaxPerRequest());
        assertEquals(LendingPeriods.DEFAULT_DAYS, settings.longestDays());
    }

    @Test
    void settingsAreWrittenTrimmedAndNormalised() {
        var saved = service.update(
                station.id(),
                change(
                        true,
                        "https://example.test/datenschutz",
                        List.of(ownMember, ownMember),
                        List.of(" HTTPS://Verein.Example.Test ", "https://*.feuerwehr.example.test:8443"),
                        30));

        assertTrue(saved.enabled());
        assertEquals("Bitte sauber zurückgeben.", saved.termsText());
        assertEquals(List.of(ownMember), saved.notifyMemberIds());
        assertEquals(
                List.of("https://verein.example.test", "https://*.feuerwehr.example.test:8443"), saved.embedOrigins());
        assertEquals(30, saved.guestRetentionDays());
        assertEquals(7, saved.longestDays());
        assertEquals(
                7,
                new LendingPeriods(new LendingSettingsRepository()).stationDays(station.id()),
                "the rental's longest period is the station's for all lending");
        assertEquals(saved, service.settings(station.id()));
    }

    /** The most deposit one loan to a guest asks is kept with the settings, none for no cap, and never below zero. */
    @Test
    void theGuestDepositCapIsKeptAndNeverBelowZero() {
        var capped = change(false, null, List.of(), List.of(), null);
        var withCap = new SettingsChange(
                capped.enabled(),
                capped.termsText(),
                capped.privacyLink(),
                capped.noticeDays(),
                capped.longestDays(),
                capped.horizonMonths(),
                capped.defaultMaxPerRequest(),
                capped.notifyMemberIds(),
                capped.embedOrigins(),
                capped.guestRetentionDays(),
                15000);

        assertEquals(15000, service.update(station.id(), withCap).depositCapCents());
        assertEquals(15000, service.settings(station.id()).depositCapCents());
        assertNull(service.update(station.id(), capped).depositCapCents());
        refused(
                FederationRefusal.LENDING_RENTAL_SETTING_INVALID,
                () -> service.update(
                        station.id(),
                        new SettingsChange(false, "", null, 3, 7, 6, 20, List.of(), List.of(), null, -1)));
    }

    @Test
    void settingsOutOfShapeAreRefused() {
        refused(
                FederationRefusal.LENDING_RENTAL_SETTING_INVALID,
                () -> service.update(station.id(), change(false, "javascript:alert(1)", List.of(), List.of(), null)));
        refused(
                FederationRefusal.LENDING_RENTAL_SETTING_INVALID,
                () -> service.update(station.id(), change(false, null, List.of(foreignMember), List.of(), null)));
        refused(
                FederationRefusal.LENDING_RENTAL_SETTING_INVALID,
                () -> service.update(station.id(), change(false, null, List.of(), List.of("https://*.com"), null)));
        refused(
                FederationRefusal.LENDING_RENTAL_SETTING_INVALID,
                () -> service.update(
                        station.id(), change(false, null, List.of(), List.of("http://verein.example.test"), null)));
        refused(
                FederationRefusal.LENDING_RENTAL_SETTING_INVALID,
                () -> service.update(station.id(), change(false, null, List.of(), List.of(), 1000)));
        refused(
                FederationRefusal.LENDING_RENTAL_SETTING_INVALID,
                () -> service.update(station.id(), change(false, "//evil.example.test", List.of(), List.of(), null)));
        for (String port : List.of(":99999", ":0")) {
            refused(
                    FederationRefusal.LENDING_RENTAL_SETTING_INVALID,
                    () -> service.update(
                            station.id(),
                            change(false, null, List.of(), List.of("https://verein.example.test" + port), null)));
        }
        refused(
                FederationRefusal.LENDING_RENTAL_SETTING_INVALID,
                () -> service.update(
                        station.id(),
                        new SettingsChange(false, "", null, -1, null, null, null, null, null, null, null)));
    }

    @Test
    void theRentalOpensOnlyWhereTheStationCanSendMail() {
        when(mail.canStationSend(station.id())).thenReturn(false);
        refused(
                FederationRefusal.LENDING_RENTAL_CANNOT_SEND,
                () -> service.update(station.id(), change(true, null, List.of(), List.of(), null)));
        assertFalse(service.update(station.id(), change(false, null, List.of(), List.of(), null))
                .enabled());
        assertFalse(service.canOpen(station.id()));
    }

    /** Opening or closing the rental on its own keeps every other setting, and opening still needs mail. */
    @Test
    void theRentalOpensAndClosesOnItsOwnKeepingTheRest() {
        var saved = service.update(
                station.id(), change(false, "https://example.test/datenschutz", List.of(), List.of(), 30));

        service.setOpen(station.id(), true);
        var opened = service.settings(station.id());
        assertTrue(opened.enabled());
        assertEquals(saved.privacyLink(), opened.privacyLink());
        assertEquals(saved.guestRetentionDays(), opened.guestRetentionDays());

        service.setOpen(station.id(), false);
        assertFalse(service.settings(station.id()).enabled());

        var fresh = stationRepo.create("Rental Fresh " + System.nanoTime());
        try {
            service.setOpen(fresh.id(), true);
            assertTrue(service.settings(fresh.id()).enabled(), "a station without settings gets them, open");
        } finally {
            stationRepo.delete(fresh.id());
        }

        when(mail.canStationSend(station.id())).thenReturn(false);
        refused(FederationRefusal.LENDING_RENTAL_CANNOT_SEND, () -> service.setOpen(station.id(), true));
    }

    @Test
    void questionsAreKeptInOrderAndOnlyOfTheOfferedKinds() {
        var purpose =
                service.addField(station.id(), new FieldChange("Wofür?", FieldType.LONG_TEXT, null, "Hochzeit", true));
        var people = service.addField(
                station.id(), new FieldChange("Wie viele Gäste?", FieldType.NUMBER, null, null, false));
        refused(
                FederationRefusal.LENDING_RENTAL_FIELD_TYPE_NOT_OFFERED,
                () -> service.addField(station.id(), new FieldChange("Wann?", FieldType.DATE, null, null, false)));
        refused(
                FederationRefusal.LENDING_RENTAL_SETTING_INVALID,
                () -> service.addField(
                        station.id(), new FieldChange("Farbe", FieldType.CHOICE, List.of(" "), null, false)));

        service.reorderFields(station.id(), List.of(people.id(), purpose.id()));
        assertEquals(
                List.of(people.id(), purpose.id()),
                service.fields(station.id()).stream().map(f -> f.id()).toList());
        service.updateField(station.id(), people.id(), new FieldChange("Gäste", FieldType.NUMBER, null, null, true));
        assertEquals("Gäste", service.fields(station.id()).getFirst().name());
        refused(FederationRefusal.LENDING_RENTAL_FIELD_NOT_HERE, () -> service.deleteField(other.id(), people.id()));

        refused(
                FederationRefusal.LENDING_RENTAL_ANSWER_INVALID,
                () -> service.checkedAnswers(station.id(), Map.of(purpose.id(), "Fest")));
        refused(
                FederationRefusal.LENDING_RENTAL_ANSWER_INVALID,
                () -> service.checkedAnswers(station.id(), Map.of(purpose.id(), "Fest", people.id(), "viele")));
        String answers = service.checkedAnswers(
                station.id(), Map.of(purpose.id(), " Fest ", people.id(), "40", 999_999, "fremd"));
        assertTrue(answers.contains("\"question\":\"Wofür?\""));
        assertTrue(answers.contains("\"answer\":\"Fest\""));
        assertFalse(answers.contains("fremd"));

        service.deleteField(station.id(), people.id());
        service.deleteField(station.id(), purpose.id());
        assertEquals(List.of(), service.fields(station.id()));
    }
}
