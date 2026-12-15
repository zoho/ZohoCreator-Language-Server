package com.zoho.deluge.langserver.v1.compiler.localization;

import com.zoho.deluge.langserver.DiagnosticsCodeRegistry;
import org.eclipse.lsp4j.Diagnostic;
import org.eclipse.lsp4j.DiagnosticSeverity;
import org.eclipse.lsp4j.Position;
import org.eclipse.lsp4j.Range;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class TranslationValidation {

    private static final Pattern POS_PATTERN = Pattern.compile("\\[character (\\d+) line (\\d+)\\]");

    private TranslationValidation() {}

    public static void validateTranslation(String content, List<Diagnostic> diagnostics) {
        try {
            new JSONObject(content);
        } catch (JSONException e) {
            String msg = e.getMessage();
            int line = 0, col = 0;
            if (msg != null) {
                Matcher m = POS_PATTERN.matcher(msg);
                if (m.find()) {
                    line = Math.max(0, Integer.parseInt(m.group(2)) - 1);
                    col  = Math.max(0, Integer.parseInt(m.group(1)) - 1);
                }
            }
            Position pos = new Position(line, col);
            Diagnostic d = new Diagnostic(new Range(pos, pos), msg != null ? msg : "Invalid JSON object");
            d.setSeverity(DiagnosticSeverity.Error);
            d.setCode(DiagnosticsCodeRegistry.TRANSLATION_INVALID_JSON.code());
            diagnostics.add(d);
        }
    }
}
