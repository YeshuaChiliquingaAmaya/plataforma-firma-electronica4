// LtvService.java
package com.sectorpublico.firma.signature.crypto;

import java.io.IOException;

/**
 * Servicio para incrustar información de validación a largo plazo (LTV) en un
 * PDF.
 */
public class LtvService {

    /**
     * Añade información LTV (revocación y sello de tiempo de documento) a un PDF ya
     * firmado.
     * 
     * @param signedPdfBytes Los bytes del PDF que ya tiene una firma.
     * @return Los bytes del PDF final con la información LTV incrustada.
     * @throws IOException Si ocurre un error al procesar el PDF.
     */
    public byte[] addLtv(byte[] signedPdfBytes) throws IOException {
        // 1. Define la URL del servicio de Sello de Tiempo (TSA)
        String tsaUrl = "http://timestamp.sectigo.com";

        // 2. Crea una instancia de nuestra clase de ayuda LtvEmbedder
        LtvEmbedder ltvEmbedder = new LtvEmbedder();

        // 3. Llama al método que hace todo el trabajo y devuelve los bytes del PDF
        // actualizado
        return ltvEmbedder.embedLtv(signedPdfBytes, tsaUrl);
    }
}