/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.system.route;

import dev.chojo.ember.api.ErrorResponseWrapper;
import dev.chojo.ember.api.Routes;
import dev.chojo.ember.api.auth.StationPermission;
import dev.chojo.ember.api.refusal.SystemRefusal;
import dev.chojo.ember.util.CsvParser;
import dev.chojo.ember.util.LibreOffice;
import dev.chojo.ember.util.Spreadsheets;
import io.javalin.http.Context;
import io.javalin.openapi.HttpMethod;
import io.javalin.openapi.OpenApi;
import io.javalin.openapi.OpenApiContent;
import io.javalin.openapi.OpenApiRequestBody;
import io.javalin.openapi.OpenApiResponse;
import io.javalin.router.JavalinDefaultRoutingApi;
import jakarta.inject.Singleton;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;

@Singleton
public class UtilRoutes implements Routes {
    private static final Logger log = LoggerFactory.getLogger(UtilRoutes.class);
    private static final long MAX_SPREADSHEET_BYTES = 10L * 1024 * 1024;

    @Override
    public void register(JavalinDefaultRoutingApi routes, String prefix) {
        routes.post(prefix + "/util/csv/parse", this::parseCsv, StationPermission.LOGIN);
        routes.post(prefix + "/util/spreadsheet/sheets", this::spreadsheetSheets, StationPermission.LOGIN);
    }

    @OpenApi(
            path = "/api/v1/util/csv/parse",
            methods = HttpMethod.POST,
            summary = "Parse a CSV file upload",
            tags = {"Utilities"},
            requestBody =
                    @OpenApiRequestBody(
                            content = @OpenApiContent(type = "multipart/form-data"),
                            description = "Multipart form with 'file' (CSV) and optional 'separator' field"),
            responses = {
                @OpenApiResponse(status = "200", content = @OpenApiContent(from = CsvResponse.class)),
                @OpenApiResponse(status = "400", content = @OpenApiContent(from = ErrorResponseWrapper.class))
            })
    private void parseCsv(Context ctx) {
        var file = ctx.uploadedFile("file");
        if (file == null) throw SystemRefusal.CSV_UPLOAD_MISSING_FILE.raise();
        String separator = ctx.formParam("separator");
        char sep = separator != null && !separator.isEmpty() ? separator.charAt(0) : ';';
        try (var content = file.content()) {
            String text = new String(content.readAllBytes(), StandardCharsets.UTF_8);
            var parsed = CsvParser.parse(text, sep);
            ctx.json(new CsvResponse(parsed.headers(), parsed.rows()));
        } catch (IOException e) {
            log.warn("Failed to parse CSV file", e);
            throw SystemRefusal.CSV_NOT_READ.raise();
        }
    }

    @OpenApi(
            path = "/api/v1/util/spreadsheet/sheets",
            methods = HttpMethod.POST,
            summary = "Read every sheet of a spreadsheet as CSV",
            description =
                    "Reads an xlsx, xls or ods file and returns each sheet that holds a filled cell, in the order of the workbook, as CSV separated by ';'. Cells read as the spreadsheet shows them; empty rows and the empty columns right of the last filled one are dropped, and a line break in a cell becomes a space. Nothing is stored.",
            tags = {"Utilities"},
            requestBody =
                    @OpenApiRequestBody(
                            content = @OpenApiContent(type = "multipart/form-data"),
                            description = "Multipart form with 'file', the spreadsheet, at most 10 MB"),
            responses = {
                @OpenApiResponse(status = "200", content = @OpenApiContent(from = SpreadsheetResponse.class)),
                @OpenApiResponse(status = "400", content = @OpenApiContent(from = ErrorResponseWrapper.class))
            })
    private void spreadsheetSheets(Context ctx) {
        var file = ctx.uploadedFile("file");
        if (file == null) throw SystemRefusal.SPREADSHEET_UPLOAD_MISSING_FILE.raise();
        String extension =
                Spreadsheets.extensionOf(file.filename()).orElseThrow(SystemRefusal.SPREADSHEET_KIND_NOT_TAKEN::raise);
        if (file.size() > MAX_SPREADSHEET_BYTES) throw SystemRefusal.SPREADSHEET_TOO_LARGE.raise();
        List<LibreOffice.CsvSheet> sheets;
        try (var content = file.content()) {
            sheets = Spreadsheets.sheets(content.readAllBytes(), extension);
        } catch (LibreOffice.TooMuchContent e) {
            throw SystemRefusal.SPREADSHEET_TOO_MUCH_CONTENT.raise();
        } catch (IOException e) {
            log.warn("Failed to read a spreadsheet", e);
            throw SystemRefusal.SPREADSHEET_NOT_READ.raise();
        }
        if (sheets.isEmpty()) throw SystemRefusal.SPREADSHEET_NOT_READ.raise();
        ctx.json(new SpreadsheetResponse(sheets.stream()
                .map(sheet -> new SheetResponse(sheet.name(), sheet.csv()))
                .toList()));
    }

    public record CsvResponse(List<String> headers, List<List<String>> rows) {}

    /**
     * The sheets of a spreadsheet.
     *
     * @param sheets every sheet that holds a filled cell, in the order of the workbook
     */
    public record SpreadsheetResponse(List<SheetResponse> sheets) {}

    /**
     * One sheet of a spreadsheet.
     *
     * @param name its name in the workbook
     * @param csv  its cells as CSV, separated by {@code ;}
     */
    public record SheetResponse(String name, String csv) {}
}
