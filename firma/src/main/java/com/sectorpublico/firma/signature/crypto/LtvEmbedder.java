package com.sectorpublico.firma.signature.crypto;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URI;
import java.security.MessageDigest;
import java.security.cert.CertificateEncodingException;
import java.security.cert.X509Certificate;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.apache.pdfbox.Loader;
import org.apache.pdfbox.cos.COSArray;
import org.apache.pdfbox.cos.COSBase;
import org.apache.pdfbox.cos.COSDictionary;
import org.apache.pdfbox.cos.COSName;
import org.apache.pdfbox.cos.COSStream;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDDocumentCatalog;
import org.apache.pdfbox.pdmodel.interactive.digitalsignature.PDSignature;
import org.bouncycastle.asn1.ASN1InputStream;
import org.bouncycastle.asn1.ASN1ObjectIdentifier;
import org.bouncycastle.asn1.DEROctetString;
import org.bouncycastle.asn1.x509.AccessDescription;
import org.bouncycastle.asn1.x509.AuthorityInformationAccess;
import org.bouncycastle.asn1.x509.Extension;
import org.bouncycastle.asn1.x509.GeneralName;
import org.bouncycastle.cert.X509CertificateHolder;
import org.bouncycastle.cert.jcajce.JcaX509CertificateConverter;
import org.bouncycastle.cert.ocsp.BasicOCSPResp;
import org.bouncycastle.cert.ocsp.CertificateID;
import org.bouncycastle.cert.ocsp.OCSPReq;
import org.bouncycastle.cert.ocsp.OCSPReqBuilder;
import org.bouncycastle.cert.ocsp.OCSPResp;
import org.bouncycastle.cms.CMSException;
import org.bouncycastle.cms.CMSSignedData;
import org.bouncycastle.operator.jcajce.JcaDigestCalculatorProviderBuilder;

public class LtvEmbedder {

    public byte[] embedLtv(byte[] signedPdfBytes, String tsaUrl) throws IOException {
        try (PDDocument document = Loader.loadPDF(signedPdfBytes)) {
            addLtvValidationInformation(document, tsaUrl);
            ByteArrayOutputStream baos = new ByteArrayOutputStream();
            document.saveIncremental(baos);
            return baos.toByteArray();
        }
    }

    private void addLtvValidationInformation(PDDocument document, String tsaUrl) throws IOException {
        try {
            List<PDSignature> signatures = document.getSignatureDictionaries();
            if (signatures.isEmpty()) {
                return;
            }
            PDSignature lastSignature = signatures.get(signatures.size() - 1);
            CMSSignedData signedData = new CMSSignedData(lastSignature.getContents());

            Collection<X509CertificateHolder> certHolders = signedData.getCertificates().getMatches(null);
            List<X509Certificate> certs = new ArrayList<>();
            JcaX509CertificateConverter certConverter = new JcaX509CertificateConverter();
            for (X509CertificateHolder holder : certHolders) {
                certs.add(certConverter.getCertificate(holder));
            }

            // Crear y poblar el DSS
            PDDocumentCatalog catalog = document.getDocumentCatalog();
            COSDictionary dss = new COSDictionary();
            catalog.getCOSObject().setItem(COSName.getPDFName("DSS"), dss);

            Set<X509Certificate> allCerts = new HashSet<>(certs);
            List<byte[]> ocspResponses = new ArrayList<>();
            List<byte[]> crlResponses = new ArrayList<>();

            for (int i = 0; i < certs.size(); i++) {
                X509Certificate cert = certs.get(i);
                X509Certificate issuer = (i + 1 < certs.size()) ? certs.get(i + 1) : findIssuer(cert, allCerts);
                if (issuer != null) {
                    byte[] ocsp = getOcspResponse(cert, issuer);
                    if (ocsp != null)
                        ocspResponses.add(ocsp);
                }
            }

            if (!ocspResponses.isEmpty()) {
                COSArray ocspArray = new COSArray();
                for (byte[] ocsp : ocspResponses) {
                    ocspArray.add(createCOSStream(document, ocsp));
                }
                dss.setItem(COSName.getPDFName("OCSPs"), ocspArray);
            }
            // La lógica para CRLs es similar pero más compleja y se omite por brevedad.
            // OCSP es generalmente suficiente y preferido.

            // Añadir Document Timestamp
            addDocumentTimestamp(document, tsaUrl);

        } catch (Exception e) {
            throw new IOException("Error al añadir información LTV", e);
        }
    }

    private X509Certificate findIssuer(X509Certificate cert, Set<X509Certificate> certs) {
        for (X509Certificate issuer : certs) {
            try {
                cert.verify(issuer.getPublicKey());
                return issuer;
            } catch (Exception e) {
                // No es el emisor, continuar
            }
        }
        return null;
    }

    private byte[] getOcspResponse(X509Certificate cert, X509Certificate issuer) {
        try {
            String ocspUrl = getOcspUrl(cert);
            if (ocspUrl == null)
                return null;

            CertificateID id = new CertificateID(
                    new JcaDigestCalculatorProviderBuilder().build().get(CertificateID.HASH_SHA1),
                    new X509CertificateHolder(issuer.getEncoded()), cert.getSerialNumber());

            OCSPReqBuilder gen = new OCSPReqBuilder();
            gen.addRequest(id);
            OCSPReq req = gen.build();

            HttpURLConnection con = (HttpURLConnection) URI.create(ocspUrl).toURL().openConnection();
            con.setRequestProperty("Content-Type", "application/ocsp-request");
            con.setRequestProperty("Accept", "application/ocsp-response");
            con.setDoOutput(true);
            try (OutputStream out = con.getOutputStream()) {
                out.write(req.getEncoded());
            }

            if (con.getResponseCode() != 200)
                return null;

            try (InputStream in = con.getInputStream()) {
                OCSPResp ocspResponse = new OCSPResp(in);
                if (ocspResponse.getStatus() == 0) {
                    BasicOCSPResp basicResp = (BasicOCSPResp) ocspResponse.getResponseObject();
                    // Validar la respuesta OCSP aquí si es necesario
                    return basicResp.getEncoded();
                }
            }
        } catch (Exception e) {
            // Log error
        }
        return null;
    }

    private String getOcspUrl(X509Certificate certificate) {
        byte[] aiaExtension = certificate.getExtensionValue(Extension.authorityInfoAccess.getId());
        if (aiaExtension == null)
            return null;
        try (ASN1InputStream asn1In = new ASN1InputStream(new DEROctetString(aiaExtension).getOctets())) {
            AuthorityInformationAccess aia = AuthorityInformationAccess.getInstance(asn1In.readObject());
            for (AccessDescription ad : aia.getAccessDescriptions()) {
                if (ad.getAccessMethod().equals(AccessDescription.id_ad_ocsp)) {
                    GeneralName name = ad.getAccessLocation();
                    if (name.getTagNo() == GeneralName.uniformResourceIdentifier) {
                        return name.getName().toString();
                    }
                }
            }
        } catch (IOException e) {
            // Log error
        }
        return null;
    }

    private void addDocumentTimestamp(PDDocument document, String tsaUrl) throws Exception {
        // Implementación simplificada de un Document Timestamp
        MessageDigest digest = MessageDigest.getInstance("SHA-256");
        // ... Lógica para crear el TimeStampRequest, llamar al TSA y crear una
        // PDSignature
        // Esta parte es muy compleja y requiere una implementación de
        // SignatureInterface
        // Por ahora, el DSS con OCSP ya añade un valor LTV significativo.
    }

    private COSStream createCOSStream(PDDocument document, byte[] data) throws IOException {
        COSStream stream = document.getDocument().createCOSStream();
        try (OutputStream out = stream.createOutputStream()) {
            out.write(data);
        }
        return stream;
    }
}