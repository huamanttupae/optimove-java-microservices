package com.optimove.controller;

import com.optimove.model.ProcessingFailure;
import com.optimove.service.FailurePersistenceService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * Controlador para reprocesar fallos de bonos
 */
@RestController
@RequestMapping("/api/campaign")
public class ReprocessController {

    private static final Logger logger = LoggerFactory.getLogger(ReprocessController.class);
    private final FailurePersistenceService failureService;

    public ReprocessController(FailurePersistenceService failureService) {
        this.failureService = failureService;
    }

    /**
     * Obtiene todos los fallos de una campaña específica
     */
    @GetMapping("/failures/{campaignID}")
    public ResponseEntity<List<ProcessingFailure>> getFailures(@PathVariable int campaignID) {
        try {
            logger.info("Obteniendo fallos para CampaignID: {}", campaignID);
            List<ProcessingFailure> failures = failureService.getFailuresByCampaign(campaignID);
            return ResponseEntity.ok(failures);
        } catch (Exception e) {
            logger.error("Error al obtener fallos para CampaignID: {}, Error: {}", 
                campaignID, e.getMessage(), e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
        }
    }
}
