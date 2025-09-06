// ruta: src/main/java/com/sectorpublico/firma/FirmaApplication.java
package com.sectorpublico.firma;

import org.bouncycastle.jce.provider.BouncyCastleProvider; // <-- AÑADE ESTE IMPORT
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import java.security.Security; // <-- Y ESTE IMPORT

@SpringBootApplication
public class FirmaApplication {

	// --- AÑADE ESTE BLOQUE DE CÓDIGO ---
	static {
		// Esta línea registra Bouncy Castle como un proveedor de seguridad global.
		// Resuelve problemas de parsing con certificados de formatos especiales.
		Security.addProvider(new BouncyCastleProvider());
	}
	// --- FIN DEL BLOQUE A AÑADIR ---

	public static void main(String[] args) {
		SpringApplication.run(FirmaApplication.class, args);
	}

}