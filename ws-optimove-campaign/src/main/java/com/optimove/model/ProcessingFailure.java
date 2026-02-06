package com.optimove.model;

/**
 * Modelo para persistir fallos de procesamiento de bonos
 * Permite reprocesamiento posterior de clientes que no recibieron su bono
 */
public record ProcessingFailure(
    int CampaignID,
    String customerId,
    String errorMessage,
    String errorType,
    String timestamp,
    int retryCount,
    String rewardType,
    double rewardValue,
    String stackTrace
) {
    public ProcessingFailure(int CampaignID, String customerId, String errorMessage, 
                           String errorType, String rewardType, double rewardValue, String stackTrace) {
        this(CampaignID, customerId, errorMessage, errorType, 
             java.time.Instant.now().toString(), 0, rewardType, rewardValue, stackTrace);
    }
}
