package com.optimove.service;

import com.optimove.model.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.ParameterizedTypeReference;
// import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
// import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.web.reactive.function.client.WebClientException;
import org.springframework.web.reactive.function.client.WebClientResponseException;
// import reactor.core.publisher.Mono;

// import java.io.PrintWriter;
// import java.io.StringWriter;
import java.util.List;

@Service
public class CampaignOrchestrator {

    private static final Logger logger = LoggerFactory.getLogger(CampaignOrchestrator.class);
    private static final int MAX_RETRIES = 3;
    private static final long INITIAL_RETRY_DELAY_MS = 1000; // 1 segundo
    
    private final WebClient webClient;
    private final FailurePersistenceService failureService;
    private final CampaignMetricsService metricsService;

    public CampaignOrchestrator(FailurePersistenceService failureService,
                                CampaignMetricsService metricsService) {
        this.webClient = WebClient.builder().build();
        this.failureService = failureService;
        this.metricsService = metricsService;
    }

    public void process(CampaignStart req) {
        if (req == null) {
            logger.error("Intento de procesar campaña con request null");
            throw new IllegalArgumentException("El request de campaña no puede ser null");
        }

        validateCampaignStart(req);
        
        // Iniciar tracking de métricas
        metricsService.startTracking(req.CampaignID());
        logger.info("=== INICIANDO PROCESAMIENTO DE CAMPAÑA - CampaignID: {}, EventTypeID: {}, TimeStamp: {} ===", 
            req.CampaignID(), req.EventTypeID(), req.TimeStamp());

        Customer[] customers = null;
        try {
            logger.info("Obteniendo clientes procesados para CampaignID: {}", req.CampaignID());
            
            // URL corregida según documentación: https://developer.optimove.com/reference/get_customers-getprocessedcampaigncustomers
            // Endpoint: GET /Customers/GetProcessedCampaignCustomers
            // Retorna: array de customer IDs, promotion codes y atributos opcionales para un campaign occurrence ID
            // Nota: La documentación menciona "campaign occurrence ID" pero el parámetro usado es "campaignId"
            String url = "https://api4.optimove.net/Customers/GetProcessedCampaignCustomers?campaignId=" 
                        + req.CampaignID();
            
            List<Customer> customersList = webClient.get()
                .uri(url)
                .accept(MediaType.APPLICATION_JSON)
                .retrieve()
                .bodyToMono(new ParameterizedTypeReference<List<Customer>>() {})
                .block(); // Usando modo bloqueante para mantener compatibilidad

            if (customersList == null || customersList.isEmpty()) {
                logger.warn("No se encontraron clientes procesados para CampaignID: {}", req.CampaignID());
                metricsService.finishTracking(req.CampaignID());
                return;
            }

            customers = customersList.toArray(new Customer[0]);
            logger.info("Se encontraron {} clientes procesados para CampaignID: {}", 
                customers.length, req.CampaignID());
            
            // Actualizar métricas
            for (int i = 0; i < customers.length; i++) {
                metricsService.incrementTotalCustomers(req.CampaignID());
            }

        } catch (WebClientResponseException e) {
            logger.error("Error al obtener clientes procesados para CampaignID: {}, Status: {}, Error: {}", 
                req.CampaignID(), e.getStatusCode(), e.getMessage(), e);
            metricsService.finishTracking(req.CampaignID());
            throw new RuntimeException("Error al comunicarse con Optimove API: " + e.getMessage(), e);
        } catch (WebClientException e) {
            logger.error("Error de conexión al obtener clientes procesados para CampaignID: {}, Error: {}", 
                req.CampaignID(), e.getMessage(), e);
            metricsService.finishTracking(req.CampaignID());
            throw new RuntimeException("Error al comunicarse con Optimove API: " + e.getMessage(), e);
        }

        // Procesar cada cliente con reintentos y persistencia de fallos
        for (Customer c : customers) {
            processCustomerWithRetry(req, c);
        }

        // Finalizar tracking y obtener métricas finales
        CampaignMetrics finalMetrics = metricsService.finishTracking(req.CampaignID());
        logger.info("=== PROCESAMIENTO COMPLETADO - CampaignID: {} ===", req.CampaignID());
        logger.info("Métricas finales - Total: {}, Elegibles: {}, Procesados: {}, Fallos: {}, Reintentos: {}, Tasa éxito: {}%", 
            finalMetrics.totalCustomers(), finalMetrics.eligibleCustomers(), 
            finalMetrics.processedCustomers(), finalMetrics.failedCustomers(),
            finalMetrics.retryAttempts(), String.format("%.2f", finalMetrics.successRate()));
    }
    
    /**
     * Procesa un cliente con lógica de reintentos
     */
    private void processCustomerWithRetry(CampaignStart req, Customer c) {
        if (c == null || c.customerId() == null || c.customerId().trim().isEmpty()) {
            logger.warn("Cliente inválido encontrado - CampaignID: {}, saltando...", req.CampaignID());
            metricsService.incrementFailedCustomers(req.CampaignID());
            persistFailure(req, c, null, "Cliente inválido", "VALIDATION_ERROR", null, 0.0);
            return;
        }

        logger.info("Procesando cliente - CampaignID: {}, customerId: {}", req.CampaignID(), c.customerId());

        Validation v = null;
        int retryCount = 0;
        boolean success = false;

        // Validar cliente (sin reintentos, es una validación)
        try {
            v = validateCustomer(c);
            if (v == null || !v.eligible()) {
                logger.info("Cliente {} no es elegible para la campaña {} - CampaignID: {}", 
                    c.customerId(), req.CampaignID(), req.CampaignID());
                return; // No es un error, simplemente no es elegible
            }
            metricsService.incrementEligibleCustomers(req.CampaignID());
        } catch (Exception e) {
            logger.error("Error al validar cliente - CampaignID: {}, customerId: {}, Error: {}", 
                req.CampaignID(), c.customerId(), e.getMessage(), e);
            metricsService.incrementFailedCustomers(req.CampaignID());
            persistFailure(req, c, v, "Error en validación: " + e.getMessage(), 
                e.getClass().getSimpleName(), null, 0.0);
            return;
        }

        // Ejecutar bonus con reintentos
        while (retryCount <= MAX_RETRIES && !success) {
            try {
                if (retryCount > 0) {
                    long delay = INITIAL_RETRY_DELAY_MS * (long) Math.pow(2, retryCount - 1); // Backoff exponencial
                    logger.warn("Reintentando ejecución de bonus - CampaignID: {}, customerId: {}, Intento: {}/{}, Esperando {}ms", 
                        req.CampaignID(), c.customerId(), retryCount, MAX_RETRIES, delay);
                    metricsService.incrementRetryAttempts(req.CampaignID());
                    Thread.sleep(delay);
                }

                executeBonus(req, c, v);
                updateCustomerPromotionStatus(c);
                
                success = true;
                metricsService.incrementProcessedCustomers(req.CampaignID());
                logger.info("Cliente procesado exitosamente - CampaignID: {}, customerId: {}, rewardType: {}, value: {}", 
                    req.CampaignID(), c.customerId(), v.rewardType(), v.rewardValue());

            } catch (Exception e) {
                retryCount++;
                
                boolean isTransientError = isTransientError(e);
                
                if (retryCount > MAX_RETRIES) {
                    // Máximo de reintentos alcanzado
                    logger.error("FALLO PERMANENTE - Cliente no pudo ser procesado después de {} intentos - CampaignID: {}, customerId: {}, Error: {}", 
                        MAX_RETRIES, req.CampaignID(), c.customerId(), e.getMessage(), e);
                    metricsService.incrementFailedCustomers(req.CampaignID());
                    persistFailure(req, c, v, e.getMessage(), e.getClass().getSimpleName(), 
                        v.rewardType(), v.rewardValue());
                } else if (!isTransientError) {
                    // Error no transitorio, no reintentar
                    logger.error("Error no transitorio, no se reintentará - CampaignID: {}, customerId: {}, Error: {}", 
                        req.CampaignID(), c.customerId(), e.getMessage(), e);
                    metricsService.incrementFailedCustomers(req.CampaignID());
                    persistFailure(req, c, v, e.getMessage(), e.getClass().getSimpleName(), 
                        v.rewardType(), v.rewardValue());
                    break;
                } else {
                    logger.warn("Error transitorio detectado, se reintentará - CampaignID: {}, customerId: {}, Intento: {}/{}, Error: {}", 
                        req.CampaignID(), c.customerId(), retryCount, MAX_RETRIES, e.getMessage());
                }
            }
        }
    }
    
    /**
     * Determina si un error es transitorio y puede ser reintentado
     */
    private boolean isTransientError(Exception e) {
        if (e instanceof WebClientException) {
            // Errores de conexión son transitorios
            return true;
        }
        if (e instanceof WebClientResponseException) {
            WebClientResponseException wce = (WebClientResponseException) e;
            int statusCode = wce.getStatusCode().value();
            // Errores 5xx y algunos 4xx son transitorios
            return statusCode >= 500 || statusCode == 408 || statusCode == 429;
        }
        if (e instanceof RuntimeException && e.getMessage() != null) {
            String message = e.getMessage().toLowerCase();
            return message.contains("timeout") || 
                   message.contains("connection") || 
                   message.contains("network") ||
                   message.contains("temporary");
        }
        return false;
    }
    
    /**
     * Persiste un fallo de procesamiento
     */
    private void persistFailure(CampaignStart req, Customer c, Validation v, 
                               String errorMessage, String errorType, 
                               String rewardType, double rewardValue) {
        try {
            String stackTrace = "";
            if (errorMessage != null && errorMessage.contains("Exception")) {
                // En producción, capturar el stack trace completo
                stackTrace = errorMessage;
            }
            
            ProcessingFailure failure = new ProcessingFailure(
                req.CampaignID(),
                c != null ? c.customerId() : "UNKNOWN",
                errorMessage != null ? errorMessage : "Error desconocido",
                errorType != null ? errorType : "UNKNOWN_ERROR",
                rewardType != null ? rewardType : "UNKNOWN",
                rewardValue,
                stackTrace
            );
            
            failureService.persistFailure(failure);
            
            logger.error("FALLO PERSISTIDO - CampaignID: {}, customerId: {}, Error: {}, Tipo: {}", 
                req.CampaignID(), 
                c != null ? c.customerId() : "UNKNOWN",
                errorMessage, errorType);
        } catch (Exception e) {
            logger.error("Error al persistir fallo - CampaignID: {}, customerId: {}, Error: {}", 
                req.CampaignID(), c != null ? c.customerId() : "UNKNOWN", e.getMessage(), e);
        }
    }

    private void validateCampaignStart(CampaignStart req) {
        if (req.CampaignID() <= 0) {
            throw new IllegalArgumentException("CampaignID debe ser mayor que 0");
        }
        if (req.EventTypeID() <= 0) {
            throw new IllegalArgumentException("EventTypeID debe ser mayor que 0");
        }
        if (req.TimeStamp() == null || req.TimeStamp().trim().isEmpty()) {
            throw new IllegalArgumentException("TimeStamp no puede estar vacío");
        }
    }

    private Validation validateCustomer(Customer c) {
        try {
            logger.debug("Validando cliente: {}", c.customerId());
            Validation v = webClient.post()
                .uri("https://api4.optimove.net/Optipromo/validatecustomers")
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue(c)
                .retrieve()
                .bodyToMono(Validation.class)
                .block(); // Usando modo bloqueante
            return v;
        } catch (WebClientResponseException e) {
            logger.error("Error al validar cliente {}: Status: {}, Error: {}", 
                c.customerId(), e.getStatusCode(), e.getMessage(), e);
            return null;
        } catch (WebClientException e) {
            logger.error("Error de conexión al validar cliente {}: {}", 
                c.customerId(), e.getMessage(), e);
            return null;
        }
    }

    private void executeBonus(CampaignStart req, Customer c, Validation v) {
        logger.debug("Ejecutando bonus - CampaignID: {}, customerId: {}, rewardType: {}, value: {}", 
            req.CampaignID(), c.customerId(), v.rewardType(), v.rewardValue());
        
        HttpStatusCode statusCode = webClient.post()
            .uri("http://ws-bonus-manager/api/bonus/execute")
            .contentType(MediaType.APPLICATION_JSON)
            .bodyValue(new BonusExec(req.CampaignID(), c.customerId(), v.rewardType(), v.rewardValue()))
            .retrieve()
            .toBodilessEntity()
            .block() // Usando modo bloqueante
            .getStatusCode();

        if (statusCode.value() < 200 || statusCode.value() >= 300) {
            String errorMsg = String.format("Bonus ejecutado con código de estado: %s", statusCode);
            logger.warn("{} - CampaignID: {}, customerId: {}", errorMsg, req.CampaignID(), c.customerId());
            throw new RuntimeException(errorMsg);
        }
    }

    private void updateCustomerPromotionStatus(Customer c) {
        try {
            logger.debug("Actualizando estado de promoción para cliente: {}", c.customerId());
            HttpStatusCode statusCode = webClient.post()
                .uri("https://api4.optimove.net/General/updatecustomerpromotionstatus")
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue(c)
                .retrieve()
                .toBodilessEntity()
                .block() // Usando modo bloqueante
                .getStatusCode();

            if (statusCode.value() < 200 || statusCode.value() >= 300) {
                logger.warn("Estado de promoción actualizado con código: {} para cliente: {}", 
                    statusCode, c.customerId());
            }
        } catch (WebClientResponseException e) {
            logger.error("Error al actualizar estado de promoción para cliente {}: Status: {}, Error: {}", 
                c.customerId(), e.getStatusCode(), e.getMessage(), e);
            // No lanzar excepción aquí para no interrumpir el flujo
        } catch (WebClientException e) {
            logger.error("Error de conexión al actualizar estado de promoción para cliente {}: {}", 
                c.customerId(), e.getMessage(), e);
            // No lanzar excepción aquí para no interrumpir el flujo
        }
    }
}