package com.formula11.service.portfolio;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.math.BigDecimal;

public final class AuditoriaSaldoParser {
    private static final ObjectMapper MAPPER = new ObjectMapper();

    private AuditoriaSaldoParser() {
    }

    public static BigDecimal parsear(String snapshot) {
        if (snapshot == null) {
            throw new IllegalStateException("La auditoría de saldo está incompleta");
        }
        JsonNode saldo;
        try {
            saldo = MAPPER.readTree(snapshot).path("saldoUsuario");
        } catch (Exception exception) {
            throw new IllegalStateException("La auditoría de saldo no es válida", exception);
        }
        if (!saldo.isNumber() && !saldo.isTextual()) {
            throw new IllegalStateException("La auditoría no contiene saldoUsuario");
        }
        return new BigDecimal(saldo.asText());
    }
}
