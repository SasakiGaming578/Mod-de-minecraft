package com.ejemplo.elementos;

public enum Element {
    FUEGO(0xD9481C), AGUA(0x2A7FD4), VIENTO(0xBFE8D8), TIERRA(0x7A5A34);
    public final int color;
    Element(int color) { this.color = color; }
    public String id() { return name().toLowerCase(java.util.Locale.ROOT); }
}
