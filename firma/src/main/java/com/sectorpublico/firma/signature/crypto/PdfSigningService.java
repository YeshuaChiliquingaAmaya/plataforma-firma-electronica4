package com.sectorpublico.firma.signature.crypto;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.math.BigInteger;
import java.net.HttpURLConnection;
import java.net.URI;
import java.security.MessageDigest;
import java.security.PrivateKey;
import java.security.cert.Certificate;
import java.security.cert.X509Certificate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Calendar;
import java.util.List;
import java.util.stream.Collectors;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.interactive.digitalsignature.PDSignature;
import org.apache.pdfbox.pdmodel.interactive.digitalsignature.SignatureInterface;
import org.apache.pdfbox.pdmodel.interactive.digitalsignature.SignatureOptions;
import org.bouncycastle.asn1.ASN1InputStream;
import org.bouncycastle.asn1.ASN1ObjectIdentifier;
import org.bouncycastle.asn1.DERIA5String;
import org.bouncycastle.asn1.DEROctetString;
import org.bouncycastle.asn1.DERSequence;
import org.bouncycastle.asn1.DERSet;
import org.bouncycastle.asn1.cms.AttributeTable;
import org.bouncycastle.asn1.cms.CMSAttributes;
import org.bouncycastle.asn1.nist.NISTObjectIdentifiers;
import org.bouncycastle.asn1.ocsp.OCSPResponse;
import org.bouncycastle.asn1.pkcs.PKCSObjectIdentifiers;
import org.bouncycastle.asn1.x509.AccessDescription;
import org.bouncycastle.asn1.x509.AuthorityInformationAccess;
import org.bouncycastle.asn1.x509.Extension;
import org.bouncycastle.asn1.x509.GeneralName;
import org.bouncycastle.cert.jcajce.JcaCertStore;
import org.bouncycastle.cert.jcajce.JcaX509CertificateHolder;
import org.bouncycastle.cert.ocsp.CertificateID;
import org.bouncycastle.cert.ocsp.OCSPReq;
import org.bouncycastle.cert.ocsp.OCSPReqBuilder;
import org.bouncycastle.cert.ocsp.OCSPResp;
import org.bouncycastle.cms.CMSSignedData;
import org.bouncycastle.cms.CMSSignedDataGenerator;
import org.bouncycastle.cms.CMSProcessableByteArray;
import org.bouncycastle.cms.CMSTypedData;
import org.bouncycastle.cms.DefaultSignedAttributeTableGenerator;
import org.bouncycastle.cms.SignerInformation;
import org.bouncycastle.cms.SignerInformationStore;
import org.bouncycastle.cms.jcajce.JcaSignerInfoGeneratorBuilder;
import org.bouncycastle.operator.ContentSigner;
import org.bouncycastle.operator.jcajce.JcaContentSignerBuilder;
import org.bouncycastle.operator.jcajce.JcaDigestCalculatorProviderBuilder;
import org.bouncycastle.tsp.TimeStampRequest;
import org.bouncycastle.tsp.TimeStampRequestGenerator;
import org.bouncycastle.tsp.TimeStampResponse;
import org.bouncycastle.tsp.TimeStampToken;
import org.bouncycastle.util.Store;

public class PdfSigningService implements SignatureInterface {

    private final PrivateKey privateKey;
    private final Certificate[] certificateChain;

    public PdfSigningService(PrivateKey privateKey, Certificate[] certificateChain) {
        this.privateKey = privateKey;
        this.certificateChain = certificateChain;
    }

    public void signPdf(InputStream unsignedPdf, OutputStream signedPdf, String signerName) throws IOException {
        byte[] pdfBytes = unsignedPdf.readAllBytes();
        try (PDDocument document = Loader.loadPDF(pdfBytes)) {
            PDSignature signature = new PDSignature();
            signature.setFilter(PDSignature.FILTER_ADOBE_PPKLITE);
            signature.setSubFilter(PDSignature.SUBFILTER_ADBE_PKCS7_DETACHED);
            signature.setName(signerName);
            signature.setSignDate(Calendar.getInstance());

            SignatureOptions signatureOptions = new SignatureOptions();
            signatureOptions.setPreferredSignatureSize(20000);

            document.addSignature(signature, this, signatureOptions);
            document.saveIncremental(signedPdf);
        }
    }

    @Override
    public byte[] sign(InputStream content) throws IOException {
        try {
            byte[] documentBytes = content.readAllBytes();
            List<X509Certificate> certList = Arrays.stream(this.certificateChain).map(c -> (X509Certificate) c)
                    .collect(Collectors.toList());
            Store<X509Certificate> certs = new JcaCertStore(certList);
            X509Certificate signerCert = certList.get(0);

            CMSSignedDataGenerator gen = new CMSSignedDataGenerator();
            ContentSigner sha256Signer = new JcaContentSignerBuilder("SHA256WithRSA").build(this.privateKey);

            org.bouncycastle.asn1.ASN1EncodableVector signedAttributes = new org.bouncycastle.asn1.ASN1EncodableVector();
            signedAttributes.add(new org.bouncycastle.asn1.cms.Attribute(CMSAttributes.contentType,
                    new DERSet(PKCSObjectIdentifiers.data)));
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            signedAttributes.add(new org.bouncycastle.asn1.cms.Attribute(CMSAttributes.messageDigest,
                    new DERSet(new DEROctetString(md.digest(documentBytes)))));

            JcaSignerInfoGeneratorBuilder signerInfoGeneratorBuilder = new JcaSignerInfoGeneratorBuilder(
                    new JcaDigestCalculatorProviderBuilder().build());
            signerInfoGeneratorBuilder.setSignedAttributeGenerator(
                    new DefaultSignedAttributeTableGenerator(new AttributeTable(signedAttributes)));

            gen.addSignerInfoGenerator(signerInfoGeneratorBuilder.build(sha256Signer, signerCert));
            gen.addCertificates(certs);

            CMSTypedData msg = new CMSProcessableByteArray(documentBytes);
            CMSSignedData signedData = gen.generate(msg, false);

            List<byte[]> ocspResponses = new ArrayList<>();
            for (int i = 0; i < certList.size(); i++) {
                X509Certificate currentCert = certList.get(i);
                if (i + 1 < certList.size()) {
                    X509Certificate issuerCert = certList.get(i + 1);
                    byte[] ocspResponse = OcspClient.getOcspResponse(currentCert, issuerCert);
                    if (ocspResponse != null)
                        ocspResponses.add(ocspResponse);
                }
            }

            byte[] signatureBytes = signedData.getSignerInfos().getSigners().iterator().next().getSignature();
            TimeStampToken timeStampToken = TsaClient.getTimestampToken(signatureBytes);

            org.bouncycastle.asn1.ASN1EncodableVector unsignedAttributes = new org.bouncycastle.asn1.ASN1EncodableVector();
            if (timeStampToken != null) {
                unsignedAttributes.add(
                        new org.bouncycastle.asn1.cms.Attribute(PKCSObjectIdentifiers.id_aa_signatureTimeStampToken,
                                new DERSet(timeStampToken.toCMSSignedData().toASN1Structure())));
            }
            if (!ocspResponses.isEmpty()) {
                org.bouncycastle.asn1.ASN1EncodableVector ocspVector = new org.bouncycastle.asn1.ASN1EncodableVector();
                for (byte[] resp : ocspResponses)
                    ocspVector.add(OCSPResponse.getInstance(resp));
                unsignedAttributes.add(new org.bouncycastle.asn1.cms.Attribute(
                        PKCSObjectIdentifiers.id_aa_ets_revocationValues, new DERSet(new DERSequence(ocspVector))));
            }

            SignerInformation signerInfo = signedData.getSignerInfos().getSigners().iterator().next();
            signerInfo = SignerInformation.replaceUnsignedAttributes(signerInfo,
                    new AttributeTable(unsignedAttributes));

            signedData = CMSSignedData.replaceSigners(signedData, new SignerInformationStore(signerInfo));

            return signedData.getEncoded();
        } catch (Exception e) {
            throw new IOException("Error al crear la firma PKCS#7 PAdES-B-LTA", e);
        }
    }
}

class TsaClient {
    private static final String TSA_URL = "http://timestamp.sectigo.com";

    public static TimeStampToken getTimestampToken(byte[] dataToTimestamp) throws Exception {
        MessageDigest digest = MessageDigest.getInstance("SHA-256");
        byte[] hash = digest.digest(dataToTimestamp);
        TimeStampRequestGenerator tsrqGen = new TimeStampRequestGenerator();
        tsrqGen.setCertReq(true);
        BigInteger nonce = BigInteger.valueOf(System.currentTimeMillis());
        TimeStampRequest tsrq = tsrqGen.generate(NISTObjectIdentifiers.id_sha256, hash, nonce);
        HttpURLConnection tsaConnection = (HttpURLConnection) URI.create(TSA_URL).toURL().openConnection();
        tsaConnection.setDoOutput(true);
        tsaConnection.setDoInput(true);
        tsaConnection.setRequestMethod("POST");
        tsaConnection.setRequestProperty("Content-Type", "application/timestamp-query");
        try (OutputStream out = tsaConnection.getOutputStream()) {
            out.write(tsrq.getEncoded());
        }
        if (tsaConnection.getResponseCode() != HttpURLConnection.HTTP_OK) {
            throw new IOException("TSA request failed with response code: " + tsaConnection.getResponseCode());
        }
        TimeStampResponse tsr = new TimeStampResponse(tsaConnection.getInputStream());
        tsr.validate(tsrq);
        return tsr.getTimeStampToken();
    }
}

class OcspClient {
    public static byte[] getOcspResponse(X509Certificate certificate, X509Certificate issuer) {
        try {
            String ocspUrl = getOcspUrl(certificate);
            if (ocspUrl == null)
                return null;
            OCSPReq request = generateOcspRequest(certificate, issuer);
            HttpURLConnection con = (HttpURLConnection) URI.create(ocspUrl).toURL().openConnection();
            con.setRequestProperty("Content-Type", "application/ocsp-request");
            con.setRequestProperty("Accept", "application/ocsp-response");
            con.setDoOutput(true);
            try (OutputStream out = con.getOutputStream()) {
                out.write(request.getEncoded());
            }
            if (con.getResponseCode() != 200)
                return null;
            try (InputStream in = con.getInputStream()) {
                OCSPResp ocspResponse = new OCSPResp(in);
                return ocspResponse.getEncoded();
            }
        } catch (Exception e) {
            return null;
        }
    }

    private static OCSPReq generateOcspRequest(X509Certificate certificate, X509Certificate issuer) throws Exception {
        CertificateID id = new CertificateID(
                new JcaDigestCalculatorProviderBuilder().build().get(CertificateID.HASH_SHA1),
                new JcaX509CertificateHolder(issuer), certificate.getSerialNumber());
        OCSPReqBuilder gen = new OCSPReqBuilder();
        gen.addRequest(id);
        return gen.build();
    }

    private static String getOcspUrl(X509Certificate certificate) {
        byte[] aiaExtension = certificate.getExtensionValue(Extension.authorityInfoAccess.getId());
        if (aiaExtension == null)
            return null;
        try (ASN1InputStream asn1In1 = new ASN1InputStream(new ByteArrayInputStream(aiaExtension))) {
            DEROctetString octs = (DEROctetString) asn1In1.readObject();
            try (ASN1InputStream asn1In2 = new ASN1InputStream(octs.getOctets())) {
                AuthorityInformationAccess aia = AuthorityInformationAccess.getInstance(asn1In2.readObject());
                for (AccessDescription ad : aia.getAccessDescriptions()) {
                    if (ad.getAccessMethod().equals(AccessDescription.id_ad_ocsp)) {
                        GeneralName name = ad.getAccessLocation();
                        if (name.getTagNo() == GeneralName.uniformResourceIdentifier) {
                            return ((DERIA5String) name.getName()).getString();
                        }
                    }
                }
            }
        } catch (Exception e) {
            // Ignorar
        }
        return null;
    }
}