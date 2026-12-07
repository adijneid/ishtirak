package org.example.ishtirak.client.service;

import org.example.ishtirak.client.api.ApiClient;
import org.example.ishtirak.client.api.ApiException;
import org.example.ishtirak.client.model.ReadingRow;
import org.example.ishtirak.client.model.ReadingSheet;
import org.example.ishtirak.client.util.Format;
import org.example.ishtirak.common.reading.ReadingBatchResponse;
import org.example.ishtirak.common.reading.ReadingEntry;
import org.example.ishtirak.common.reading.ReadingIssue;
import org.example.ishtirak.common.reading.ReadingSheetRow;

import java.time.YearMonth;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * The monthly reading sheet: loads the grid of a zone and saves what the collector typed.
 * The presentation logic of the grid lives here and in ReadingRow, not in the controller: which
 * lines changed, which are not numbers, and how the answer of the server is shown line by line.
 */
public class ReadingService {
    private final ApiClient rest;

    /**
     * Creates the service. Called once, by {@link Services}.
     *
     * @param rest REST client used for the calls
     */
    public ReadingService(ApiClient rest) {
        this.rest = rest;
    }

    /**
     * What the collector typed, checked on the client and ready to be sent.
     *
     * @param entries    the changed readings that are numbers
     * @param typed      the text typed for every changed line, by subscription id
     * @param notNumbers the lines whose text is not a number; they are not sent
     */
    public record Batch(List<ReadingEntry> entries, Map<Integer, String> typed, List<ReadingIssue> notNumbers) {

        /**
         * Tells whether there is anything to send to the server.
         *
         * @return true if no reading can be sent
         */
        public boolean isEmpty() {
            return entries.isEmpty();
        }

        /**
         * Explains an empty batch: either nothing was typed, or what was typed is not a number.
         *
         * @return what to tell the collector when nothing can be sent
         */
        public String emptyMessage() {
            return notNumbers.isEmpty()
                    ? "Nothing new to save. Type the new readings in the Current column."
                    : notNumbers.size() + " reading(s) are not numbers. Fix the red rows and save again.";
        }
    }

    /**
     * Loads the grid of a zone and month.
     *
     * @param month  billing month
     * @param zoneId zone whose meters are listed
     * @return the lines of the grid and how many meters are already read
     * @throws ApiException 404 NOT_FOUND (unknown zone), or the server cannot be reached
     */
    public ReadingSheet load(YearMonth month, int zoneId) {
        List<ReadingSheetRow> sheet = rest.getReadingSheet(month, zoneId);
        long done = sheet.stream().filter(row -> row.currentReading() != null).count();
        return new ReadingSheet(sheet.stream().map(ReadingRow::new).toList(),
                done + " of " + sheet.size() + " meters read for " + Format.month(month) + ".");
    }

    /**
     * Client-side validation of the grid before saving: collects the lines that changed, and marks
     * the lines that are not numbers as rejected instead of sending them.
     *
     * @param rows the lines of the grid; lines that are not numbers are marked REJECTED
     * @return the readings to send and what was typed
     */
    public Batch collect(List<ReadingRow> rows) {
        List<ReadingEntry> entries = new ArrayList<>();
        Map<Integer, String> typed = new HashMap<>();
        List<ReadingIssue> notNumbers = new ArrayList<>();
        for (ReadingRow row : rows) {
            if (row.isLocked() || !row.isChanged()) {
                continue;
            }
            Integer id = row.getSheet().subscriptionId();
            typed.put(id, row.inputProperty().get());
            try {
                entries.add(new ReadingEntry(id, row.typedValue()));
            } catch (NumberFormatException e) {
                row.mark(ReadingRow.State.REJECTED, "Not a number");
                notNumbers.add(new ReadingIssue(id, "NOT_A_NUMBER", "Not a number"));
            }
        }
        return new Batch(entries, typed, notNumbers);
    }

    /**
     * Saves a batch, then reloads the grid and shows the answer on it: rejected lines keep what was
     * typed and turn red with the reason, lines saved with a warning turn amber.
     *
     * @param month  billing month
     * @param zoneId zone of the grid
     * @param batch  the readings to send, from {@link #collect}
     * @return the reloaded grid and a sentence that sums up the save
     * @throws ApiException 400 VALIDATION_ERROR, or the server cannot be reached
     */
    public ReadingSheet save(YearMonth month, int zoneId, Batch batch) {
        ReadingBatchResponse result = rest.saveReadings(month, batch.entries());

        Map<Integer, ReadingIssue> rejected = new HashMap<>();
        batch.notNumbers().forEach(issue -> rejected.put(issue.subscriptionId(), issue));
        result.rejected().forEach(issue -> rejected.put(issue.subscriptionId(), issue));
        Map<Integer, ReadingIssue> warnings = new HashMap<>();
        result.warnings().forEach(issue -> warnings.put(issue.subscriptionId(), issue));

        List<ReadingRow> rows = new ArrayList<>();
        for (ReadingSheetRow line : rest.getReadingSheet(month, zoneId)) {
            ReadingRow row = new ReadingRow(line);
            Integer id = line.subscriptionId();
            if (rejected.containsKey(id)) {
                // not saved: keep what the collector typed so it can be corrected
                if (batch.typed().containsKey(id)) {
                    row.inputProperty().set(batch.typed().get(id));
                }
                row.mark(ReadingRow.State.REJECTED, rejected.get(id).message());
            } else if (warnings.containsKey(id)) {
                row.mark(ReadingRow.State.WARNING, warnings.get(id).message());
            }
            rows.add(row);
        }
        return new ReadingSheet(rows, result.saved() + " saved, " + rejected.size() + " rejected, "
                + result.warnings().size() + " warnings. Red rows were not saved; amber rows were saved but look unusual.");
    }
}
