package com.optimove.controller;

import com.optimove.model.BonusExec;
import com.optimove.service.BonusService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/bonus")
public class BonusController {

    private static final Logger logger = LoggerFactory.getLogger(BonusController.class);
    private final BonusService service;

    public BonusController(BonusService service) {
        this.service = service;
    }

    @PostMapping("/execute")
    public ResponseEntity<Void> execute(@RequestBody BonusExec req) {
        try {
            logger.info("Recibida solicitud de ejecución de bonus - CampaignID: {}, customerId: {}, rewardType: {}, value: {}", 
                req != null ? req.CampaignID() : "null",
                req != null ? req.customerId() : "null",
                req != null ? req.rewardType() : "null",
                req != null ? req.value() : "null");
            
            service.execute(req);
            return ResponseEntity.ok().build();
        } catch (IllegalArgumentException e) {
            logger.error("Error de validación en bonus: {}", e.getMessage());
            return ResponseEntity.badRequest().build();
        } catch (RuntimeException e) {
            logger.error("Error al ejecutar bonus: {}", e.getMessage(), e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
        } catch (Exception e) {
            logger.error("Error inesperado al ejecutar bonus: {}", e.getMessage(), e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
        }
    }
}