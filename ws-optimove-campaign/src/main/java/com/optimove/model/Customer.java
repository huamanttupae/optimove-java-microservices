package com.optimove.model;

import java.util.List;
import java.util.Map;

/**
 * Modelo Customer según documentación de Optimove API GetProcessedCampaignCustomers
 * Response: Array de objetos con la siguiente estructura:
 * - CustomerID: string | null
 * - Código promocional: string | null
 * - ActionId: int32
 * - ChannelIds: Array de INT32 | null
 * - Atributos: objeto | null (con campos adicionales dinámicos)
 */
public record Customer(
    String CustomerID,           // CustomerID según documentación (puede ser null)
    String promotionCode,        // Código promocional (puede ser null)
    int ActionId,                // ActionId: int32 (requerido)
    List<Integer> ChannelIds,    // ChannelIds: Array de INT32 | null
    Map<String, Object> attributes  // Atributos: objeto | null (campos adicionales dinámicos)
) {
    // Constructor de compatibilidad para mantener el código existente
    public Customer(String customerId) {
        this(customerId, null, 0, null, null);
    }
    
    // Método helper para obtener customerId (mantiene compatibilidad con código existente)
    public String customerId() {
        return CustomerID;
    }
}
