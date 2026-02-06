package com.optimove.controller;

import com.optimove.model.OptimoveEvent;
import com.optimove.service.CampaignDispatcher;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/optimove")
public class OptimoveListenerController {

    private static final Logger logger = LoggerFactory.getLogger(OptimoveListenerController.class);
    private final CampaignDispatcher dispatcher;

    public OptimoveListenerController(CampaignDispatcher dispatcher) {
        this.dispatcher = dispatcher;
    }

    /**
     * Endpoint que recibe webhooks de Optimove API
     * Registrado mediante POST /General/RegisterEventListener en Optimove
     * Documentación: https://developer.optimove.com/reference/post_general-registereventlistener
     */
/*    @PostMapping("/event-listener")
    public ResponseEntity<Void> listen(@RequestBody OptimoveEvent event) {
        try {
            logger.info("Recibido evento de Optimove - CampaignID: {}, EventTypeID: {}, TimeStamp: {}", 
                event != null ? event.CampaignID() : "null",
                event != null ? event.EventTypeID() : "null",
                event != null ? event.TimeStamp() : "null");
            
            dispatcher.dispatch(event);
            return ResponseEntity.ok().build();
        } catch (IllegalArgumentException e) {
            logger.error("Error de validación en evento: {}", e.getMessage());
            return ResponseEntity.badRequest().build();
        } catch (RuntimeException e) {
            logger.error("Error al procesar evento: {}", e.getMessage(), e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
        } catch (Exception e) {
            logger.error("Error inesperado al procesar evento: {}", e.getMessage(), e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
        }
    }*/

    @PostMapping("/event-listener")
    public ResponseEntity<Void> listen(@RequestBody OptimoveEvent event){

        logger.info(
                "Evento recibido de Optimove - CampaingID: {}, EventTypeID: {}, TimeStamp: {}",
                event != null ? event.CampaignID() : "null",
                event != null ? event.EventTypeID() : "null",
                event != null ? event.TimeStamp() : "null"

        );
        try{
            dispatcher.dispatch(event);
        } catch (Exception e){
            // Optimove NO debe recibir errores internos
            logger.error(
                    "Error interno al despachar evento de Optimove. El evento será manejado internamente",e
            );
        }
        return ResponseEntity.ok().build();
    }


}