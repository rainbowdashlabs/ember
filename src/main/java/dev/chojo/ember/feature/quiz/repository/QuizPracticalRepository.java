/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.quiz.repository;

import dev.chojo.ember.feature.quiz.entity.RunAttempt;
import dev.chojo.ember.feature.quiz.entity.TestPractical;
import jakarta.inject.Singleton;
import org.jspecify.annotations.Nullable;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import static de.chojo.sadu.queries.api.call.Call.call;
import static de.chojo.sadu.queries.api.query.Query.query;

/**
 * The practical part of quiz tests: the protocol run a test names, and the run entry each attempt counts.
 */
@Singleton
public class QuizPracticalRepository {

    public TestPractical findPractical(int testId) {
        return query("SELECT run_id, pass_threshold FROM quiz_test WHERE id = :id;")
                .single(call().bind("id", testId))
                .map(TestPractical.map())
                .first()
                .orElse(new TestPractical(null, null));
    }

    public boolean setPractical(int testId, @Nullable Integer runId, @Nullable Integer passThreshold) {
        return query("UPDATE quiz_test SET run_id = :run_id, pass_threshold = :pass_threshold WHERE id = :id;")
                .single(call().bind("id", testId).bind("run_id", runId).bind("pass_threshold", passThreshold))
                .update()
                .changed();
    }

    public Optional<Integer> findRunMember(int attemptId) {
        return query("SELECT run_member_id FROM quiz_test_attempt WHERE id = :id AND run_member_id IS NOT NULL;")
                .single(call().bind("id", attemptId))
                .map(row -> row.getInt("run_member_id"))
                .first();
    }

    public Optional<Integer> findAttemptOfRunMember(int runMemberId) {
        return query("SELECT id FROM quiz_test_attempt WHERE run_member_id = :run_member_id;")
                .single(call().bind("run_member_id", runMemberId))
                .map(row -> row.getInt("id"))
                .first();
    }

    /**
     * Counts a run entry into an attempt, unless another attempt counts it already.
     *
     * @return whether the attempt now counts it
     */
    public boolean linkRunMember(int attemptId, int runMemberId) {
        return query("""
                        UPDATE quiz_test_attempt SET run_member_id = :run_member_id
                         WHERE id = :id
                           AND NOT EXISTS (SELECT 1 FROM quiz_test_attempt WHERE run_member_id = :run_member_id);""")
                .single(call().bind("id", attemptId).bind("run_member_id", runMemberId))
                .update()
                .changed();
    }

    /**
     * Lets go of the run entries the attempts of a test count, when the test names another run.
     *
     * @return how many attempts counted one
     */
    public int unlinkRunMembers(int testId) {
        return query(
                        "UPDATE quiz_test_attempt SET run_member_id = NULL WHERE test_id = :test_id AND run_member_id IS NOT NULL;")
                .single(call().bind("test_id", testId))
                .update()
                .rows();
    }

    /**
     * The attempts that count an entry of a protocol run, for the run's own list.
     */
    public List<RunAttempt> findAttemptsOfRun(int runId) {
        return query("""
                        SELECT a.id AS attempt_id, a.test_id, m.member_id
                          FROM quiz_test_attempt a
                          JOIN test_protocol_run_member m ON m.id = a.run_member_id
                         WHERE m.run_id = :run_id;""")
                .single(call().bind("run_id", runId))
                .map(row -> new RunAttempt(row.getInt("member_id"), row.getInt("test_id"), row.getInt("attempt_id")))
                .all();
    }

    /**
     * The run entry each attempt of a test counts, by attempt id; attempts counting none are left out.
     */
    public Map<Integer, Integer> findRunMembersOfTest(int testId) {
        var linked = new HashMap<Integer, Integer>();
        query("SELECT id, run_member_id FROM quiz_test_attempt WHERE test_id = :test_id AND run_member_id IS NOT NULL;")
                .single(call().bind("test_id", testId))
                .map(row -> Map.entry(row.getInt("id"), row.getInt("run_member_id")))
                .all()
                .forEach(entry -> linked.put(entry.getKey(), entry.getValue()));
        return linked;
    }

    /**
     * The entries of a run that some attempt counts, of any test.
     */
    public Set<Integer> findCountedRunMembers(int runId) {
        return new HashSet<>(query("""
                        SELECT a.run_member_id
                          FROM quiz_test_attempt a
                          JOIN test_protocol_run_member m ON m.id = a.run_member_id
                         WHERE m.run_id = :run_id;""")
                .single(call().bind("run_id", runId))
                .map(row -> row.getInt("run_member_id"))
                .all());
    }

    public int countLinkedAttempts(int testId) {
        return query(
                        "SELECT count(*) AS cnt FROM quiz_test_attempt WHERE test_id = :test_id AND run_member_id IS NOT NULL;")
                .single(call().bind("test_id", testId))
                .map(row -> row.getInt("cnt"))
                .first()
                .orElse(0);
    }
}
