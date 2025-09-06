package com.sectorpublico.firma.document.model;

public enum DocumentStatus {
    UPLOADED, // Recién subido, sin firmar
    IN_PROGRESS, // En proceso de firma (para flujos de múltiples firmas)
    SIGNED, // Completamente firmado
    REJECTED // Rechazado
}