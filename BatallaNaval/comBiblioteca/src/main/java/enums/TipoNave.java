/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Enum.java to edit this template
 */
package enums;

import java.util.List;

/**
 *
 * @author Jesus Cisneros, Paulina Guevara, Sebastian Villegas, Benjamin Barcelo
 */
public enum TipoNave {
    PORTAAVION(4),
    CRUCERO(3),
    SUBMARINO(2),
    BARCO(1);

    private final int tamano;

    TipoNave(int tamano) {
        this.tamano = tamano;
    }

    public int getTamano() {
        return tamano;
    }
    
    /**
     * Composición de la flota de cada jugador (11 naves). El índice de la lista es el id de la nave,
     * así servidor y cliente usan los mismos ids sin tener que enviarlos.
     */
    public static List<TipoNave> flotaReglamentaria() {
        return List.of(
                PORTAAVION, PORTAAVION,
                CRUCERO, CRUCERO,
                SUBMARINO, SUBMARINO, SUBMARINO, SUBMARINO,
                BARCO, BARCO, BARCO
        );
    }
}
