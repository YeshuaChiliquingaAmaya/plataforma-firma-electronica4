// ruta: src/main/java/com/sectorpublico/firma/template/SignatureFieldRepository.java
package com.sectorpublico.firma.template;

import com.sectorpublico.firma.template.model.SignatureField;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface SignatureFieldRepository extends JpaRepository<SignatureField, Long> {
}