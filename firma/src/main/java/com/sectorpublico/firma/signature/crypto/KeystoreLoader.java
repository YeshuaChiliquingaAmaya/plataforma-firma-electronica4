// ruta: src/main/java/com/sectorpublico/firma/signature/crypto/KeystoreLoader.java
package com.sectorpublico.firma.signature.crypto;

import java.io.IOException;
import java.io.InputStream;
import java.security.KeyStore;
import java.security.KeyStoreException;
import java.security.NoSuchAlgorithmException;
import java.security.PrivateKey;
import java.security.UnrecoverableKeyException;
import java.security.cert.Certificate;
import java.security.cert.CertificateException;
import java.security.cert.X509Certificate;
import java.util.Arrays;
import java.util.Enumeration;

public class KeystoreLoader {

    // Una clase interna para mantener juntas las credenciales de firma
    public static class SigningCredentials {
        private final PrivateKey privateKey;
        private final Certificate[] certificateChain;
        private final String signerName;

        public SigningCredentials(PrivateKey privateKey, Certificate[] certificateChain) {
            this.privateKey = privateKey;
            this.certificateChain = certificateChain;
            // Extraemos el nombre del firmante del primer certificado en la cadena
            this.signerName = extractSignerName((X509Certificate) certificateChain[0]);
        }

        private String extractSignerName(X509Certificate cert) {
            // Extrae el Common Name (CN) del sujeto del certificado.
            String dn = cert.getSubjectX500Principal().getName();
            // Lógica simple para extraer CN, puede requerir una implementación más robusta.
            return Arrays.stream(dn.split(","))
                    .filter(s -> s.trim().startsWith("CN="))
                    .map(s -> s.trim().substring(3))
                    .findFirst()
                    .orElse("Nombre no encontrado");
        }

        // Getters
        public PrivateKey getPrivateKey() {
            return privateKey;
        }

        public Certificate[] getCertificateChain() {
            return certificateChain;
        }

        public String getSignerName() {
            return signerName;
        }
    }

    public static SigningCredentials loadCredentials(InputStream p12InputStream, char[] password)
            throws KeyStoreException, IOException, NoSuchAlgorithmException, CertificateException,
            UnrecoverableKeyException {

        if (p12InputStream == null) {
            throw new IllegalArgumentException("El InputStream del certificado no puede ser nulo.");
        }

        KeyStore keystore = KeyStore.getInstance("PKCS12");
        keystore.load(p12InputStream, password);

        String alias = findAlias(keystore);

        PrivateKey privateKey = (PrivateKey) keystore.getKey(alias, password);
        if (privateKey == null) {
            throw new UnrecoverableKeyException(
                    "No se pudo extraer la clave privada del keystore. Verifique la contraseña.");
        }

        Certificate[] certificateChain = keystore.getCertificateChain(alias);
        if (certificateChain == null || certificateChain.length == 0) {
            throw new KeyStoreException("No se encontró una cadena de certificados para el alias: " + alias);
        }

        return new SigningCredentials(privateKey, certificateChain);
    }

    private static String findAlias(KeyStore keystore) throws KeyStoreException {
        Enumeration<String> aliases = keystore.aliases();
        while (aliases.hasMoreElements()) {
            String currentAlias = aliases.nextElement();
            if (keystore.isKeyEntry(currentAlias)) {
                // Se asume que el primer alias de clave es el correcto.
                return currentAlias;
            }
        }
        throw new KeyStoreException("El keystore no contiene ninguna entrada de clave privada.");
    }
}