/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */

/**
 * Formulas people write: a score for a waiting list, the condition that ticks a box on a form, a text a
 * template prints only for some members.
 *
 * <p>A formula is parsed once into a tree and evaluated against values looked up by name, so a value is
 * never pasted into the text of the formula and cannot change what it means. How a name is written is up
 * to the caller ({@link dev.chojo.ember.util.formula.ReferenceSyntax}); everything else, the operators,
 * the functions and what counts as empty, is the same wherever a formula is written.
 */
@NullMarked
@DefaultAnnotationForMethods(NonNull.class)
@DefaultAnnotationForParameters(NonNull.class)
package dev.chojo.ember.util.formula;

import edu.umd.cs.findbugs.annotations.DefaultAnnotationForMethods;
import edu.umd.cs.findbugs.annotations.DefaultAnnotationForParameters;
import edu.umd.cs.findbugs.annotations.NonNull;
import org.jspecify.annotations.NullMarked;
