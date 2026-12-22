/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.agent.repository;

import dev.chojo.ember.feature.agent.entity.AgentLimit;
import dev.chojo.ember.feature.agent.entity.AgentRunStatus;
import dev.chojo.ember.feature.agent.entity.AgentStepKind;
import dev.chojo.ember.feature.agent.entity.AgentToolset;
import dev.chojo.ember.feature.agent.entity.AgentUsage;
import dev.chojo.ember.feature.members.entity.StationMember;
import dev.chojo.ember.feature.quiz.entity.AiVendor;
import dev.chojo.ember.feature.station.entity.Station;
import dev.chojo.ember.repository.RepositoryTestBase;
import dev.chojo.ember.util.Json;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

import static de.chojo.sadu.queries.api.call.Call.call;
import static de.chojo.sadu.queries.api.query.Query.query;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AgentRunRepositoryTest extends RepositoryTestBase {
    private static final AgentRunRepository repository = new AgentRunRepository();
    private static Station station;
    private static int accountCounter;

    @BeforeAll
    static void setup() {
        station = stationRepo.create("AgentRunStation");
    }

    private static StationMember newMember() {
        var account = accountRepo.create("agent-run-" + (++accountCounter) + "@test.com", "Agent", "Läufer");
        return stationMemberRepo.create(station.id(), account.id());
    }

    private static int start(StationMember member) {
        return repository
                .insert(
                        station.id(),
                        member.id(),
                        AgentToolset.QUESTIONS,
                        Json.MAPPER.createObjectNode().put("topic", "Atemschutz"),
                        AiVendor.CLAUDE,
                        "claude-test")
                .orElseThrow()
                .id();
    }

    @Test
    void aStartedRunIsReadBackAsGoing() {
        var member = newMember();
        int id = start(member);

        var run = repository.find(id).orElseThrow();

        assertEquals(station.id(), run.stationId());
        assertEquals(member.id(), run.memberId());
        assertEquals(AgentToolset.QUESTIONS, run.toolset());
        assertEquals("Atemschutz", run.input().path("topic").asString());
        assertEquals(AiVendor.CLAUDE, run.vendor());
        assertEquals("claude-test", run.model());
        assertEquals(AgentRunStatus.RUNNING, run.status());
        assertTrue(run.limits().isEmpty());
        assertNull(run.finishedAt());
    }

    @Test
    void aMemberHasOneRunGoingAtATime() {
        var member = newMember();
        int first = start(member);

        var second = repository.insert(
                station.id(),
                member.id(),
                AgentToolset.QUESTIONS,
                Json.MAPPER.createObjectNode(),
                AiVendor.OPENAI,
                "gpt");
        assertTrue(second.isEmpty());

        assertTrue(repository.finish(first, AgentRunStatus.FINISHED, Set.of(), "done"));
        assertFalse(repository.finish(first, AgentRunStatus.STOPPED, Set.of(), "again"));
        assertTrue(repository
                .insert(
                        station.id(),
                        member.id(),
                        AgentToolset.QUESTIONS,
                        Json.MAPPER.createObjectNode(),
                        AiVendor.OPENAI,
                        "gpt")
                .isPresent());
    }

    @Test
    void aFinishedRunKeepsItsEndAndLimits() {
        int id = start(newMember());

        repository.finish(id, AgentRunStatus.CUT_SHORT, EnumSet.of(AgentLimit.TURNS, AgentLimit.READING), "short");

        var run = repository.find(id).orElseThrow();
        assertEquals(AgentRunStatus.CUT_SHORT, run.status());
        assertEquals(EnumSet.of(AgentLimit.TURNS, AgentLimit.READING), run.limits());
        assertEquals("short", run.summary());
        assertNotNull(run.finishedAt());
    }

    @Test
    void stepsAreNumberedInOrderAndReadAfterAPosition() {
        int id = start(newMember());
        repository.appendStep(
                id, AgentStepKind.THOUGHT, null, Json.MAPPER.createObjectNode().put("text", "a"));
        repository.appendStep(
                id,
                AgentStepKind.TOOL_CALL,
                "wiki_search",
                Json.MAPPER.createObjectNode().put("query", "b"));
        repository.appendStep(
                id,
                AgentStepKind.TOOL_RESULT,
                "wiki_search",
                Json.MAPPER.createObjectNode().put("hits", 3));

        var all = repository.steps(id, 0);
        var later = repository.steps(id, 1);

        assertEquals(List.of(1, 2, 3), all.stream().map(step -> step.position()).toList());
        assertEquals(AgentStepKind.THOUGHT, all.getFirst().kind());
        assertNull(all.getFirst().tool());
        assertEquals(2, later.size());
        assertEquals("wiki_search", later.getFirst().tool());
        assertEquals(3, later.getLast().details().path("hits").asInt());
    }

    @Test
    void usageIsAddedToTheRunAndTheStationsMonth() {
        var otherStation = stationRepo.create("AgentUsageStation");
        var account = accountRepo.create("agent-usage@test.com", "Agent", "Zähler");
        var member = stationMemberRepo.create(otherStation.id(), account.id());
        int id = repository
                .insert(
                        otherStation.id(),
                        member.id(),
                        AgentToolset.QUESTIONS,
                        Json.MAPPER.createObjectNode(),
                        AiVendor.GEMINI,
                        "g")
                .orElseThrow()
                .id();

        repository.addUsage(id, 100, 20);
        repository.addUsage(id, 50, 5);

        var run = repository.find(id).orElseThrow();
        assertEquals(150, run.inputTokens());
        assertEquals(25, run.outputTokens());
        var usage = repository.usage(otherStation.id(), 12);
        assertEquals(1, usage.size());
        assertEquals(currentMonthOfTheDatabase(), usage.getFirst().month());
        assertEquals(1, usage.getFirst().runs());
        assertEquals(150, usage.getFirst().inputTokens());
        assertEquals(25, usage.getFirst().outputTokens());
        assertEquals(AgentToolset.QUESTIONS, usage.getFirst().toolset());
        assertEquals(member.id(), usage.getFirst().memberId());
        assertEquals("Agent Zähler", usage.getFirst().memberName());
    }

    @Test
    void aMemberWhoLeftKeepsTheNameFrozenOnLeaving() {
        var otherStation = stationRepo.create("AgentUsageLeftStation");
        var member = stationMemberRepo.create(
                otherStation.id(),
                accountRepo
                        .create("agent-usage-left@test.com", "Alte", "Person")
                        .id());
        int id = repository
                .insert(
                        otherStation.id(),
                        member.id(),
                        AgentToolset.QUESTIONS,
                        Json.MAPPER.createObjectNode(),
                        AiVendor.GEMINI,
                        "g")
                .orElseThrow()
                .id();
        repository.finish(id, AgentRunStatus.FINISHED, Set.of(), "");

        query("UPDATE station_member SET account_id = NULL, display_name = 'Ehemalige Person' WHERE id = :id;")
                .single(call().bind("id", member.id()))
                .update();

        assertEquals(
                "Ehemalige Person",
                repository.usage(otherStation.id(), 12).getFirst().memberName());
    }

    @Test
    void usageIsKeptPerKindOfTaskAndMemberAndOutlivesTheMember() {
        var otherStation = stationRepo.create("AgentUsageSplitStation");
        var first = stationMemberRepo.create(
                otherStation.id(),
                accountRepo.create("agent-usage-a@test.com", "Erste", "Person").id());
        var second = stationMemberRepo.create(
                otherStation.id(),
                accountRepo.create("agent-usage-b@test.com", "Zweite", "Person").id());
        for (var member : List.of(first, second)) {
            int id = repository
                    .insert(
                            otherStation.id(),
                            member.id(),
                            AgentToolset.WIKI,
                            Json.MAPPER.createObjectNode(),
                            AiVendor.GEMINI,
                            "g")
                    .orElseThrow()
                    .id();
            repository.addUsage(id, 10, 1);
            repository.finish(id, AgentRunStatus.FINISHED, Set.of(), "");
        }

        stationMemberRepo.delete(second.id());

        var usage = repository.usage(otherStation.id(), 12);
        assertEquals(2, usage.size());
        assertEquals(20, usage.stream().mapToLong(AgentUsage::inputTokens).sum());
        assertTrue(usage.stream().anyMatch(row -> row.memberId() == second.id() && row.memberName() == null));
    }

    @Test
    void aMembersRunsAreListedNewestFirst() {
        var member = newMember();
        int first = start(member);
        repository.finish(first, AgentRunStatus.FINISHED, Set.of(), "");
        int second = start(member);

        var listed = repository.listByMember(member.id(), 10);

        assertEquals(
                List.of(second, first), listed.stream().map(run -> run.id()).toList());
        assertEquals(1, repository.listByMember(member.id(), 1).size());
    }

    @Test
    void runsNobodyWorksOnAreMarkedBrokenOff() {
        int left = start(newMember());
        int going = start(newMember());

        int marked = repository.markBrokenOff(Set.of(going));

        assertTrue(marked >= 1);
        assertEquals(
                AgentRunStatus.BROKEN_OFF, repository.find(left).orElseThrow().status());
        assertEquals(
                AgentRunStatus.RUNNING, repository.find(going).orElseThrow().status());
        repository.markBrokenOff(Set.of());
        assertEquals(
                AgentRunStatus.BROKEN_OFF, repository.find(going).orElseThrow().status());
    }

    @Test
    void oldRunsThatEndedAreDeletedWithTheirSteps() {
        int ended = start(newMember());
        repository.appendStep(ended, AgentStepKind.THOUGHT, null, Json.MAPPER.createObjectNode());
        repository.finish(ended, AgentRunStatus.FINISHED, Set.of(), "");
        backdate(ended, Duration.ofDays(31));
        int going = start(newMember());
        backdate(going, Duration.ofDays(31));

        repository.deleteEndedBefore(Instant.now().minus(Duration.ofDays(30)));

        assertTrue(repository.find(ended).isEmpty());
        assertTrue(repository.steps(ended, 0).isEmpty());
        assertTrue(repository.find(going).isPresent());
    }

    @Test
    void aRunGoesWithItsMember() {
        var member = newMember();
        int id = start(member);

        stationMemberRepo.delete(member.id());

        assertTrue(repository.find(id).isEmpty());
    }

    private static LocalDate currentMonthOfTheDatabase() {
        return query("SELECT date_trunc('month', now())::DATE AS month;")
                .single()
                .map(row -> row.getObject("month", LocalDate.class))
                .first()
                .orElseThrow();
    }

    private static void backdate(int runId, Duration by) {
        query("UPDATE agent_run SET started_at = started_at - :by::INTERVAL WHERE id = :id;")
                .single(call().bind("by", by.toSeconds() + " seconds").bind("id", runId))
                .update();
    }
}
