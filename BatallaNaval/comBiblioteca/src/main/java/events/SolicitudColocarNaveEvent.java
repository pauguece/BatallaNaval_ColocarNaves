/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package events;

import enums.Orientacion;

/**
 * Solicitud del Jugador 2 (cliente) para colocar una nave. La procesa el
 * servidor y responde con {@link ColocacionActualizadaEvent}.
 *
 * @param idJugador id del jugador que solicita
 * @param idNave id de la nave a colocar
 * @param fila fila de inicio
 * @param columna columna de inicio
 * @param orientacion orientación de la nave
 * @param timestamp momento en que se creó el evento
 * @param esRemoto {@code true} si el evento llegó desde la otra PC
 *
 * @author Jesus Cisneros, Paulina Guevara, Sebastian Villegas, Benjamin Barcelo
 */
public record SolicitudColocarNaveEvent(
        String idJugador,
        int idNave,
        int fila,
        int columna,
        Orientacion orientacion,
        long timestamp,
        boolean esRemoto
        ) implements DomainEvent {

    /**
     * Crea una solicitud local con la hora actual.
     *
     * @param idJugador id del jugador que solicita
     * @param idNave id de la nave a colocar
     * @param fila fila de inicio
     * @param columna columna de inicio
     * @param orientacion orientación de la nave
     */
    public SolicitudColocarNaveEvent(String idJugador, int idNave, int fila, int columna, Orientacion orientacion) {
        this(idJugador, idNave, fila, columna, orientacion, System.currentTimeMillis(), false);
    }

    /**
     * Devuelve una copia marcada como remota, para publicarla al recibirla por
     * red.
     *
     * @return copia del evento con {@code esRemoto = true}
     */
    @Override
    public DomainEvent comoRemoto() {
        return new SolicitudColocarNaveEvent(idJugador, idNave, fila, columna, orientacion, timestamp, true);
    }
}
