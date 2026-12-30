package com.smartinventory.reporting.service;

import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.Font;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.xssf.streaming.SXSSFWorkbook;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.math.BigDecimal;
import java.util.List;

/**
 * Builds a single-sheet .xlsx. Text cells are neutralized against spreadsheet formula injection.
 * Exports are capped at {@link #MAX_EXPORT_ROWS} data rows.
 */
public final class SpreadsheetWriter {

    public static final int MAX_EXPORT_ROWS = 10_000;

    private SpreadsheetWriter() {
    }

    public static byte[] write(String sheetName, String[] headers, List<Object[]> rows) {
        try (SXSSFWorkbook workbook = new SXSSFWorkbook(200);
             ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            workbook.setCompressTempFiles(true);
            Sheet sheet = workbook.createSheet(sheetName);

            CellStyle headerStyle = workbook.createCellStyle();
            Font headerFont = workbook.createFont();
            headerFont.setBold(true);
            headerStyle.setFont(headerFont);

            Row headerRow = sheet.createRow(0);
            for (int i = 0; i < headers.length; i++) {
                Cell cell = headerRow.createCell(i);
                cell.setCellValue(headers[i]);
                cell.setCellStyle(headerStyle);
            }

            int rowIndex = 1;
            for (Object[] values : rows) {
                if (rowIndex > MAX_EXPORT_ROWS) {
                    break;
                }
                Row row = sheet.createRow(rowIndex++);
                for (int i = 0; i < values.length; i++) {
                    Cell cell = row.createCell(i);
                    Object value = values[i];
                    if (value == null) {
                        cell.setCellValue("");
                    } else if (value instanceof Number number) {
                        cell.setCellValue(number.doubleValue());
                    } else if (value instanceof BigDecimal decimal) {
                        cell.setCellValue(decimal.doubleValue());
                    } else {
                        cell.setCellValue(safeText(value.toString()));
                    }
                }
            }

            workbook.write(out);
            workbook.dispose();
            return out.toByteArray();
        } catch (IOException ex) {
            throw new IllegalStateException("Failed to build spreadsheet", ex);
        }
    }

    /** Prefixes a leading formula character (=, +, -, @, tab, CR) with an apostrophe. */
    public static String safeText(String value) {
        if (value == null || value.isEmpty()) {
            return "";
        }
        char first = value.charAt(0);
        if (first == '=' || first == '+' || first == '-' || first == '@' || first == '\t' || first == '\r') {
            return "'" + value;
        }
        return value;
    }
}
