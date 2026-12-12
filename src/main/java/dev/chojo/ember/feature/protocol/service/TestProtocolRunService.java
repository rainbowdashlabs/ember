/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.protocol.service;

import dev.chojo.ember.api.auth.StationUserType;
import dev.chojo.ember.api.refusal.TestProtocolRefusal;
import dev.chojo.ember.feature.account.repository.AccountRepository;
import dev.chojo.ember.feature.members.entity.NameParts;
import dev.chojo.ember.feature.members.entity.StationMember;
import dev.chojo.ember.feature.members.repository.StationMemberRepository;
import dev.chojo.ember.feature.members.service.PrivateTags;
import dev.chojo.ember.feature.protocol.entity.TestProtocolRun;
import dev.chojo.ember.feature.restriction.RestrictionAudience;
import dev.chojo.ember.feature.restriction.RestrictionMember;
import dev.chojo.ember.feature.restriction.RestrictionMode;
import dev.chojo.ember.feature.restriction.repository.RestrictionRepository;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.time.LocalDate;
import java.util.List;
import java.util.Objects;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

/**
 * Starting a test run with the members it is for, and handing a finished run out as files.
 */
@Singleton
public class TestProtocolRunService {
    private static final Logger log = LoggerFactory.getLogger(TestProtocolRunService.class);

    private final TestProtocolService protocols;
    private final TestProtocolPdfService pdfs;
    private final StationMemberRepository members;
    private final RestrictionRepository restrictions;
    private final AccountRepository accounts;
    private final PrivateTags privateTags;

    @Inject
    public TestProtocolRunService(
            TestProtocolService protocols,
            TestProtocolPdfService pdfs,
            StationMemberRepository members,
            RestrictionRepository restrictions,
            AccountRepository accounts,
            PrivateTags privateTags) {
        this.protocols = protocols;
        this.pdfs = pdfs;
        this.members = members;
        this.restrictions = restrictions;
        this.accounts = accounts;
        this.privateTags = privateTags;
    }

    /**
     * Starts a run of a protocol and fills it with the members the request names, directly or
     * through a kind of member, a group or a tag.
     *
     * <p>Members named one by one are always tested. The kinds, groups and tags combine by the
     * request's mode: with {@link RestrictionMode#OR} one match is enough, with
     * {@link RestrictionMode#AND} each of them named needs one. A request without a mode reads as
     * {@link RestrictionMode#OR}. Only current members of the station starting the run are taken,
     * so a group or tag of another station adds nobody.
     *
     * @param protocolId the protocol, already checked to belong to the station
     * @param stationId  the station starting the run
     * @param createdBy  the member starting it
     */
    public TestProtocolRun start(int protocolId, int stationId, int createdBy, ProtocolRunRequest request) {
        privateTags.requireChoosable(orEmpty(request.tagIds()));
        var run = protocols.createRun(
                protocolId,
                stationId,
                request.name(),
                Objects.requireNonNullElseGet(request.testDate(), LocalDate::now),
                createdBy);
        fill(run.id(), stationId, request.audience());
        return run;
    }

    /**
     * Adds members to a run that is still open, chosen the same way as when it was started. Members
     * already on the run stay as they are.
     *
     * @param run       the run, already checked to belong to the station
     * @param stationId the station holding the run
     */
    public void addMembers(TestProtocolRun run, int stationId, RunAudience audience) {
        requireOpen(run);
        privateTags.requireChoosable(orEmpty(audience.tagIds()));
        fill(run.id(), stationId, audience);
    }

    /**
     * Takes a member off a run that is still open, together with everything recorded for them on it.
     *
     * @param run the run, already checked to belong to the station
     */
    public void removeMember(TestProtocolRun run, int memberId) {
        requireOpen(run);
        protocols.removeRunMember(run.id(), memberId);
    }

    private static void requireOpen(TestProtocolRun run) {
        if (run.status() == TestProtocolRun.RunStatus.CLOSED) {
            throw TestProtocolRefusal.PROTOCOL_RUN_CLOSED_FOR_MEMBERS.raise();
        }
    }

    private void fill(int runId, int stationId, RunAudience request) {
        var audience = new RestrictionAudience(
                orEmpty(request.userTypes()).stream()
                        .map(StationUserType::valueOf)
                        .toList(),
                orEmpty(request.groupIds()),
                orEmpty(request.tagIds()),
                orEmpty(request.memberIds()),
                Objects.requireNonNullElse(request.mode(), RestrictionMode.OR));
        if (audience.namesNobody()) return;
        var chosen = restrictions.findStationMembers(stationId).stream()
                .filter(audience::includes)
                .map(RestrictionMember::memberId)
                .toList();
        if (!chosen.isEmpty()) protocols.addRunMembers(runId, chosen);
    }

    private static <T> List<T> orEmpty(@Nullable List<T> list) {
        return list == null ? List.of() : list;
    }

    /**
     * What a member's sheet is called: their display name, or their official name where they have
     * none, stripped to what a file name may carry.
     */
    public String memberFileName(int memberId) {
        return members.findById(memberId)
                .map(member -> fileName(member, memberId))
                .orElse("Member_" + memberId);
    }

    private String fileName(StationMember member, int memberId) {
        String name = member.displayName();
        if (name == null || name.isBlank()) {
            Integer accountId = member.accountId();
            name = accountId == null
                    ? "Member_" + memberId
                    : accounts.findById(accountId)
                            .map(account -> NameParts.of(account).official())
                            .orElse("Member_" + memberId);
        }
        return name.replaceAll("[^a-zA-ZäöüÄÖÜß0-9 _-]", "");
    }

    /**
     * Every sheet of a run and its evaluation table, as one archive.
     *
     * @param run          the run, already checked to belong to the caller's station
     * @param protocolName the protocol the run is of
     */
    public byte[] archive(TestProtocolRun run, String protocolName) {
        try (var bytes = new ByteArrayOutputStream();
                var zip = new ZipOutputStream(bytes)) {
            add(zip, "Auswertung.pdf", pdfs.exportEvaluationTable(run.id(), protocolName, run.testDate()));
            for (var member : protocols.findRunMembers(run.id())) {
                add(
                        zip,
                        memberFileName(member.memberId()) + ".pdf",
                        pdfs.exportRunMember(run.id(), member.memberId(), protocolName, run.testDate()));
            }
            zip.finish();
            return bytes.toByteArray();
        } catch (IOException | RuntimeException e) {
            log.error("Test protocol export failed", e);
            throw TestProtocolRefusal.PROTOCOL_RUN_NOT_EXPORTED.raise();
        }
    }

    private static void add(ZipOutputStream zip, String name, byte[] content) throws IOException {
        zip.putNextEntry(new ZipEntry(name));
        zip.write(content);
        zip.closeEntry();
    }

    /**
     * A run as it is started or renamed. Renaming reads only the name and the date.
     *
     * @param testDate the day of the test, or {@code null} for today
     * @param memberIds the members to test, or {@code null} for none named directly
     * @param userTypes the kinds of member whose members are tested, or {@code null} for none
     * @param groupIds the groups whose members are tested, or {@code null} for none
     * @param tagIds the tags whose members are tested, or {@code null} for none
     * @param mode whether a member needs every kind, group and tag named or one of them, or
     *     {@code null} for one of them
     */
    public record ProtocolRunRequest(
            String name,
            @Nullable LocalDate testDate,
            @Nullable List<Integer> memberIds,
            @Nullable List<String> userTypes,
            @Nullable List<Integer> groupIds,
            @Nullable List<Integer> tagIds,
            @Nullable RestrictionMode mode) {

        /** The members this request names to be tested. */
        public RunAudience audience() {
            return new RunAudience(memberIds, userTypes, groupIds, tagIds, mode);
        }
    }

    /**
     * Members to put on a run: named one by one, and through kinds of member, groups and tags that
     * combine by the mode.
     *
     * @param memberIds the members to test, or {@code null} for none named directly
     * @param userTypes the kinds of member whose members are tested, or {@code null} for none
     * @param groupIds the groups whose members are tested, or {@code null} for none
     * @param tagIds the tags whose members are tested, or {@code null} for none
     * @param mode whether a member needs every kind, group and tag named or one of them, or
     *     {@code null} for one of them
     */
    public record RunAudience(
            @Nullable List<Integer> memberIds,
            @Nullable List<String> userTypes,
            @Nullable List<Integer> groupIds,
            @Nullable List<Integer> tagIds,
            @Nullable RestrictionMode mode) {}
}
