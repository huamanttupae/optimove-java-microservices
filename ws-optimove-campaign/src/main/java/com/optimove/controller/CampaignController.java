package com.optimove.controller;

import com.optimove.model.CampaignStart;
import com.optimove.service.CampaignOrchestrator;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/campaign")
public class CampaignController {

    private static final Logger logger = LoggerFactory.getLogger(CampaignController.class);
    private final CampaignOrchestrator orchestrator;

    public CampaignController(CampaignOrchestrator orchestrator) {
        this.orchestrator = orchestrator;
    }

    @PostMapping("/start")
    public ResponseEntity<Void> start(@RequestBody CampaignStart req) {
        try {
            logger.info("Iniciando procesamiento de campaña - CampaignID: {}, EventTypeID: {}", 
                req != null ? req.CampaignID() : "null",
                req != null ? req.EventTypeID() : "null");
            
            orchestrator.process(req);
            return ResponseEntity.ok().build();
        } catch (IllegalArgumentException e) {
            logger.error("Error de validación en campaña: {}", e.getMessage());
            return ResponseEntity.badRequest().build();
        } catch (RuntimeException e) {
            logger.error("Error al procesar campaña: {}", e.getMessage(), e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
        } catch (Exception e) {
            logger.error("Error inesperado al procesar campaña: {}", e.getMessage(), e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
        }
    }
}