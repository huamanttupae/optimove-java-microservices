package com.optimove.model;

/**
 * Request para el microservicio lotto-ws-bonus-freebet
 * Basado en la estructura: prefix (String) y values (Object[])
 */
public record BonusRequest(
    String prefix,
    Object[] values
) {}
