package com.leadfix.common.export;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.temporal.TemporalAccessor;
import java.util.List;
import org.springframework.stereotype.Service;

@Service
public class CsvExportService {

    private static final String UTF_8_BOM = "\uFEFF";
    private static final String LINE_SEPARATOR = "\r\n";

    public byte[] export(List<String> headers, List<? extends List<?>> rows) {
        StringBuilder csv = new StringBuilder(UTF_8_BOM);
        appendRow(csv, headers);
        for (List<?> row : rows) {
            appendRow(csv, row);
        }
        return csv.toString().getBytes(StandardCharsets.UTF_8);
    }

    private void appendRow(StringBuilder csv, List<?> values) {
        for (int index = 0; index < values.size(); index++) {
            if (index > 0) {
                csv.append(',');
            }
            csv.append(escape(formatValue(values.get(index))));
        }
        csv.append(LINE_SEPARATOR);
    }

    private String formatValue(Object value) {
        if (value == null) {
            return "";
        }
        if (value instanceof BigDecimal decimal) {
            return decimal.stripTrailingZeros().toPlainString();
        }
        if (value instanceof TemporalAccessor || value instanceof Enum<?>) {
            return value.toString();
        }
        return String.valueOf(value);
    }

    private String escape(String value) {
        boolean requiresQuotes = value.contains(",") || value.contains("\"") || value.contains("\n") || value.contains("\r");
        if (!requiresQuotes) {
            return value;
        }
        return "\"" + value.replace("\"", "\"\"") + "\"";
    }
}
