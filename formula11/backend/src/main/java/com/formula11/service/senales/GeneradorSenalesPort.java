package com.formula11.service.senales;

import java.time.LocalDate;

public interface GeneradorSenalesPort {
    void generar(LocalDate domingo);
}
