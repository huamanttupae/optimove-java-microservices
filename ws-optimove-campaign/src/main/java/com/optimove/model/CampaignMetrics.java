package com.optimove.model;

/**
 * Métricas de procesamiento de campaña
 */
public record CampaignMetrics(
    int CampaignID,
    int totalCustomers,
    int eligibleCustomers,
    int processedCustomers,
    int failedCustomers,
    int retryAttempts,
    String startTime,
    String endTime,
    double successRate
) {}
