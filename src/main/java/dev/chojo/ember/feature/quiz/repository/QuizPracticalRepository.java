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

    /** Waives the test's practical part for a member; waiving it twice changes nothing. */
    public void exempt(int testId, int memberId) {
        query("""
                        INSERT INTO quiz_test_practical_exemption(test_id, member_id)
                        VALUES (:test_id, :member_id)
                        ON CONFLICT DO NOTHING;""")
                .single(call().bind("test_id", testId).bind("member_id", memberId))
                .insert();
    }

    /**
     * Asks the practical part of a member again.
     *
     * @return whether it was waived for them before
     */
    public boolean dropExemption(int testId, int memberId) {
        return query("DELETE FROM quiz_test_practical_exemption WHERE test_id = :test_id AND member_id = :member_id;")
                .single(call().bind("test_id", testId).bind("member_id", memberId))
                .delete()
                .changed();
    }

    /** The members the test's practical part is waived for. */
    public Set<Integer> findExemptMembers(int testId) {
        return new HashSet<>(query("SELECT member_id FROM quiz_test_practical_exemption WHERE test_id = :test_id;")
                .single(call().bind("test_id", testId))
                .map(row -> row.getInt("member_id"))
                .all());
    }

    /** Whether the test's practical part is waived for the member. */
    public boolean isExempt(int testId, int memberId) {
        return query("""
                        SELECT EXISTS (SELECT 1 FROM quiz_test_practical_exemption
                                       WHERE test_id = :test_id AND member_id = :member_id) AS exempt;""")
                .single(call().bind("test_id", testId).bind("member_id", memberId))
                .map(row -> row.getBoolean("exempt"))
                .first()
                .orElse(false);
    }

    /** Lets go of the run entry a member's attempt at the test counts, once their practical part is waived. */
    public void unlinkRunMember(int testId, int memberId) {
        query("""
                        UPDATE quiz_test_attempt SET run_member_id = NULL
                         WHERE test_id = :test_id AND member_id = :member_id AND run_member_id IS NOT NULL;""")
                .single(call().bind("test_id", testId).bind("member_id", memberId))
                .update();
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

    /**
     * How many tests count the entries of a run.
     *
     * @param runId the run
     * @return the number of tests naming it as their practical part
     */
    public int countTestsOfRun(int runId) {
        return query("SELECT count(*) AS cnt FROM quiz_test WHERE run_id = :run_id;")
                .single(call().bind("run_id", runId))
                .map(row -> row.getInt("cnt"))
                .first()
                .orElse(0);
    }
}
