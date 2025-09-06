package com.sectorpublico.firma.signature.crypto;

/**
 * Almacena las coordenadas y dimensiones para un campo de firma visible en un
 * PDF.
 * Definido como una clase para acceso directo a sus campos.
 */
public class SignatureFieldCoordinates {

    public final float x;
    public final float y;
    public final float width;
    public final float height;
    public final int page;

    public SignatureFieldCoordinates(float x, float y, float width, float height, int page) {
        this.x = x;
        this.y = y;
        this.width = width;
        this.height = height;
        this.page = page;
    }
}