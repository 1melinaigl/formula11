package com.formula11.service.cotizaciones;

import java.util.Map;

public record NuevaVersion(Map<String, Map<String, Double>> pesos, Map<String, Double> parametros) {}
