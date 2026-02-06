package com.optimove.model;

public record OptimoveEvent(
    int EventTypeID,
    int CampaignID,
    String TimeStamp
) {}
