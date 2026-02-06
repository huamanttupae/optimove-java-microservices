package com.optimove.service;

import com.optimove.model.BonusExec;
import com.optimove.model.BonusRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.web.reactive.function.client.WebClientException;
import org.springframework.web.reactive.function.client.WebClientResponseException;

@Service
public class BonusService {

    private static final Logger logger = LoggerFactory.getLogger(BonusService.class);
    private final WebClient webClient;
    
    // URL base del microservicio lotto-ws-bonus-freebet
    private static final String LOTTO_WS_BASE_URL = "http://lotto-ws-bonus-freebet";

    public BonusService() {
        this.webClient = WebClient.builder()
            .baseUrl(LOTTO_WS_BASE_URL)
            .build();
    }

    public void execute(BonusExec req) {
        if (req == null) {
            logger.error("Intento de ejecutar bonus con request null");
            throw new IllegalArgumentException("El request de bonus no puede ser null");
        }

        validateBonusExec(req);

        String rewardType = req.rewardType();
        if (rewardType == null || rewardType.trim().isEmpty()) {
            logger.error("rewardType no puede estar vacío para CampaignID: {}, customerId: {}", 
                req.CampaignID(), req.customerId());
            throw new IllegalArgumentException("rewardType no puede estar vacío");
        }

        try {
            String prefix = "BONUS_" + req.CampaignID() + "_" + req.customerId();
            Object[] values = new Object[]{
                req.CampaignID(),
                req.customerId(),
                req.value()
            };

            BonusRequest bonusRequest = new BonusRequest(prefix, values);

            switch (rewardType.toLowerCase()) {
                case "bonus":
                case "setbonus":
                    executeSetBonus(bonusRequest, req);
                    break;
                case "freebet":
                case "setfreebet":
                    executeSetFreebet(bonusRequest, req);
                    break;
                case "freeround":
                case "setfreeround":
                    executeSetFreeround(bonusRequest, req);
                    break;
                case "clientcampaign":
                case "setclientcampaign":
                    executeSetClientCampaign(bonusRequest, req);
                    break;
                default:
                    logger.error("Tipo de recompensa no reconocido: {} para CampaignID: {}, customerId: {}", 
                        rewardType, req.CampaignID(), req.customerId());
                    throw new IllegalArgumentException("Tipo de recompensa no reconocido: " + rewardType);
            }
            
            logger.info("Bonus ejecutado exitosamente - Tipo: {}, CampaignID: {}, customerId: {}, Valor: {}", 
                rewardType, req.CampaignID(), req.customerId(), req.value());
                
        } catch (WebClientResponseException e) {
            logger.error("Error HTTP al ejecutar bonus - Tipo: {}, CampaignID: {}, customerId: {}, Status: {}, Error: {}", 
                rewardType, req.CampaignID(), req.customerId(), e.getStatusCode(), e.getMessage(), e);
            throw new RuntimeException("Error al comunicarse con lotto-ws-bonus-freebet: " + e.getMessage(), e);
        } catch (WebClientException e) {
            logger.error("Error de conexión al ejecutar bonus - Tipo: {}, CampaignID: {}, customerId: {}, Error: {}", 
                rewardType, req.CampaignID(), req.customerId(), e.getMessage(), e);
            throw new RuntimeException("Error al comunicarse con lotto-ws-bonus-freebet: " + e.getMessage(), e);
        } catch (Exception e) {
            logger.error("Error inesperado al ejecutar bonus - Tipo: {}, CampaignID: {}, customerId: {}, Error: {}", 
                rewardType, req.CampaignID(), req.customerId(), e.getMessage(), e);
            throw new RuntimeException("Error al ejecutar bonus: " + e.getMessage(), e);
        }
    }

    private void validateBonusExec(BonusExec req) {
        if (req.CampaignID() <= 0) {
            throw new IllegalArgumentException("CampaignID debe ser mayor que 0");
        }
        if (req.customerId() == null || req.customerId().trim().isEmpty()) {
            throw new IllegalArgumentException("customerId no puede estar vacío");
        }
        if (req.value() < 0) {
            throw new IllegalArgumentException("value no puede ser negativo");
        }
    }

    /**
     * Ejecuta el stored procedure SOWERAPICMS_SET_BONUS a través del microservicio lotto-ws-bonus-freebet
     */
    private void executeSetBonus(BonusRequest request, BonusExec originalReq) {
        logger.debug("Ejecutando setBonus - CampaignID: {}, customerId: {}, value: {}", 
            originalReq.CampaignID(), originalReq.customerId(), originalReq.value());
        
        webClient.post()
            .uri("/api/bonus/setBonus") // Ajustar según el endpoint real del microservicio
            .contentType(MediaType.APPLICATION_JSON)
            .bodyValue(request)
            .retrieve()
            .toBodilessEntity()
            .block(); // Usando modo bloqueante
    }

    /**
     * Ejecuta el stored procedure SOWERAPICMS_SET_FREEBET a través del microservicio lotto-ws-bonus-freebet
     */
    private void executeSetFreebet(BonusRequest request, BonusExec originalReq) {
        logger.debug("Ejecutando setFreebet - CampaignID: {}, customerId: {}, value: {}", 
            originalReq.CampaignID(), originalReq.customerId(), originalReq.value());
        
        webClient.post()
            .uri("/api/bonus/setFreebet") // Ajustar según el endpoint real del microservicio
            .contentType(MediaType.APPLICATION_JSON)
            .bodyValue(request)
            .retrieve()
            .toBodilessEntity()
            .block(); // Usando modo bloqueante
    }

    /**
     * Ejecuta el stored procedure SOWERAPICMS_SET_FREEROUND a través del microservicio lotto-ws-bonus-freebet
     */
    private void executeSetFreeround(BonusRequest request, BonusExec originalReq) {
        logger.debug("Ejecutando setFreeround - CampaignID: {}, customerId: {}, value: {}", 
            originalReq.CampaignID(), originalReq.customerId(), originalReq.value());
        
        webClient.post()
            .uri("/api/bonus/setFreeround") // Ajustar según el endpoint real del microservicio
            .contentType(MediaType.APPLICATION_JSON)
            .bodyValue(request)
            .retrieve()
            .toBodilessEntity()
            .block(); // Usando modo bloqueante
    }

    /**
     * Ejecuta el stored procedure SOWERAPICMS_SET_CLIENT_CAMPAIGN a través del microservicio lotto-ws-bonus-freebet
     */
    private void executeSetClientCampaign(BonusRequest request, BonusExec originalReq) {
        logger.debug("Ejecutando setClientCampaign - CampaignID: {}, customerId: {}, value: {}", 
            originalReq.CampaignID(), originalReq.customerId(), originalReq.value());
        
        webClient.post()
            .uri("/api/bonus/setClientCampaign") // Ajustar según el endpoint real del microservicio
            .contentType(MediaType.APPLICATION_JSON)
            .bodyValue(request)
            .retrieve()
            .toBodilessEntity()
            .block(); // Usando modo bloqueante
    }
}