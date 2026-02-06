package com.optimove.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.optimove.model.ProcessingFailure;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardOpenOption;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Servicio para persistir fallos de procesamiento
 * Permite reprocesamiento posterior de clientes que no recibieron su bono
 */
@Service
public class FailurePersistenceService {

    private static final Logger logger = LoggerFactory.getLogger(FailurePersistenceService.class);
    private static final String FAILURES_DIR = "failures";
    private static final DateTimeFormatter FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd_HH-mm-ss");
    private final ObjectMapper objectMapper = new ObjectMapper();

    public FailurePersistenceService() {
        try {
            Path dir = Paths.get(FAILURES_DIR);
            if (!Files.exists(dir)) {
                Files.createDirectories(dir);
                logger.info("Directorio de fallos creado: {}", dir.toAbsolutePath());
            }
        } catch (IOException e) {
            logger.error("Error al crear directorio de fallos: {}", e.getMessage(), e);
        }
    }

    /**
     * Persiste un fallo de procesamiento en un archivo
     */
    public void persistFailure(ProcessingFailure failure) {
        try {
            String filename = String.format("campaign_%d_%s.jsonl", 
                failure.CampaignID(), 
                LocalDateTime.now().format(FORMATTER));
            Path filePath = Paths.get(FAILURES_DIR, filename);
            
            String jsonLine = toJsonLine(failure) + "\n";
            Files.write(filePath, jsonLine.getBytes(), StandardOpenOption.CREATE, StandardOpenOption.APPEND);
            
            logger.warn("Fallo persistido - CampaignID: {}, customerId: {}, Error: {}", 
                failure.CampaignID(), failure.customerId(), failure.errorMessage());
        } catch (IOException e) {
            logger.error("Error al persistir fallo para cliente {}: {}", 
                failure.customerId(), e.getMessage(), e);
        }
    }

    /**
     * Lee todos los fallos de una campaña específica
     */
    public List<ProcessingFailure> getFailuresByCampaign(int campaignID) {
        List<ProcessingFailure> failures = new ArrayList<>();
        try {
            Path dir = Paths.get(FAILURES_DIR);
            if (!Files.exists(dir)) {
                return failures;
            }

            List<Path> files = Files.list(dir)
                .filter(path -> path.getFileName().toString().startsWith("campaign_" + campaignID + "_"))
                .collect(Collectors.toList());

            for (Path file : files) {
                List<String> lines = Files.readAllLines(file);
                for (String line : lines) {
                    if (!line.trim().isEmpty()) {
                        try {
                            ProcessingFailure failure = fromJsonLine(line);
                            if (failure != null && failure.CampaignID() == campaignID) {
                                failures.add(failure);
                            }
                        } catch (Exception e) {
                            logger.warn("Error al parsear línea de fallo: {}", line);
                        }
                    }
                }
            }
        } catch (IOException e) {
            logger.error("Error al leer fallos de campaña {}: {}", campaignID, e.getMessage(), e);
        }
        return failures;
    }

    /**
     * Marca un fallo como reprocesado (elimina del archivo o marca como procesado)
     */
    public void markAsReprocessed(ProcessingFailure failure) {
        logger.info("Fallo marcado como reprocesado - CampaignID: {}, customerId: {}", 
            failure.CampaignID(), failure.customerId());
        // En una implementación más robusta, se podría mover a un archivo de "procesados"
    }

    private String toJsonLine(ProcessingFailure failure) {
        try {
            // Usar Jackson para serializar a JSON
            return objectMapper.writeValueAsString(failure);
        } catch (Exception e) {
            logger.error("Error al serializar fallo a JSON: {}", e.getMessage(), e);
            // Fallback a formato manual si Jackson falla
            return String.format(
                "{\"CampaignID\":%d,\"customerId\":\"%s\",\"errorMessage\":\"%s\",\"errorType\":\"%s\"," +
                "\"timestamp\":\"%s\",\"retryCount\":%d,\"rewardType\":\"%s\",\"rewardValue\":%.2f}",
                failure.CampaignID(),
                escapeJson(failure.customerId()),
                escapeJson(failure.errorMessage()),
                escapeJson(failure.errorType()),
                failure.timestamp(),
                failure.retryCount(),
                escapeJson(failure.rewardType()),
                failure.rewardValue()
            );
        }
    }

    private ProcessingFailure fromJsonLine(String jsonLine) {
        try {
            return objectMapper.readValue(jsonLine, ProcessingFailure.class);
        } catch (Exception e) {
            logger.warn("Error al parsear línea JSON: {}, Error: {}", jsonLine, e.getMessage());
            return null;
        }
    }

    private String escapeJson(String value) {
        if (value == null) return "";
        return value.replace("\"", "\\\"").replace("\n", "\\n").replace("\r", "\\r");
    }
}
