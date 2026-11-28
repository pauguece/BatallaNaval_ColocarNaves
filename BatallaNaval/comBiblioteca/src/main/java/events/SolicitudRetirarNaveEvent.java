/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package events;

/**
 * Solicitud del Jugador 2 (cliente) para retirar una nave ya colocada. La
 * procesa el servidor y responde con {@link ColocacionActualizadaEvent}.
 *
 * @author Jesus Cisneros, Paulina Guevara, Sebastian Villegas, Benjamin Barcelo
 */
public record SolicitudRetirarNaveEvent(
        String idJugador,
        int idNave,
        long timestamp,
        boolean esRemoto
        ) implements DomainEvent {

    /**
     * Crea una solicitud local con la hora actual.
     *
     * @param idJugador id del jugador que solicita
     * @param idNave id de la nave a retirar
     */
    public SolicitudRetirarNaveEvent(String idJugador, int idNave) {
        this(idJugador, idNave, System.currentTimeMillis(), false);
    }

    /**
     * Devuelve una copia marcada como remota, para publicarla al recibirla por
     * red.
     *
     * @return copia del evento con {@code esRemoto = true}
     */
    @Override
    public DomainEvent comoRemoto() {
        return new SolicitudRetirarNaveEvent(idJugador, idNave, timestamp, true);
    }
}
