/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.events.service;

import dev.chojo.ember.feature.events.entity.AppointmentField;
import dev.chojo.ember.feature.events.entity.StationEvent;
import dev.chojo.ember.feature.events.repository.EventFieldRepository;
import dev.chojo.ember.feature.members.repository.StationMemberRepository;
import dev.chojo.ember.feature.question.FieldType;
import dev.chojo.ember.feature.question.QuestionText;
import dev.chojo.ember.feature.question.QuestionValues;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.jspecify.annotations.Nullable;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.NavigableSet;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.BiFunction;

/**
 * Finds the appointments a text typed into the search stands in: in the name, the description or the
 * answer of a field, whether the appointment carries the field itself or takes it over from its event
 * group.
 *
 * <p>An answer is matched the way it is shown, members by name and a date as a day. A yes or no is not
 * searched, since every ticked field would answer to the same word.
 */
@Singleton
public class EventSearch {
    private static final String LANGUAGE = "de";

    private final EventFieldRepository fields;
    private final StationMemberRepository members;

    @Inject
    public EventSearch(EventFieldRepository fields, StationMemberRepository members) {
        this.fields = fields;
        this.members = members;
    }

    /**
     * What a search found.
     *
     * @param events the appointments, in the order they were handed in
     * @param onlyOn the dates found, for an appointment found by nothing but the answers some of its dates
     *               carry; an appointment missing here is found on every date
     */
    public record Found(List<StationEvent> events, Map<Integer, NavigableSet<LocalDate>> onlyOn) {

        /**
         * Narrows a walk forward through the dates of the appointments to the dates found.
         *
         * @param next the first date of an appointment on or after a day
         * @return the first of them that was found
         */
        BiFunction<StationEvent, LocalDate, Optional<LocalDate>> forward(
                BiFunction<StationEvent, LocalDate, Optional<LocalDate>> next) {
            return narrowed(next, NavigableSet::ceiling, NavigableSet::higher);
        }

        /**
         * Narrows a walk back through the dates of the appointments to the dates found.
         *
         * @param previous the last date of an appointment on or before a day
         * @return the last of them that was found
         */
        BiFunction<StationEvent, LocalDate, Optional<LocalDate>> backward(
                BiFunction<StationEvent, LocalDate, Optional<LocalDate>> previous) {
            return narrowed(previous, NavigableSet::floor, NavigableSet::lower);
        }

        private BiFunction<StationEvent, LocalDate, Optional<LocalDate>> narrowed(
                BiFunction<StationEvent, LocalDate, Optional<LocalDate>> walk, Step nearest, Step beyond) {
            return (event, day) -> {
                var dates = onlyOn.get(event.id());
                if (dates == null) return walk.apply(event, day);
                LocalDate date = nearest.from(dates, day);
                while (date != null) {
                    var occurrence = walk.apply(event, date);
                    if (occurrence.filter(date::equals).isPresent()) return occurrence;
                    date = beyond.from(dates, date);
                }
                return Optional.empty();
            };
        }
    }

    /** One step through the dates found, null where there is none further on. */
    @FunctionalInterface
    private interface Step {
        @Nullable
        LocalDate from(NavigableSet<LocalDate> dates, LocalDate day);
    }

    /**
     * @param events the appointments to search
     * @param asked  the text typed, null or blank to find them all
     * @return the appointments it stands in
     */
    public Found find(List<StationEvent> events, @Nullable String asked) {
        if (asked == null || asked.isBlank()) return new Found(events, Map.of());
        String text = asked.strip().toLowerCase(Locale.ROOT);

        var always = new HashSet<Integer>();
        var unmatched = new ArrayList<Integer>();
        for (var event : events) {
            if (contains(event.name(), text) || contains(event.description(), text)) always.add(event.id());
            else unmatched.add(event.id());
        }

        var onlyOn = new HashMap<Integer, NavigableSet<LocalDate>>();
        for (var answer : matching(answersOf(unmatched), text)) {
            int eventId = answer.field().eventId();
            LocalDate date = answer.date();
            if (date == null) always.add(eventId);
            else onlyOn.computeIfAbsent(eventId, _ -> new TreeSet<>()).add(date);
        }
        onlyOn.keySet().removeAll(always);

        var found = events.stream()
                .filter(event -> always.contains(event.id()) || onlyOn.containsKey(event.id()))
                .toList();
        return new Found(found, onlyOn);
    }

    private static boolean contains(@Nullable String content, String text) {
        return content != null && content.toLowerCase(Locale.ROOT).contains(text);
    }

    /** Every answer the appointments show, a group's field left out where an own one replaces it. */
    private List<EventFieldRepository.Answer> answersOf(List<Integer> eventIds) {
        if (eventIds.isEmpty()) return List.of();
        var answers = new ArrayList<>(fields.findAnswers(eventIds));
        var inherited = fields.findInherited(eventIds, false);
        if (inherited.isEmpty()) return answers;
        var ownNames = fields.findOwnNames(eventIds);
        var byEvent = new HashMap<Integer, List<AppointmentField>>();
        for (var field : inherited) {
            byEvent.computeIfAbsent(field.eventId(), _ -> new ArrayList<>()).add(field);
        }
        byEvent.forEach((eventId, handedDown) ->
                AppointmentField.shown(List.of(), handedDown, ownNames.getOrDefault(eventId, Set.of())).stream()
                        .map(field -> new EventFieldRepository.Answer(field, null))
                        .forEach(answers::add));
        return answers;
    }

    private List<EventFieldRepository.Answer> matching(List<EventFieldRepository.Answer> answers, String text) {
        var named = answers.stream()
                .map(EventFieldRepository.Answer::field)
                .filter(field -> field.fieldType().namesMembers())
                .flatMap(field -> QuestionValues.memberIds(field.value()).stream())
                .distinct()
                .toList();
        var names = members.findDisplayNames(named);
        return answers.stream()
                .filter(answer -> contains(shown(answer.field(), names), text))
                .toList();
    }

    private static String shown(AppointmentField field, Map<Integer, String> names) {
        if (field.fieldType() == FieldType.BOOLEAN) return "";
        return QuestionText.format(
                field.fieldType(), field.value(), names, LANGUAGE, QuestionText.UnknownMember.LEFT_OUT);
    }
}
