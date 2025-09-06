// ruta: src/main/java/com/sectorpublico/firma/signature/SignatureController.java
package com.sectorpublico.firma.signature;

import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;

@RestController
@RequestMapping("/api/signatures") // Todas las rutas de este controlador empezarán con /api/signatures
public class SignatureController {

    private final SignatureService signatureService;

    // Inyectamos el SignatureService que creamos en el paso anterior
    public SignatureController(SignatureService signatureService) {
        this.signatureService = signatureService;
    }

    @PostMapping(value = "/sign", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<?> signDocument(
            @RequestPart("document") MultipartFile documentFile,
            @RequestPart("certificate") MultipartFile certificateFile,
            @RequestParam("password") String password,
            @RequestParam("documentId") Long documentId,
            @RequestParam("signatureFieldId") Long signatureFieldId) {

        try {
            // 1. Llamamos a nuestro servicio con los datos de la petición
            byte[] signedDocumentBytes = signatureService.signDocument(
                    documentFile.getInputStream(),
                    certificateFile.getInputStream(),
                    password.toCharArray(),
                    documentId,
                    signatureFieldId);

            // 2. Preparamos la respuesta para el cliente
            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_PDF);
            // Esta cabecera le dice al navegador que debe descargar el archivo
            headers.setContentDispositionFormData("attachment", "signed_document.pdf");

            // 3. Devolvemos el PDF firmado con un estado HTTP 200 (OK)
            return new ResponseEntity<>(signedDocumentBytes, headers, HttpStatus.OK);

        } catch (IOException e) {
            // Manejo de errores de lectura de archivos
            return ResponseEntity
                    .status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body("Error al leer los archivos: " + e.getMessage());
        } catch (Exception e) {
            // Manejo de otros errores (ej: certificado inválido, documento no encontrado)
            return ResponseEntity
                    .status(HttpStatus.BAD_REQUEST)
                    .body("Error durante el proceso de firma: " + e.getMessage());
        }
    }
}