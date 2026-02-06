package com.optimove.service;

import com.optimove.model.CampaignMetrics;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Servicio para métricas y monitoreo de procesamiento de campañas
 */
@Service
public class CampaignMetricsService {

    private static final Logger logger = LoggerFactory.getLogger(CampaignMetricsService.class);
    
    // Contadores por campaña
    private final Map<Integer, CampaignMetrics> metrics = new ConcurrentHashMap<>();
    private final Map<Integer, AtomicInteger> totalCustomers = new ConcurrentHashMap<>();
    private final Map<Integer, AtomicInteger> eligibleCustomers = new ConcurrentHashMap<>();
    private final Map<Integer, AtomicInteger> processedCustomers = new ConcurrentHashMap<>();
    private final Map<Integer, AtomicInteger> failedCustomers = new ConcurrentHashMap<>();
    private final Map<Integer, AtomicInteger> retryAttempts = new ConcurrentHashMap<>();
    private final Map<Integer, String> startTimes = new ConcurrentHashMap<>();

    /**
     * Inicia el tracking de métricas para una campaña
     */
    public void startTracking(int campaignID) {
        startTimes.put(campaignID, Instant.now().toString());
        totalCustomers.put(campaignID, new AtomicInteger(0));
        eligibleCustomers.put(campaignID, new AtomicInteger(0));
        processedCustomers.put(campaignID, new AtomicInteger(0));
        failedCustomers.put(campaignID, new AtomicInteger(0));
        retryAttempts.put(campaignID, new AtomicInteger(0));
        logger.info("Iniciado tracking de métricas para CampaignID: {}", campaignID);
    }

    /**
     * Incrementa el contador de clientes totales
     */
    public void incrementTotalCustomers(int campaignID) {
        totalCustomers.computeIfAbsent(campaignID, k -> new AtomicInteger(0)).incrementAndGet();
    }

    /**
     * Incrementa el contador de clientes elegibles
     */
    public void incrementEligibleCustomers(int campaignID) {
        eligibleCustomers.computeIfAbsent(campaignID, k -> new AtomicInteger(0)).incrementAndGet();
    }

    /**
     * Incrementa el contador de clientes procesados exitosamente
     */
    public void incrementProcessedCustomers(int campaignID) {
        processedCustomers.computeIfAbsent(campaignID, k -> new AtomicInteger(0)).incrementAndGet();
    }

    /**
     * Incrementa el contador de clientes con fallos
     */
    public void incrementFailedCustomers(int campaignID) {
        failedCustomers.computeIfAbsent(campaignID, k -> new AtomicInteger(0)).incrementAndGet();
    }

    /**
     * Incrementa el contador de reintentos
     */
    public void incrementRetryAttempts(int campaignID) {
        retryAttempts.computeIfAbsent(campaignID, k -> new AtomicInteger(0)).incrementAndGet();
    }

    /**
     * Finaliza el tracking y genera métricas finales
     */
    public CampaignMetrics finishTracking(int campaignID) {
        int total = totalCustomers.getOrDefault(campaignID, new AtomicInteger(0)).get();
        int eligible = eligibleCustomers.getOrDefault(campaignID, new AtomicInteger(0)).get();
        int processed = processedCustomers.getOrDefault(campaignID, new AtomicInteger(0)).get();
        int failed = failedCustomers.getOrDefault(campaignID, new AtomicInteger(0)).get();
        int retries = retryAttempts.getOrDefault(campaignID, new AtomicInteger(0)).get();
        
        String startTime = startTimes.getOrDefault(campaignID, Instant.now().toString());
        String endTime = Instant.now().toString();
        
        double successRate = total > 0 ? (double) processed / total * 100 : 0.0;
        
        CampaignMetrics metrics = new CampaignMetrics(
            campaignID, total, eligible, processed, failed, retries, 
            startTime, endTime, successRate
        );
        
        this.metrics.put(campaignID, metrics);
        
        // Log de alertas si la tasa de éxito es baja
        if (successRate < 90.0 && total > 10) {
            logger.error("ALERTA: Tasa de éxito baja para CampaignID: {} - {}% ({} fallos de {})", 
                campaignID, String.format("%.2f", successRate), failed, total);
        } else if (failed > 0) {
            logger.warn("Métricas CampaignID: {} - Total: {}, Elegibles: {}, Procesados: {}, Fallos: {}, Tasa éxito: {}%", 
                campaignID, total, eligible, processed, failed, String.format("%.2f", successRate));
        } else {
            logger.info("Métricas CampaignID: {} - Total: {}, Elegibles: {}, Procesados: {}, Tasa éxito: {}%", 
                campaignID, total, eligible, processed, String.format("%.2f", successRate));
        }
        
        return metrics;
    }

    /**
     * Obtiene las métricas de una campaña
     */
    public CampaignMetrics getMetrics(int campaignID) {
        return metrics.get(campaignID);
    }

    /**
     * Obtiene todas las métricas
     */
    public Map<Integer, CampaignMetrics> getAllMetrics() {
        return Map.copyOf(metrics);
    }
}
