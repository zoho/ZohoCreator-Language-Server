package com.zoho.deluge.langserver.v1.compiler.localization;

import java.util.List;

import org.eclipse.lsp4j.Diagnostic;

import com.zoho.deluge.v1.generator.antlr4.grammar.DelugeV1ApplicationParser.TranslationContext;

public final class TranslationValidator {

    private TranslationValidator() {}

    public static void validateTranslation(TranslationContext ctx, List<Diagnostic> diagnostics) {

    }
}
