// ruta: src/main/java/com/sectorpublico/firma/document/DocumentRepository.java
package com.sectorpublico.firma.document;

import com.sectorpublico.firma.document.model.Document;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface DocumentRepository extends JpaRepository<Document, Long> {
    // Por ahora, lo dejamos vacío.
    // Spring Data JPA nos proveerá los métodos básicos como save(), findById(),
    // findAll(), etc.
}