/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.lending.entity;

import dev.chojo.ember.feature.media.entity.MediaContent;

/**
 * A document's file as a borrower downloads it.
 *
 * @param content  the file
 * @param fileName the name it is downloaded under
 */
public record DocumentFile(MediaContent content, String fileName) {}
