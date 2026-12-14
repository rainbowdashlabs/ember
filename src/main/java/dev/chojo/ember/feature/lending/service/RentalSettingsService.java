/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.lending.service;

import dev.chojo.ember.api.refusal.FederationRefusal;
import dev.chojo.ember.conf.file.elements.Lending;
import dev.chojo.ember.feature.lending.entity.RentalField;
import dev.chojo.ember.feature.lending.entity.RentalSettings;
import dev.chojo.ember.feature.lending.repository.RentalSettingsRepository;
import dev.chojo.ember.feature.mail.service.EmailService;
import dev.chojo.ember.feature.members.repository.StationMemberRepository;
import dev.chojo.ember.feature.question.FieldType;
import dev.chojo.ember.feature.question.FieldTypes;
import dev.chojo.ember.feature.question.QuestionCheck;
import dev.chojo.ember.feature.question.QuestionConfigs;
import dev.chojo.ember.util.sql.Transactions;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.regex.Pattern;

/**
 * How a station rents gear out to the public, and the questions it asks every guest. The public rental opens
 * only at a station that can send mail, since a guest's request is confirmed and followed by mail. A station may
 * keep its guests for fewer days than the instance does, never for more.
 */
@Singleton
public class RentalSettingsService {
    private static final int MAX_TERMS = 20_000;
    private static final int MAX_ORIGINS = 20;
    private static final int MAX_NAME = 200;
    /** An https origin, a wildcard only before at least two labels, so it never covers a whole top-level domain. */
    private static final Pattern ORIGIN = Pattern.compile("^https://(\\*\\.)?[a-z0-9-]+(\\.[a-z0-9-]+)+(:\\d{1,5})?$");

    private static final Pattern WILDCARD_TOO_WIDE = Pattern.compile("^https://\\*\\.[a-z0-9-]+(:\\d{1,5})?$");

    private final RentalSettingsRepository repository;
    private final StationMemberRepository members;
    private final EmailService mail;
    private final Lending config;

    private final LendingPeriods periods;

    @Inject
    public RentalSettingsService(
            RentalSettingsRepository repository,
            StationMemberRepository members,
            EmailService mail,
            Lending config,
            LendingPeriods periods) {
        this.repository = repository;
        this.periods = periods;
        this.members = members;
        this.mail = mail;
        this.config = config;
    }

    /**
     * A station's rental settings, the defaults where it has none.
     *
     * @param stationId the station
     * @return the settings
     */
    public RentalSettings settings(int stationId) {
        return repository.find(stationId).orElseGet(() -> RentalSettings.defaults(stationId)
                .withLongestDays(periods.stationDays(stationId)));
    }

    /**
     * Writes a station's rental settings.
     *
     * @param stationId the station
     * @param change    the settings as written on the settings page
     * @return the settings as stored
     * @throws dev.chojo.ember.api.refusal.RefusalResponse for values out of range, a link that is no web address, a
     *                                                     site that is no https origin, a member of another station,
     *                                                     or opening the rental at a station that cannot send mail
     */
    public RentalSettings update(int stationId, SettingsChange change) {
        String terms = Objects.requireNonNullElse(change.termsText(), "").strip();
        if (terms.length() > MAX_TERMS) throw FederationRefusal.LENDING_RENTAL_SETTING_INVALID.raise();
        String privacy = blankToNull(change.privacyLink());
        if (privacy != null && !privacy.matches("^(https?://\\S+|/(?!/)\\S*)$")) {
            throw FederationRefusal.LENDING_RENTAL_SETTING_INVALID.raise();
        }
        int notice = within(change.noticeDays(), 2, 0, 365);
        int longest = within(change.longestDays(), periods.stationDays(stationId), 1, LendingPeriods.MAX_DAYS);
        int horizon = within(change.horizonMonths(), 12, 1, 36);
        int defaultMax = within(change.defaultMaxPerRequest(), 10, 1, 10_000);
        Integer depositCap = change.depositCapCents();
        if (depositCap != null && depositCap < 0) throw FederationRefusal.LENDING_RENTAL_SETTING_INVALID.raise();
        Integer retention = change.guestRetentionDays();
        if (retention != null && (retention < 1 || retention > config.guestRetentionDays())) {
            throw FederationRefusal.LENDING_RENTAL_SETTING_INVALID.raise();
        }
        var notify = new LinkedHashSet<Integer>();
        for (int memberId : Objects.requireNonNullElse(change.notifyMemberIds(), List.<Integer>of())) {
            boolean ours = members.findById(memberId)
                    .filter(member -> member.stationId() == stationId)
                    .isPresent();
            if (!ours) throw FederationRefusal.LENDING_RENTAL_SETTING_INVALID.raise();
            notify.add(memberId);
        }
        var origins = new LinkedHashSet<String>();
        for (String origin : Objects.requireNonNullElse(change.embedOrigins(), List.<String>of())) {
            String normal = origin == null ? "" : origin.strip().toLowerCase(Locale.ROOT);
            if (!ORIGIN.matcher(normal).matches()
                    || WILDCARD_TOO_WIDE.matcher(normal).matches()
                    || !portFits(normal)) {
                throw FederationRefusal.LENDING_RENTAL_SETTING_INVALID.raise();
            }
            origins.add(normal);
        }
        if (origins.size() > MAX_ORIGINS) throw FederationRefusal.LENDING_RENTAL_SETTING_INVALID.raise();
        boolean enabled = Boolean.TRUE.equals(change.enabled());
        if (enabled && !mail.canStationSend(stationId)) throw FederationRefusal.LENDING_RENTAL_CANNOT_SEND.raise();
        var written = new RentalSettings(
                stationId,
                enabled,
                terms,
                privacy,
                notice,
                longest,
                horizon,
                defaultMax,
                List.copyOf(notify),
                List.copyOf(origins),
                retention,
                depositCap);
        return Transactions.call(() -> {
            periods.setStationDays(stationId, longest);
            return repository.save(written);
        });
    }

    /**
     * Opens or closes a station's public rental and leaves every other rental setting as it was.
     *
     * @param stationId the station
     * @param open      whether the rental is open
     * @throws dev.chojo.ember.api.refusal.RefusalResponse when opening at a station that cannot send mail
     */
    public void setOpen(int stationId, boolean open) {
        if (open && !mail.canStationSend(stationId)) throw FederationRefusal.LENDING_RENTAL_CANNOT_SEND.raise();
        if (repository.setEnabled(stationId, open)) return;
        repository.save(settings(stationId).withEnabled(open));
    }

    /**
     * Whether a station can open its public rental now, which is whether it can send mail.
     *
     * @param stationId the station
     * @return whether it can
     */
    public boolean canOpen(int stationId) {
        return mail.canStationSend(stationId);
    }

    /**
     * The most days a station may keep its guests: the instance's setting.
     *
     * @return the days
     */
    public int longestRetentionDays() {
        return config.guestRetentionDays();
    }

    /** The questions a station asks its guests, in their order. */
    public List<RentalField> fields(int stationId) {
        return repository.fields(stationId);
    }

    /**
     * Adds a question for guests.
     *
     * @return the question as stored
     */
    public RentalField addField(int stationId, FieldChange change) {
        return repository.addField(stationId, nameOf(change), typeOf(change), configOf(change), change.required());
    }

    /** Rewrites a question for guests of the station. */
    public void updateField(int stationId, int fieldId, FieldChange change) {
        if (!repository.updateField(
                stationId, fieldId, nameOf(change), typeOf(change), configOf(change), change.required())) {
            throw FederationRefusal.LENDING_RENTAL_FIELD_NOT_HERE.raise();
        }
    }

    /** Removes a question for guests of the station. */
    public void deleteField(int stationId, int fieldId) {
        if (!repository.deleteField(stationId, fieldId)) throw FederationRefusal.LENDING_RENTAL_FIELD_NOT_HERE.raise();
    }

    /** Writes the order of the station's questions for guests, all or nothing. */
    public void reorderFields(int stationId, List<Integer> fieldIds) {
        if (fieldIds.size() > repository.fields(stationId).size()) {
            throw FederationRefusal.LENDING_RENTAL_SETTING_INVALID.raise();
        }
        Transactions.run(() -> repository.reorder(stationId, fieldIds));
    }

    /**
     * Checks a guest's answers against the station's questions and returns them as they are stored: each answer
     * with its question's id and text as asked, only for questions the station asks, the required ones answered.
     * Keeping the text with the answer keeps it readable when the question is reworded or deleted later, and
     * after a station move gives the question a new id.
     *
     * @param stationId the station
     * @param answers   the answers by question id
     * @return the answers as JSON, a list of question id, question and answer
     * @throws dev.chojo.ember.api.refusal.RefusalResponse when an answer is missing or does not fit its question
     */
    public String checkedAnswers(int stationId, @Nullable Map<Integer, String> answers) {
        var given = Objects.requireNonNullElse(answers, Map.<Integer, String>of());
        var kept = new ArrayList<GivenAnswer>();
        for (var field : repository.fields(stationId)) {
            String answer = given.get(field.id());
            if (QuestionCheck.answer(field.question(), answer).isPresent()) {
                throw FederationRefusal.LENDING_RENTAL_ANSWER_INVALID.raise();
            }
            if (answer != null && !answer.isBlank())
                kept.add(new GivenAnswer(field.id(), field.name(), answer.strip()));
        }
        return QuestionConfigs.toJson(kept);
    }

    /**
     * One answer of a guest as stored, with the question as it was asked.
     *
     * @param fieldId  the question's id when it was asked
     * @param question the question's text when it was asked
     * @param answer   the answer
     */
    public record GivenAnswer(int fieldId, String question, String answer) {}

    private static String nameOf(FieldChange change) {
        String name = Objects.requireNonNullElse(change.name(), "").strip();
        if (name.isEmpty() || name.length() > MAX_NAME) throw FederationRefusal.LENDING_RENTAL_SETTING_INVALID.raise();
        return name;
    }

    private static FieldType typeOf(FieldChange change) {
        FieldType type = change.fieldType();
        if (type == null || !FieldTypes.RENTAL.contains(type)) {
            throw FederationRefusal.LENDING_RENTAL_FIELD_TYPE_NOT_OFFERED.raise();
        }
        return type;
    }

    private static RentalField.Config configOf(FieldChange change) {
        List<String> given = change.options();
        List<String> options = null;
        if (given != null) {
            var kept = new ArrayList<String>();
            for (String option : given) {
                if (option != null && !option.isBlank()) kept.add(option.strip());
            }
            options = List.copyOf(kept);
        }
        if (change.fieldType() == FieldType.CHOICE && (options == null || options.isEmpty())) {
            throw FederationRefusal.LENDING_RENTAL_SETTING_INVALID.raise();
        }
        return new RentalField.Config(options, blankToNull(change.placeholder()));
    }

    private static boolean portFits(String origin) {
        int colon = origin.lastIndexOf(':');
        if (colon <= "https:".length()) return true;
        int port = Integer.parseInt(origin.substring(colon + 1));
        return port >= 1 && port <= 65_535;
    }

    private static int within(@Nullable Integer value, int fallback, int min, int max) {
        int read = value == null ? fallback : value;
        if (read < min || read > max) throw FederationRefusal.LENDING_RENTAL_SETTING_INVALID.raise();
        return read;
    }

    private static @Nullable String blankToNull(@Nullable String text) {
        return text == null || text.isBlank() ? null : text.strip();
    }

    /**
     * The rental settings as written on the settings page.
     *
     * @param enabled              whether the public rental is open
     * @param termsText            the rental terms
     * @param privacyLink          a privacy notice, or {@code null} for the instance's
     * @param noticeDays           days of notice at least
     * @param longestDays          days one loan of the station lasts at most, for all lending
     * @param horizonMonths        months ahead guests may ask
     * @param defaultMaxPerRequest the maximum per request without a public maximum
     * @param notifyMemberIds      the members told of new requests, empty for the lending managers
     * @param embedOrigins         the sites allowed to frame the rental
     * @param guestRetentionDays   days guests are kept, {@code null} for the instance's
     * @param depositCapCents      the most deposit one loan to a guest asks, in cents, {@code null} for no cap
     */
    public record SettingsChange(
            @Nullable Boolean enabled,
            @Nullable String termsText,
            @Nullable String privacyLink,
            @Nullable Integer noticeDays,
            @Nullable Integer longestDays,
            @Nullable Integer horizonMonths,
            @Nullable Integer defaultMaxPerRequest,
            @Nullable List<Integer> notifyMemberIds,
            @Nullable List<String> embedOrigins,
            @Nullable Integer guestRetentionDays,
            @Nullable Integer depositCapCents) {}

    /**
     * A question for guests as written on the settings page.
     *
     * @param name        the question
     * @param fieldType   what kind of answer it takes
     * @param options     the choices of a choice question
     * @param placeholder the hint in an empty answer
     * @param required    whether it has to be answered
     */
    public record FieldChange(
            @Nullable String name,
            @Nullable FieldType fieldType,
            @Nullable List<String> options,
            @Nullable String placeholder,
            boolean required) {}
}
