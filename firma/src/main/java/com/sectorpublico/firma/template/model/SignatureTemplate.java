// ruta: src/main/java/com/sectorpublico/firma/template/model/SignatureTemplate.java
package com.sectorpublico.firma.template.model;

import jakarta.persistence.*;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "signature_templates")
public class SignatureTemplate {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long templateId;

    @Column(nullable = false, unique = true)
    private String name;

    @OneToMany(mappedBy = "template", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.LAZY)
    private List<SignatureField> fields = new ArrayList<>();

    // --- Getters y Setters ---
    public Long getTemplateId() {
        return templateId;
    }

    public void setTemplateId(Long templateId) {
        this.templateId = templateId;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public List<SignatureField> getFields() {
        return fields;
    }

    public void setFields(List<SignatureField> fields) {
        this.fields = fields;
    }


    
    
}