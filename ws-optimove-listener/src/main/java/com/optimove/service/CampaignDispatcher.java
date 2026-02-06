package com.optimove.service;

import com.optimove.model.OptimoveEvent;
import io.netty.handler.timeout.ReadTimeoutException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.web.reactive.function.client.WebClientException;
import org.springframework.web.reactive.function.client.WebClientResponseException;

import reactor.netty.http.client.HttpClient;
import org.springframework.http.client.reactive.ReactorClientHttpConnector;

import java.time.Duration;

@Service
public class CampaignDispatcher {

    private static final Logger logger = LoggerFactory.getLogger(CampaignDispatcher.class);
    private final WebClient webClient;
    private final String campaignBaseUrl;

    public CampaignDispatcher(
            @Value("${optimove.campaign.base-url}") String campaignBaseUrl
    ) {
        this.campaignBaseUrl = campaignBaseUrl;

        HttpClient httpClient  = HttpClient.create()
                .responseTimeout(Duration.ofSeconds(2));

//        this.webClient = WebClient.builder()
//                .build();
         this.webClient = WebClient.builder()
                 .clientConnector(new ReactorClientHttpConnector(httpClient))
                 .build();
    }

    /* public void dispatch(OptimoveEvent event) {
         if (event == null) {
             logger.error("Intento de dispatch con evento null");
             throw new IllegalArgumentException("El evento no puede ser null");
         }

         validateEvent(event);

         try {
             logger.info("Despachando evento - CampaignID: {}, EventTypeID: {}, TimeStamp: {}",
                 event.CampaignID(), event.EventTypeID(), event.TimeStamp());

             HttpStatusCode statusCode = webClient.post()
 //                .uri("http://ws-optimove-campaign/api/campaign/start")
                 .uri( campaignBaseUrl +"/api/campaign/start")
                 .contentType(MediaType.APPLICATION_JSON)
                 .bodyValue(event)
                 .retrieve()
                 .toBodilessEntity()
                 .block() // Usando modo bloqueante
                 .getStatusCode();

             if (statusCode.value() >= 200 && statusCode.value() < 300) {
                 logger.info("Evento despachado exitosamente - CampaignID: {}", event.CampaignID());
             } else {
                 logger.warn("Evento despachado con código de estado: {} - CampaignID: {}",
                     statusCode, event.CampaignID());
             }
         } catch (WebClientResponseException e) {
             logger.error("Error HTTP al despachar evento - CampaignID: {}, Status: {}, Error: {}",
                 event.CampaignID(), e.getStatusCode(), e.getMessage(), e);
             throw new RuntimeException("Error al comunicarse con ws-optimove-campaign: " + e.getMessage(), e);
         } catch (WebClientException e) {
             logger.error("Error de conexión al despachar evento - CampaignID: {}, Error: {}",
                 event.CampaignID(), e.getMessage(), e);
             throw new RuntimeException("Error al comunicarse con ws-optimove-campaign: " + e.getMessage(), e);
         }
     }*/
    public void dispatch(OptimoveEvent event) {

        if (event == null) {
            logger.warn("Evento Optimove recibido como null, se ignora");
            return;
        }
        try {
            validateEvent(event);

        } catch (IllegalArgumentException e) {
            logger.warn(
                    "Evento Optimove inválido (CampaignID: {}). Motivo: {}",
                    event.CampaignID(),
                    e.getMessage());
            return;
        }

        logger.info(
                "Despachando evento Optimove  -  CampaignID: {}, EventTypeID: {}",
                event.CampaignID(),
                event.EventTypeID()
        );

        try {
            webClient.post()
                    .uri(campaignBaseUrl + "/api/campaign/start")
                    .contentType(MediaType.APPLICATION_JSON)
                    .bodyValue(event)
                    .retrieve()
                    .toBodilessEntity()
                    .block();
            logger.info(
                    "Evento Optimove despachado correctamente - CampaignID: {}",
                    event.CampaignID()
            );
        } catch (WebClientResponseException e) {
            // Error HTTP (4xx / 5xx)
            logger.error(
                    "Error HTTP desde campaign-service - CampaignID: {}, Status: {}",
                    event.CampaignID(),
                    e.getStatusCode()
            );
        } catch (WebClientException e) {
            // Timeout / conexión / red
            if(e.getCause() instanceof ReadTimeoutException){
                logger.warn(
                        "Timeout al comunicarse con campaign-service - CampaignID: {}",
                        event.CampaignID()
                );
            }else{
                logger.error(
                        "Error de comunicación con campaign-service - CampaignID: {}",
                        event.CampaignID(),
                        e
                );
            }

        } catch (Exception e) {
            logger.error(
                    "Error inesperado al despachar evento Optimove - CampaignID: {}",
                    event.CampaignID(),
                    e
            );
        }
    }

    private void validateEvent(OptimoveEvent event) {
        if (event.CampaignID() <= 0) {
            throw new IllegalArgumentException("CampaignID inválido");
        }
        if (event.EventTypeID() <= 0) {
            throw new IllegalArgumentException("EventTypeID inválido");
        }
        if (event.TimeStamp() == null || event.TimeStamp().isBlank()) {
            throw new IllegalArgumentException("TimeStamp vacío");
        }
    }
}