// ruta: src/main/java/com/sectorpublico/firma/template/model/SignatureField.java
package com.sectorpublico.firma.template.model;

import jakarta.persistence.*;

@Entity
@Table(name = "signature_fields")
public class SignatureField {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long fieldId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "template_id", nullable = false)
    private SignatureTemplate template;

    @Column(nullable = false)
    private int pageNumber;

    @Column(nullable = false)
    private float x; // Coordenada X

    @Column(nullable = false)
    private float y; // Coordenada Y

    @Column(nullable = false)
    private float width;

    @Column(nullable = false)
    private float height;

    // --- Getters y Setters ---
    public Long getFieldId() {
        return fieldId;
    }

    public void setFieldId(Long fieldId) {
        this.fieldId = fieldId;
    }

    public SignatureTemplate getTemplate() {
        return template;
    }

    public void setTemplate(SignatureTemplate template) {
        this.template = template;
    }

    public int getPageNumber() {
        return pageNumber;
    }

    public void setPageNumber(int pageNumber) {
        this.pageNumber = pageNumber;
    }

    public float getX() {
        return x;
    }

    public void setX(float x) {
        this.x = x;
    }

    public float getY() {
        return y;
    }

    public void setY(float y) {
        this.y = y;
    }

    public float getWidth() {
        return width;
    }

    public void setWidth(float width) {
        this.width = width;
    }

    public float getHeight() {
        return height;
    }

    public void setHeight(float height) {
        this.height = height;
    }


}