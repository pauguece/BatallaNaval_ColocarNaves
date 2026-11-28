/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package events;

/**
 * Solicitud del Jugador 2 (cliente) para confirmar su tablero. La procesa el
 * servidor y responde con {@link ColocacionActualizadaEvent}.
 *
 * @param idJugador id del jugador que solicita
 * @param timestamp momento en que se creó el evento
 * @param esRemoto {@code true} si el evento llegó desde la otra PC
 *
 * @author Jesus Cisneros, Paulina Guevara, Sebastian Villegas, Benjamin Barcelo
 */
public record SolicitudConfirmarTableroEvent(
        String idJugador,
        long timestamp,
        boolean esRemoto
        ) implements DomainEvent {

    /**
     * Crea una solicitud local con la hora actual.
     *
     * @param idJugador id del jugador que solicita
     */
    public SolicitudConfirmarTableroEvent(String idJugador) {
        this(idJugador, System.currentTimeMillis(), false);
    }

    /**
     * Devuelve una copia marcada como remota, para publicarla al recibirla por
     * red.
     *
     * @return copia del evento con {@code esRemoto = true}
     */
    @Override
    public DomainEvent comoRemoto() {
        return new SolicitudConfirmarTableroEvent(idJugador, timestamp, true);
    }
}
