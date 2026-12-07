package org.example.ishtirak.client.model;

import java.util.List;

/**
 * The reading grid of one zone and month, ready to display.
 *
 * @param rows    the lines of the grid
 * @param summary the sentence shown above it (how many meters are read, or the result of a save)
 */
public record ReadingSheet(List<ReadingRow> rows, String summary) {
}
