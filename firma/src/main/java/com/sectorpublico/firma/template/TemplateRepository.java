// ruta: src/main/java/com/sectorpublico/firma/template/TemplateRepository.java
package com.sectorpublico.firma.template;

import com.sectorpublico.firma.template.model.SignatureTemplate;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface TemplateRepository extends JpaRepository<SignatureTemplate, Long> {

    // Spring Data JPA es tan inteligente que puede crear consultas a partir del
    // nombre del método.
    // Este método, por ejemplo, buscará una plantilla por su nombre.
    Optional<SignatureTemplate> findByName(String name);
}