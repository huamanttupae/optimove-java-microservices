package com.optimove.model;

/**
 * Request para ejecutar bonus desde ws-optimove-campaign
 */
public record BonusExec(
    int CampaignID,
    String customerId,
    String rewardType,
    double value
) {}
