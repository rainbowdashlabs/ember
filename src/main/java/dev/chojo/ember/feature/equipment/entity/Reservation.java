/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.equipment.entity;

import org.jspecify.annotations.Nullable;

import java.time.LocalDate;
import java.util.List;

/**
 * Own gear the station has set aside for one of its appointments, held back from everybody else until the
 * appointment gives it back.
 *
 * @param id            the block holding it
 * @param inventoryId   the inventory it comes from
 * @param inventoryName what that inventory is called
 * @param artId         the kind, or {@code null} for a number out of the inventory or chosen pieces
 * @param artName       what the kind is called, or {@code null}
 * @param quantity      how many pieces it holds
 * @param itemIds       the chosen pieces, empty where a number of a kind or inventory is reserved
 * @param eventDate     the date of a series it is for, or {@code null} for the whole appointment
 * @param needId        the line of the appointment it answers, or {@code null}
 */
public record Reservation(
        int id,
        int inventoryId,
        String inventoryName,
        @Nullable Integer artId,
        @Nullable String artName,
        int quantity,
        List<Integer> itemIds,
        @Nullable LocalDate eventDate,
        @Nullable Integer needId) {}
