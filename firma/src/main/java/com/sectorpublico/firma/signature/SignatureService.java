package com.sectorpublico.firma.signature;

import com.sectorpublico.firma.document.DocumentRepository;
import com.sectorpublico.firma.signature.crypto.KeystoreLoader;
import com.sectorpublico.firma.signature.crypto.KeystoreLoader.SigningCredentials;
import com.sectorpublico.firma.signature.crypto.LtvService;
import com.sectorpublico.firma.signature.crypto.PdfSigningService;
import com.sectorpublico.firma.template.SignatureFieldRepository;
import org.springframework.stereotype.Service;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.util.NoSuchElementException;

@Service
public class SignatureService {

    private final DocumentRepository documentRepository;
    private final SignatureFieldRepository signatureFieldRepository;

    public SignatureService(DocumentRepository documentRepository, SignatureFieldRepository signatureFieldRepository) {
        this.documentRepository = documentRepository;
        this.signatureFieldRepository = signatureFieldRepository;
    }

    public byte[] signDocument(
            InputStream documentInputStream,
            InputStream certificateInputStream,
            char[] password,
            Long documentId,
            Long signatureFieldId) {
        // Buscamos los registros en la BD (esto no cambia)
        documentRepository.findById(documentId)
                .orElseThrow(() -> new NoSuchElementException("Documento no encontrado con ID: " + documentId));
        signatureFieldRepository.findById(signatureFieldId)
                .orElseThrow(
                        () -> new NoSuchElementException("Campo de firma no encontrado con ID: " + signatureFieldId));

        try {
            // Paso 1: Firmar el documento (firma invisible pero criptográficamente
            // completa)
            SigningCredentials credentials = KeystoreLoader.loadCredentials(certificateInputStream, password);
            String signerName = credentials.getSignerName();
            PdfSigningService pdfSigner = new PdfSigningService(credentials.getPrivateKey(),
                    credentials.getCertificateChain());

            ByteArrayOutputStream signedPdfOutputStream = new ByteArrayOutputStream();
            pdfSigner.signPdf(documentInputStream, signedPdfOutputStream, signerName);
            byte[] signedPdfBytes = signedPdfOutputStream.toByteArray();

            // Paso 2: Añadir la información LTV al PDF recién firmado
            LtvService ltvService = new LtvService();
            byte[] ltvSignedPdfBytes = ltvService.addLtv(signedPdfBytes);

            // Devolvemos el PDF final con LTV habilitado
            return ltvSignedPdfBytes;

        } catch (Exception e) {
            throw new RuntimeException("Error durante el proceso de firma LTV: " + e.getMessage(), e);
        }
    }
}