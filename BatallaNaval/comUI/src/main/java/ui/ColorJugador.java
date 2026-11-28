/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package ui;

import java.awt.Color;

/**
 * Convierte el color del jugador (texto de {@code JugadorDTO.color()}) a un
 * {@link Color} para pintar sus naves.
 *
 * @author Jesus Cisneros, Paulina Guevara, Sebastian Villegas, Benjamin Barcelo
 */
public final class ColorJugador {

    private ColorJugador() {
    }

    /**
     * Convierte un color en hexadecimal, por ejemplo {@code "#C82828"}.
     *
     * @param color color en hexadecimal
     * @return el color, o {@code null} si viene vacío o no es válido
     */
    public static Color aColor(String color) {
        try {
            return color == null ? null : Color.decode(color.trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }
}