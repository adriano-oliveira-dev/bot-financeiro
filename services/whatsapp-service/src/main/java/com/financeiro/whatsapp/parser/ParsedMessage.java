package com.financeiro.whatsapp.parser;

/** Resultado tipado da interpretacao de uma mensagem recebida. */
public sealed interface ParsedMessage permits
        ParsedExpenseRegistration,
        ParsedExpenseTotalQuery,
        ParsedExpenseReportQuery,
        UnrecognizedMessage {

    MessageIntent intent();
}
