package application.usecases;

import eventbus.IEventPublisher;
import model.aggregate.Partida;

/**
 * Caso de uso para confirmar el tablero de un jugador. Ejecuta la operación en
 * {@link Partida} y publica los eventos que ésta registró.
 *
 * @author Jesus Cisneros, Paulina Guevara, Sebastian Villegas, Benjamin Barcelo
 */
public class ConfirmarTableroUseCase {

    private final Partida partida;
    private final IEventPublisher publisher;

    public ConfirmarTableroUseCase(Partida partida, IEventPublisher publisher) {
        this.partida = partida;
        this.publisher = publisher;
    }

    /**
     * Confirma el tablero y publica el resultado ({@code TABLERO_CONFIRMADO} o
     * {@code FLOTA_INCOMPLETA}). Si ambos jugadores ya confirmaron, también
     * publica {@code PARTIDA_INICIADA}.
     *
     * @param idJugador id del jugador
     */
    public void ejecutar(String idJugador) {
        // Las solicitudes llegan desde la UI local y desde el hilo del socket: se serializan sobre el agregado.
        synchronized (partida) {
            // Si ambos tableros quedan confirmados, Partida arranca el temporizador del turno.
            partida.setPublicadorAsincrono(publisher::publicar);
            partida.confirmarTablero(idJugador);
            partida.extraerEventos().forEach(publisher::publicar);
        }
    }
}
